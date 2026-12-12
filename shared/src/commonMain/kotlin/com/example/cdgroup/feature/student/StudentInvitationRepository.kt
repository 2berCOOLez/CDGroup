package com.example.cdgroup.feature.student

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

interface StudentInvitationRepository {
    suspend fun pending(): List<StudentInvitation>
    suspend fun respond(invitationId: String, accept: Boolean)
}

class SupabaseStudentInvitationRepository(private val client: SupabaseClient) : StudentInvitationRepository {
    override suspend fun pending(): List<StudentInvitation> =
        client.from("group_invitations").select {
            filter { eq("status", "pending") }
        }.decodeList<StudentInvitation>()

    override suspend fun respond(invitationId: String, accept: Boolean) {
        client.postgrest.rpc("respond_group_invitation", buildJsonObject {
            put("p_invitation_id", invitationId)
            put("p_accept", accept)
        })
    }
}
