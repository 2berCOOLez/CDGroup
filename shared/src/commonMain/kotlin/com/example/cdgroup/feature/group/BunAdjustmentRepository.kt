package com.example.cdgroup.feature.group

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.uuid.Uuid

/** Writes must finish durably before returning; a failed write must throw. */
interface BunOperationStore {
    fun read(key: String): String?
    fun write(key: String, value: String?)
    suspend fun <T> locked(key: String, action: suspend () -> T): T
}

@Serializable
data class PendingBunAdjustment(val id: String, val delta: Int, val reason: String? = null)

@Serializable
data class BunBalance(@SerialName("student_id") val studentId: String, val balance: Int)

fun interface BunAdjustmentRemote {
    suspend fun apply(groupId: String, studentId: String, operation: PendingBunAdjustment): BunBalance
}

class BunAdjustmentRepository(
    private val store: BunOperationStore,
    private val remote: BunAdjustmentRemote
) {
    constructor(store: BunOperationStore, client: SupabaseClient) : this(store, BunAdjustmentRemote { group, student, operation ->
        client.postgrest.rpc("adjust_group_buns_once", buildJsonObject {
            put("p_group_id", group)
            put("p_student_id", student)
            put("p_delta", operation.delta)
            put("p_operation_id", operation.id)
            put("p_reason", operation.reason?.let(::JsonPrimitive) ?: JsonNull)
        }).decodeSingle<BunBalance>()
    })

    private val requests = Mutex()
    private fun key(actor: String, group: String, student: String) = "cdgroup.bunOperation.$actor.$group.$student"

    fun pending(actor: String, group: String, student: String): PendingBunAdjustment? =
        store.read(key(actor, group, student))?.let { Json.decodeFromString<PendingBunAdjustment>(it) }

    suspend fun adjust(actor: String, group: String, student: String, delta: Int, reason: String? = null): BunBalance = requests.withLock {
        store.locked(key(actor, group, student)) { adjustLocked(actor, group, student, delta, reason) }
    }

    private suspend fun adjustLocked(actor: String, group: String, student: String, delta: Int, reason: String?): BunBalance {
        require(delta != 0)
        val key = key(actor, group, student)
        val operation = pending(actor, group, student) ?: PendingBunAdjustment(
            id = Uuid.random().toString(),
            delta = delta,
            reason = reason?.trim()?.takeIf { it.isNotEmpty() }
        ).also {
            // Never send a mutation until its retry identity survives a restart.
            store.write(key, Json.encodeToString(it))
        }
        // Resolve an uncertain operation before accepting a different amount.
        check(operation.delta == delta) { "Сначала подтвердите предыдущее изменение баланса" }
        return try {
            remote.apply(group, student, operation).also { store.write(key, null) }
        } catch (cause: PostgrestRestException) {
            // This SQLSTATE is raised only when validation rolled the transaction back.
            // Timeouts, cancellation and all ambiguous failures retain the same operation ID.
            if (cause.code == "22023") store.write(key, null)
            throw cause
        }
    }
}
