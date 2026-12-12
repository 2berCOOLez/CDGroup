package com.example.cdgroup.feature.teacher

import com.example.cdgroup.feature.student.StudentHomework
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Instant
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class TeacherHomeworkEntry(val assignment: StudentHomework, val postedAt: Instant)

data class TeacherHomeworkPage(val assignments: List<TeacherHomeworkEntry>, val hasMore: Boolean)

interface TeacherHomeworkRepository {
    suspend fun latest(groupId: String): TeacherHomeworkEntry?
    suspend fun archive(groupId: String, before: TeacherHomeworkEntry): TeacherHomeworkPage
}

@Serializable
private data class TeacherHomeworkRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("guild_id") val guildId: String? = null,
    @SerialName("channel_id") val channelId: String? = null,
    val content: String,
    @SerialName("attachment_names") val attachmentNames: List<String>,
    @SerialName("posted_at") val postedAt: String
) {
    fun entry() = TeacherHomeworkEntry(
        StudentHomework(messageId, guildId, channelId, content, attachmentNames.toPersistentList()),
        Instant.parse(postedAt)
    )
}

class SupabaseTeacherHomeworkRepository(private val client: SupabaseClient) : TeacherHomeworkRepository {
    private val columns = Columns.list("message_id", "guild_id", "channel_id", "content", "attachment_names", "posted_at")

    override suspend fun latest(groupId: String): TeacherHomeworkEntry? =
        client.from("discord_homework").select(columns) {
            filter { eq("group_id", groupId) }
            order("posted_at", Order.DESCENDING)
            order("message_id", Order.DESCENDING)
            limit(1)
        }.decodeList<TeacherHomeworkRow>().firstOrNull()?.entry()

    override suspend fun archive(groupId: String, before: TeacherHomeworkEntry): TeacherHomeworkPage {
        // Match the student's ordering, including messages published at the same instant.
        val rows = client.from("discord_homework").select(columns) {
            filter {
                eq("group_id", groupId)
                or {
                    lt("posted_at", before.postedAt.toString())
                    and {
                        eq("posted_at", before.postedAt.toString())
                        lt("message_id", before.assignment.messageId)
                    }
                }
            }
            order("posted_at", Order.DESCENDING)
            order("message_id", Order.DESCENDING)
            limit(31)
        }.decodeList<TeacherHomeworkRow>()
        return TeacherHomeworkPage(rows.take(30).map(TeacherHomeworkRow::entry), rows.size > 30)
    }
}
