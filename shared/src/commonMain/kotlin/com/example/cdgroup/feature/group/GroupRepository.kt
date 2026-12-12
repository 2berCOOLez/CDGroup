package com.example.cdgroup.feature.group

import androidx.compose.runtime.Immutable
import com.example.cdgroup.feature.common.GroupRules
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
@Immutable
data class Group(
    val id: String,
    val name: String,
    @SerialName("teacher_id") val teacherId: String,
    @SerialName("created_at") val createdAt: String = "",
    val description: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null,
    @SerialName("cover_path") val coverPath: String? = null,
    @SerialName("badge_color") val badgeColor: String? = null,
    @Transient val avatar: Photo? = null,
    @Transient val cover: Photo? = null,
    @Transient val participantCount: Int = 0
)

/** Remote persistence has no second in-memory cache. */
interface GroupDataSource {
    suspend fun loadList(teacherOnly: Boolean): List<Group>
    suspend fun load(groupId: String): Group
    suspend fun create(name: String, description: String, badgeColor: String): Group
    suspend fun savePhoto(groupId: String, kind: String, photo: Photo): Group
    suspend fun save(groupId: String, draft: GroupDraft): Group
    suspend fun delete(groupId: String)
    suspend fun leave(groupId: String)
}

/** The only in-memory owner of saved groups. Screens hold IDs or explicit editing drafts. */
class GroupRepository(private val source: GroupDataSource) {
    constructor(client: SupabaseClient) : this(SupabaseGroupDataSource(client))

    private val mutableGroups = MutableStateFlow<PersistentList<Group>>(persistentListOf())
    val groups = mutableGroups.asStateFlow()
    private val requests = Mutex()
    private var sessionVersion = 0

    private suspend fun <T> request(action: suspend (Int) -> T): T {
        val version = sessionVersion
        return requests.withLock {
            checkSession(version)
            action(version)
        }
    }

    private suspend fun checkSession(version: Int) {
        currentCoroutineContext().ensureActive()
        if (version != sessionVersion) throw CancellationException("Account changed")
    }

    suspend fun loadList(teacherOnly: Boolean) = request { version ->
        val loaded = source.loadList(teacherOnly).map { row ->
            val existing = mutableGroups.value.firstOrNull { it.id == row.id }
            row.copy(
                cover = existing?.cover.takeIf { existing?.coverPath == row.coverPath },
                participantCount = if (teacherOnly) row.participantCount else existing?.participantCount ?: 0
            )
        }.toPersistentList()
        checkSession(version)
        mutableGroups.value = loaded
    }

    suspend fun load(groupId: String): Group = request { version ->
        val row = source.load(groupId)
        val group = row.copy(participantCount = mutableGroups.value.firstOrNull { it.id == groupId }?.participantCount ?: 0)
        store(group, version)
        group
    }

    suspend fun create(name: String, description: String, badgeColor: String): Group = request { version ->
        val cleanName = name.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= GroupRules.nameMaxLength)
        require(description.trim().length <= GroupRules.descriptionMaxLength)
        source.create(cleanName, description.trim(), badgeColor).also { store(it, version) }
    }

    suspend fun savePhoto(groupId: String, kind: String, photo: Photo): String = request { version ->
        val row = source.savePhoto(groupId, kind, photo)
        val existing = mutableGroups.value.firstOrNull { it.id == groupId }
        store(row.copy(
            avatar = if (kind == "avatar") photo else existing?.avatar.takeIf { existing?.avatarPath == row.avatarPath },
            cover = if (kind == "cover") photo else existing?.cover.takeIf { existing?.coverPath == row.coverPath },
            participantCount = existing?.participantCount ?: 0
        ), version)
        checkNotNull(if (kind == "avatar") row.avatarPath else row.coverPath)
    }

    suspend fun save(groupId: String, draft: GroupDraft): Group = request { version ->
        require(draft.name.trim().isNotEmpty() && draft.name.trim().length <= GroupRules.nameMaxLength)
        require(draft.description.trim().length <= GroupRules.descriptionMaxLength)
        val row = source.save(groupId, draft)
        val group = row.copy(participantCount = mutableGroups.value.firstOrNull { it.id == groupId }?.participantCount ?: 0)
        store(group, version)
        group
    }

    suspend fun delete(groupId: String) = request { version ->
        source.delete(groupId)
        checkSession(version)
        remove(groupId)
    }

    suspend fun leave(groupId: String) = request { version ->
        source.leave(groupId)
        checkSession(version)
        remove(groupId)
    }

    fun setParticipantCount(groupId: String, count: Int) {
        val current = mutableGroups.value
        val index = current.indexOfFirst { it.id == groupId }
        if (index >= 0) mutableGroups.value = current.set(index, current[index].copy(participantCount = count))
    }

    private fun remove(groupId: String) { mutableGroups.value = mutableGroups.value.removeAll { it.id == groupId } }
    fun reset() {
        ++sessionVersion
        mutableGroups.value = persistentListOf()
    }

    private suspend fun store(group: Group, version: Int) {
        checkSession(version)
        val current = mutableGroups.value
        val index = current.indexOfFirst { it.id == group.id }
        mutableGroups.value = if (index < 0) current.add(group) else current.set(index, group)
    }
}

