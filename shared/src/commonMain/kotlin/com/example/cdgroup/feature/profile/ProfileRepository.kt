package com.example.cdgroup.feature.profile

import androidx.compose.runtime.Immutable
import com.example.cdgroup.platform.Photo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
data class UserProfile(
    val fullName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatar: Photo? = null
) {
    val isComplete: Boolean get() = fullName.isNotBlank() && username.isNotBlank()
}

@Immutable
data class PublicProfile(val profile: UserProfile, val isTeacher: Boolean)

@Serializable
data class StudentProfileStats(
    @SerialName("bun_balance") val buns: Int,
    @SerialName("homework_streak") val currentStreak: Int,
    @SerialName("best_homework_streak") val bestStreak: Int
)

interface ProfileRepository {
    suspend fun loadStudentStats(groupId: String, studentId: String): StudentProfileStats?
    suspend fun findPublicProfile(userId: String?, username: String?): PublicProfile?
    suspend fun load(): UserProfile
    suspend fun save(fullName: String, username: String, bio: String, avatar: ByteArray?, removeAvatar: Boolean): UserProfile
}
