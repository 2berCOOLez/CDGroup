package com.example.cdgroup.feature.profile

import com.example.cdgroup.feature.auth.UserRole
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class SupabaseProfileRepository(private val client: SupabaseClient) : ProfileRepository {
    override suspend fun loadStudentStats(groupId: String, studentId: String): StudentProfileStats? =
        client.postgrest.rpc("get_group_student_stats", buildJsonObject {
            put("p_group_id", groupId)
            put("p_student_id", studentId)
        }).decodeList<StudentProfileStats>().firstOrNull()

    override suspend fun findPublicProfile(userId: String?, username: String?): PublicProfile? {
        val row = client.postgrest.rpc("find_public_profile", buildJsonObject {
            userId?.let { put("p_user_id", it) }
            username?.let { put("p_username", it) }
        }).decodeList<ProfileRow>().firstOrNull() ?: return null
        val avatar = row.avatarPath?.let { downloadAvatar(it) }
        return PublicProfile(row.toProfile(avatar), UserRole.fromDatabase(row.role) == UserRole.TEACHER)
    }

    override suspend fun load(): UserProfile {
        val user = client.auth.currentUserOrNull() ?: error("Session expired")
        val row = client.from("profiles").select {
            filter { eq("id", user.id) }
        }.decodeSingle<ProfileRow>()
        val avatar = row.avatarPath?.let { downloadAvatar(it) }
        return row.toProfile(avatar)
    }

    override suspend fun save(fullName: String, username: String, bio: String, avatar: ByteArray?, removeAvatar: Boolean): UserProfile {
        val user = client.auth.currentUserOrNull() ?: error("Session expired")
        val existing = client.from("profiles").select {
            filter { eq("id", user.id) }
        }.decodeSingle<ProfileRow>()
        val avatarPath = when {
            removeAvatar -> null
            avatar != null -> "${user.id}/avatar.jpg"
            else -> existing.avatarPath
        }
        if (avatar != null) client.storage["avatars"].upload(avatarPath!!, avatar) {
            upsert = true
            contentType = ContentType.Image.JPEG
        }
        val row = client.from("profiles").update({
            set("full_name", fullName)
            set("username", username)
            set("bio", bio)
            set("avatar_path", avatarPath)
        }) {
            filter { eq("id", user.id) }
            select()
        }.decodeSingle<ProfileRow>()
        // The row is authoritative. A failed UPDATE must not delete its current photo.
        if (removeAvatar && existing.avatarPath != null) {
            try {
                client.storage["avatars"].delete(existing.avatarPath)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                // The profile is saved; a storage cleanup failure must not report a failed save.
            }
        }
        return row.toProfile(when {
            row.avatarPath == null -> null
            avatar != null && row.avatarPath == avatarPath -> avatar
            else -> downloadAvatar(row.avatarPath)
        })
    }

    private suspend fun downloadAvatar(path: String): ByteArray? = try {
        client.storage["avatars"].downloadAuthenticated(path)
    } catch (cause: CancellationException) {
        throw cause
    } catch (_: Exception) {
        null
    }
}

@Serializable
private data class ProfileRow(
    val role: String? = null,
    @SerialName("full_name") val fullName: String? = null,
    val username: String? = null,
    val bio: String? = null,
    @SerialName("avatar_path") val avatarPath: String? = null
) {
    fun toProfile(avatar: ByteArray?) = UserProfile(fullName.orEmpty(), username.orEmpty(), bio.orEmpty(), avatar?.let(::Photo))
}