private class SupabaseGroupDataSource(private val client: SupabaseClient) : GroupDataSource {
    override suspend fun loadList(teacherOnly: Boolean): List<Group> {
        val userId = client.auth.currentUserOrNull()?.id ?: error("No session")
        val rows = client.from("groups").select {
            if (teacherOnly) filter { eq("teacher_id", userId) }
        }.decodeList<Group>()
        val counts = if (teacherOnly) {
            client.from("group_memberships").select().decodeList<Membership>()
                .groupingBy { it.groupId }.eachCount()
        } else emptyMap()
        return rows.map { row -> row.copy(
            avatar = photo("group_avatars", row.avatarPath),
            participantCount = if (teacherOnly) (counts[row.id] ?: 0) + 1 else 0
        ) }
    }

    override suspend fun load(groupId: String): Group {
        val row = client.from("groups").select { filter { eq("id", groupId) } }.decodeSingle<Group>()
        return row.copy(avatar = photo("group_avatars", row.avatarPath), cover = photo("group_covers", row.coverPath))
    }

    override suspend fun create(name: String, description: String, badgeColor: String): Group {
        val teacherId = client.auth.currentUserOrNull()?.id ?: error("No session")
        return client.from("groups").insert(GroupInsert(teacherId, name, description, badgeColor)) {
            select()
        }.decodeSingle<Group>().copy(participantCount = 1)
    }

    override suspend fun savePhoto(groupId: String, kind: String, photo: Photo): Group {
        val path = client.uploadGroupPhoto(groupId, kind, photo.copyBytes())
        return client.from("groups").update({ set("${kind}_path", path) }) {
            filter { eq("id", groupId) }
            select()
        }.decodeSingle<Group>()
    }

    override suspend fun save(groupId: String, draft: GroupDraft): Group {
        val avatarPath = draft.avatar?.takeIf { draft.avatarChanged }?.let {
            client.uploadGroupPhoto(groupId, "avatar", it.copyBytes())
        }
        val coverPath = draft.cover?.takeIf { draft.coverChanged }?.let {
            client.uploadGroupPhoto(groupId, "cover", it.copyBytes())
        }
        val row = client.from("groups").update({
            set("name", draft.name.trim())
            set("description", draft.description.trim())
            if (avatarPath != null) set("avatar_path", avatarPath)
            if (draft.avatarRemoved) set("avatar_path", null as String?)
            if (coverPath != null) set("cover_path", coverPath)
            if (draft.coverRemoved) set("cover_path", null as String?)
        }) {
            filter { eq("id", groupId) }
            select()
        }.decodeSingle<Group>()
        return row.copy(
            avatar = if (avatarPath != null && row.avatarPath == avatarPath) draft.avatar else photo("group_avatars", row.avatarPath),
            cover = if (coverPath != null && row.coverPath == coverPath) draft.cover else photo("group_covers", row.coverPath)
        )
    }

    override suspend fun delete(groupId: String) {
        val teacherId = client.auth.currentUserOrNull()?.id ?: error("No session")
        client.from("groups").delete {
            filter { eq("id", groupId); eq("teacher_id", teacherId) }
            select()
        }.decodeSingle<Group>()
    }

    override suspend fun leave(groupId: String) {
        client.postgrest.rpc("leave_student_group", buildJsonObject { put("p_group_id", groupId) })
    }

    private suspend fun photo(bucket: String, path: String?): Photo? {
        if (path == null) return null
        return try {
            Photo(client.storage[bucket].downloadAuthenticated(path))
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            null
        }
    }
}

@Immutable
data class GroupDraft(
    val name: String,
    val description: String,
    val avatar: Photo?,
    val cover: Photo?,
    val avatarChanged: Boolean = false,
    val avatarRemoved: Boolean = false,
    val coverChanged: Boolean = false,
    val coverRemoved: Boolean = false
) {
    constructor(group: Group) : this(group.name, group.description.orEmpty(), group.avatar, group.cover)
}

@Serializable
private data class Membership(@SerialName("group_id") val groupId: String)

@Serializable
private data class GroupInsert(
    @SerialName("teacher_id") val teacherId: String,
    val name: String,
    val description: String,
    @SerialName("badge_color") val badgeColor: String
)

internal suspend fun SupabaseClient.uploadGroupPhoto(groupId: String, kind: String, bytes: ByteArray): String {
    require(kind == "avatar" || kind == "cover")
    val path = "$groupId/$kind.jpg"
    storage["group_${kind}s"].upload(path, bytes) {
        upsert = true
        contentType = ContentType.Image.JPEG
    }
    return path
}
