package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import com.example.cdgroup.feature.student.StudentHomework
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Instant
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
data class TeacherHomeworkEntry(val assignment: StudentHomework, val postedAt: Instant)

interface TeacherHomeworkRepository {
    suspend fun recent(groupId: String): List<TeacherHomeworkEntry>
}

@Serializable
private data class TeacherHomeworkRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("guild_id") val guildId: String? = null,
    @SerialName("channel_id") val channelId: String? = null,
    val content: String,
    @SerialName("attachment_names") val attachmentNames: List<String>,
    @SerialName("due_at") val dueAt: String? = null,
    @SerialName("posted_at") val postedAt: String
) {
    fun entry() = TeacherHomeworkEntry(
        StudentHomework(messageId, guildId, channelId, content, attachmentNames.toPersistentList(), dueAt?.let(Instant::parse)),
        Instant.parse(postedAt)
    )
}

class SupabaseTeacherHomeworkRepository(private val client: SupabaseClient) : TeacherHomeworkRepository {
    private val columns = Columns.list("message_id", "guild_id", "channel_id", "content", "attachment_names", "posted_at", "due_at")

    // One snapshot: the current assignment followed by up to three previous ones.
    override suspend fun recent(groupId: String): List<TeacherHomeworkEntry> =
        client.from("discord_homework").select(columns) {
            filter { eq("group_id", groupId) }
            order("posted_at", Order.DESCENDING)
            order("message_id", Order.DESCENDING)
            limit(4)
        }.decodeList<TeacherHomeworkRow>().map(TeacherHomeworkRow::entry)
}
