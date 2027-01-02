package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import com.example.cdgroup.feature.group.GroupMember
import com.example.cdgroup.feature.group.HomeworkAssignmentKey
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkSubmissionRepository
import com.example.cdgroup.feature.group.PreviousHomeworkLimit
import com.example.cdgroup.feature.student.StudentHomework
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import kotlin.time.Instant
import kotlinx.collections.immutable.toPersistentList
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

@Immutable
data class TeacherHomeworkEntry(val assignment: StudentHomework, val postedAt: Instant, val submitted: Int = 0)

@Immutable
data class TeacherHomeworkWork(val student: GroupMember, val attempt: HomeworkAttempt?)

interface TeacherHomeworkRepository {
    suspend fun recent(groupId: String): List<TeacherHomeworkEntry>
    suspend fun work(groupId: String, messageId: String): List<TeacherHomeworkWork>
    suspend fun history(groupId: String, messageId: String, studentId: String): List<HomeworkAttempt>
    suspend fun file(attemptId: String, fileId: String): ByteArray
    suspend fun photo(attemptId: String, photoId: String): Photo
    suspend fun review(attempt: HomeworkAttempt, accept: Boolean, comment: String): HomeworkAttempt
    suspend fun editContent(groupId: String, assignment: StudentHomework, content: String)
}

@Serializable
private data class TeacherHomeworkRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("guild_id") val guildId: String? = null,
    @SerialName("channel_id") val channelId: String? = null,
    val content: String,
    @SerialName("attachment_names") val attachmentNames: List<String>,
    @SerialName("due_at") val dueAt: String? = null,
    @SerialName("posted_at") val postedAt: String,
    @SerialName("accepts_submissions") val acceptsSubmissions: Boolean = false
) {
    fun entry() = TeacherHomeworkEntry(
        StudentHomework(
            messageId, guildId, channelId, content, attachmentNames.toPersistentList(),
            dueAt?.let(Instant::parse), acceptsSubmissions
        ),
        Instant.parse(postedAt)
    )
}

@Serializable
private data class SubmissionCount(@SerialName("message_id") val messageId: String, val submitted: Int)

class SupabaseTeacherHomeworkRepository(private val client: SupabaseClient) : TeacherHomeworkRepository {
    private val submissions = HomeworkSubmissionRepository(client)
    private val columns = Columns.list(
        "message_id", "guild_id", "channel_id", "content", "attachment_names", "posted_at", "due_at", "accepts_submissions"
    )

    override suspend fun recent(groupId: String): List<TeacherHomeworkEntry> =
        client.from("discord_homework").select(columns) {
            filter { eq("group_id", groupId) }
            order("posted_at", Order.DESCENDING)
            order("message_id", Order.DESCENDING)
            limit(1 + PreviousHomeworkLimit.toLong())
        }.decodeList<TeacherHomeworkRow>().let { withSubmissionCounts(groupId, it) }

    private suspend fun withSubmissionCounts(groupId: String, rows: List<TeacherHomeworkRow>): List<TeacherHomeworkEntry> {
        val assignmentIds = rows.filter { it.acceptsSubmissions }.map { it.messageId }
        if (assignmentIds.isEmpty()) return rows.map(TeacherHomeworkRow::entry)
        val counts = client.postgrest.rpc("get_group_homework_submission_counts", buildJsonObject {
            put("p_group_id", groupId)
            putJsonArray("p_message_ids") { assignmentIds.forEach { add(JsonPrimitive(it)) } }
        }).decodeList<SubmissionCount>().associate { it.messageId to it.submitted }
        return rows.map { it.entry().copy(submitted = counts[it.messageId] ?: 0) }
    }

    override suspend fun work(groupId: String, messageId: String): List<TeacherHomeworkWork> {
        val students = client.postgrest.rpc("get_group_participants", buildJsonObject {
            put("p_group_id", groupId)
        }).decodeList<GroupMember>().filterNot { it.isTeacher }
        val attempts = submissions.latestAttempts(HomeworkAssignmentKey(groupId, messageId)).associateBy { it.studentId }
        return students.map { TeacherHomeworkWork(it, attempts[it.userId]) }
    }

    override suspend fun history(groupId: String, messageId: String, studentId: String): List<HomeworkAttempt> =
        submissions.history(HomeworkAssignmentKey(groupId, messageId), studentId)

    override suspend fun file(attemptId: String, fileId: String): ByteArray = submissions.file(attemptId, fileId)

    override suspend fun photo(attemptId: String, photoId: String): Photo = submissions.photo(attemptId, photoId)

    override suspend fun review(attempt: HomeworkAttempt, accept: Boolean, comment: String): HomeworkAttempt =
        submissions.review(attempt, accept, comment)

    override suspend fun editContent(groupId: String, assignment: StudentHomework, content: String) {
        client.postgrest.rpc("edit_group_homework_content", buildJsonObject {
            put("p_group_id", groupId)
            put("p_message_id", assignment.messageId)
            put("p_previous_content", assignment.content)
            put("p_content", content)
        })
    }
}
