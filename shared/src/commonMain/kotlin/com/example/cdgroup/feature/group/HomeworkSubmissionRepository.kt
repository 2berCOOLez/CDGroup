package com.example.cdgroup.feature.group

import androidx.compose.runtime.Immutable
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64

@Serializable
enum class HomeworkReviewStatus(val label: String) {
    @SerialName("pending") Pending("На проверке"),
    @SerialName("accepted") Accepted("Принято"),
    @SerialName("returned") Returned("На доработку"),
    @SerialName("rejected") Rejected("Отклонено")
}

@Immutable
@Serializable
data class HomeworkAttempt(
    val id: String,
    @SerialName("student_id") val studentId: String,
    @SerialName("attempt_number") val number: Int,
    val revision: Int,
    @SerialName("answer_text") val answer: String,
    @SerialName("answer_url") val url: String,
    @SerialName("submitted_at") val submittedAt: String,
    @SerialName("edited_at") val editedAt: String? = null,
    val late: Boolean,
    val status: HomeworkReviewStatus,
    @SerialName("review_comment") val comment: String,
    @SerialName("photo_ids") val photoIds: List<String> = emptyList(),
    @SerialName("file_attachments") val files: List<HomeworkFile> = emptyList()
)

@Immutable
data class HomeworkAssignmentKey(val groupId: String, val messageId: String)

internal const val PreviousHomeworkLimit = 3
internal const val HomeworkAnswerLimit = 4000
internal const val HomeworkAnswerUrlLimit = 2048
internal const val HomeworkAnswerPhotoLimit = 4
internal const val HomeworkAnswerPhotoByteLimit = 1024 * 1024
internal const val HomeworkAnswerPhotoMaxSide = 1600
internal const val HomeworkReviewCommentLimit = 2000
private val answerUrlPattern = Regex("""https?://[^/\s?#@\\]+([/?#][^\s\\]*)?""", RegexOption.IGNORE_CASE)

internal fun isValidHomeworkAnswerUrl(value: String): Boolean =
    value.isBlank() || answerUrlPattern.matches(value.trim())

@Immutable
internal data class HomeworkAnswerPhoto(val id: String, val local: Photo? = null)

internal class HomeworkSubmissionRepository(private val client: SupabaseClient) {
    suspend fun submit(
        key: HomeworkAssignmentKey, requestId: String, previousAttemptId: String?, answer: String, url: String,
        photos: List<HomeworkAnswerPhoto>, files: List<HomeworkFileDraft>
    ): HomeworkAttempt = client.postgrest.rpc("submit_homework_answer", buildJsonObject {
        put("p_group_id", key.groupId)
        put("p_message_id", key.messageId)
        put("p_attempt_id", requestId)
        if (previousAttemptId == null) put("p_previous_attempt_id", JsonNull)
        else put("p_previous_attempt_id", previousAttemptId)
        put("p_answer_text", answer)
        put("p_answer_url", url)
        if (files.isNotEmpty()) put("p_files", files.filePayload())
        if (photos.isNotEmpty() || files.isNotEmpty()) put("p_photos", photos.toPayload())
    }).decodeAs<HomeworkAttempt>()

    suspend fun edit(
        attempt: HomeworkAttempt, answer: String, url: String,
        photos: List<HomeworkAnswerPhoto>, files: List<HomeworkFileDraft>
    ): HomeworkAttempt =
        client.postgrest.rpc("edit_homework_answer", buildJsonObject {
            put("p_attempt_id", attempt.id)
            put("p_revision", attempt.revision)
            put("p_answer_text", answer)
            put("p_answer_url", url)
            val editingFiles = files.isNotEmpty() || attempt.files.isNotEmpty()
            if (editingFiles) put("p_files", files.filePayload())
            if (photos.isNotEmpty() || attempt.photoIds.isNotEmpty() || editingFiles) put("p_photos", photos.toPayload())
        }).decodeAs<HomeworkAttempt>()

    suspend fun photo(attemptId: String, photoId: String): Photo {
        val jpeg = client.postgrest.rpc("get_homework_attempt_photo", buildJsonObject {
            put("p_attempt_id", attemptId)
            put("p_photo_id", photoId)
        }).decodeAs<String>()
        return Photo(Base64.Mime.decode(jpeg))
    }

    suspend fun file(attemptId: String, fileId: String): ByteArray {
        val encoded = client.postgrest.rpc("get_homework_attempt_file", buildJsonObject {
            put("p_attempt_id", attemptId)
            put("p_file_id", fileId)
        }).decodeAs<String>()
        return Base64.Mime.decode(encoded)
    }

    suspend fun history(key: HomeworkAssignmentKey, studentId: String? = null): List<HomeworkAttempt> =
        client.from("homework_attempts").select {
            filter {
                eq("group_id", key.groupId)
                eq("message_id", key.messageId)
                if (studentId != null) eq("student_id", studentId)
            }
            order("attempt_number", Order.DESCENDING)
        }.decodeList<HomeworkAttempt>()

    suspend fun latestAttempts(key: HomeworkAssignmentKey): List<HomeworkAttempt> =
        client.postgrest.rpc("get_homework_latest_attempts", buildJsonObject {
            put("p_group_id", key.groupId)
            put("p_message_id", key.messageId)
        }).decodeList<HomeworkAttempt>()

    suspend fun review(attempt: HomeworkAttempt, accept: Boolean, comment: String): HomeworkAttempt =
        client.postgrest.rpc("review_homework_answer", buildJsonObject {
            put("p_attempt_id", attempt.id)
            put("p_revision", attempt.revision)
            put("p_status", if (accept) "accepted" else "returned")
            put("p_comment", comment)
        }).decodeAs<HomeworkAttempt>()
}

private fun List<HomeworkAnswerPhoto>.toPayload() = buildJsonArray {
    forEach { photo ->
        add(buildJsonObject {
            put("id", photo.id)
            photo.local?.let { put("jpeg", Base64.Default.encode(it.copyBytes())) }
        })
    }
}

private fun List<HomeworkFileDraft>.filePayload() = buildJsonArray {
    forEach { file ->
        add(buildJsonObject {
            put("id", file.info.id)
            file.bytes?.let { bytes ->
                put("name", file.info.name)
                put("size", file.info.size)
                put("content", Base64.Default.encode(bytes))
            }
        })
    }
}
