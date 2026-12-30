package com.example.cdgroup.feature.student

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.group.Group
import com.example.cdgroup.feature.group.GroupRepository
import com.example.cdgroup.feature.group.HomeworkAssignmentKey
import com.example.cdgroup.feature.group.HomeworkAttempt
import com.example.cdgroup.feature.group.HomeworkReviewStatus
import com.example.cdgroup.feature.group.HomeworkSubmissionRepository
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlin.time.Instant
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Serializable
@Immutable
data class StudentInvitation(
    val id: String,
    @SerialName("group_name") val groupName: String
)

@Immutable
data class InvitationResponseError(val invitationId: String, val accept: Boolean) {
    val message: String
        get() = if (accept) "Не удалось принять приглашение." else "Не удалось отклонить приглашение."
}

@Immutable
data class StudentHomework(
    val messageId: String,
    val guildId: String?,
    val channelId: String?,
    val content: String,
    val attachmentNames: PersistentList<String>,
    val dueAt: Instant? = null,
    val acceptsSubmissions: Boolean = false
) {
    val discordUrl: String?
        get() = if (guildId != null && channelId != null) {
            "https://discord.com/channels/$guildId/$channelId/$messageId"
        } else null
}

@Immutable
data class StudentHomeworkGroup(
    val id: String,
    val name: String,
    val current: StudentHomework,
    val archiveCount: Long,
    val completed: Boolean,
    val postedAt: Instant? = null,
    val attempt: HomeworkAttempt? = null
)

@Immutable
data class ArchivedStudentHomework(
    val assignment: StudentHomework,
    val postedAt: Instant?,
    val completed: Boolean?,
    val attempt: HomeworkAttempt? = null
)

@Immutable
data class StudentHomeworkArchive(
    val groupId: String,
    val groupName: String,
    val beforeMessageId: String? = null,
    val assignments: PersistentList<ArchivedStudentHomework> = persistentListOf(),
    val hasMore: Boolean = true,
    val loading: Boolean = false,
    val error: Boolean = false
)

@Serializable
internal data class HomeworkRow(
    @SerialName("message_id") val messageId: String,
    @SerialName("guild_id") val guildId: String? = null,
    @SerialName("channel_id") val channelId: String? = null,
    val content: String,
    @SerialName("attachment_names") val attachmentNames: List<String>,
    @SerialName("group_id") val groupId: String? = null,
    @SerialName("group_name") val groupName: String? = null,
    @SerialName("archive_count") val archiveCount: Long = 0,
    @SerialName("posted_at") val postedAt: String? = null,
    @SerialName("due_at") val dueAt: String? = null,
    val completed: Boolean? = null,
    @SerialName("accepts_submissions") val acceptsSubmissions: Boolean = false,
    val attempt: HomeworkAttempt? = null
) {
    fun assignment() = StudentHomework(
        messageId, guildId, channelId, content, attachmentNames.toPersistentList(),
        dueAt?.let(Instant::parse), acceptsSubmissions
    )

    fun archivedAssignment() = ArchivedStudentHomework(assignment(), postedAt?.let(Instant::parse), completed, attempt)

    fun group() = StudentHomeworkGroup(
        checkNotNull(groupId), checkNotNull(groupName), assignment(), archiveCount, completed == true,
        postedAt?.let(Instant::parse), attempt
    )
}

@Immutable
data class StudentGroupsState(
    val leavingGroup: Boolean = false,
    val leaveError: String? = null,
    val groups: PersistentList<Group> = persistentListOf(),
    val invitations: PersistentList<StudentInvitation> = persistentListOf(),
    val homework: PersistentList<StudentHomeworkGroup> = persistentListOf(),
    val homeworkLoading: Boolean = false,
    val homeworkError: Boolean = false,
    val homeworkArchive: StudentHomeworkArchive? = null,
    val savingHomework: HomeworkAssignmentKey? = null,
    val homeworkStatusErrorKey: HomeworkAssignmentKey? = null,
    val homeworkStatusError: String? = null,
    val loading: Boolean = true,
    val respondingId: String? = null,
    val invitationError: InvitationResponseError? = null,
    val error: String? = null
) {
    internal val canChangeHomework: Boolean
        get() = !homeworkLoading && homeworkArchive?.loading != true && savingHomework == null
}

class StudentGroupsViewModel(
    private val client: SupabaseClient,
    private val repository: GroupRepository,
    private val invitationRepository: StudentInvitationRepository = SupabaseStudentInvitationRepository(client)
) : SessionViewModel() {
    private val mutableState = MutableStateFlow(StudentGroupsState())
    val state = combine(mutableState, repository.groups) { ui, groups -> ui.copy(groups = groups) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StudentGroupsState())
    private var loadJob: Job? = null
    private var homeworkJob: Job? = null
    private var archiveJob: Job? = null
    private var homeworkStatusJob: Job? = null
    private val submissions = HomeworkSubmissionRepository(client)

    internal suspend fun homeworkAttempts(key: HomeworkAssignmentKey): List<HomeworkAttempt> = submissions.history(key)

    fun load(onSuccess: (() -> Unit)? = null) {
        loadJob?.cancel()
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        loadJob = dataScope.launch {
            try {
                repository.loadList(teacherOnly = false)
                val invitations = invitationRepository.pending()
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(
                    invitations = invitations.toPersistentList(), loading = false,
                    invitationError = mutableState.value.invitationError?.takeIf { error ->
                        invitations.any { it.id == error.invitationId }
                    }
                )
                onSuccess?.invoke()
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(loading = false, error = "Не удалось загрузить группы")
            }
        }
    }

    fun loadHomework(onSuccess: (() -> Unit)? = null) {
        if (mutableState.value.homeworkLoading || mutableState.value.savingHomework != null) return
        mutableState.value = mutableState.value.copy(homeworkLoading = true, homeworkError = false)
        homeworkJob = dataScope.launch {
            try {
                val groups = client.postgrest.rpc("get_student_homework_for_submission").decodeList<HomeworkRow>()
                mutableState.value = mutableState.value.copy(
                    homework = groups.map(HomeworkRow::group).toPersistentList(),
                    homeworkLoading = false,
                    homeworkStatusErrorKey = null, homeworkStatusError = null
                )
                onSuccess?.invoke()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(homeworkLoading = false, homeworkError = true)
            }
        }
    }

    fun openHomeworkArchive(group: StudentHomeworkGroup): Boolean {
        if (mutableState.value.savingHomework != null) return false
        archiveJob?.cancel()
        mutableState.value = mutableState.value.copy(
            homeworkArchive = StudentHomeworkArchive(
                groupId = group.id,
                groupName = group.name
            )
        )
        loadMoreHomeworkArchive()
        return true
    }

    fun loadMoreHomeworkArchive() {
        val snapshot = mutableState.value.homeworkArchive ?: return
        if (snapshot.loading || !snapshot.hasMore || mutableState.value.savingHomework != null) return
        mutableState.value = mutableState.value.copy(homeworkArchive = snapshot.copy(loading = true, error = false))
        archiveJob = dataScope.launch {
            try {
                val page = client.postgrest.rpc("get_student_homework_archive_for_submission", buildJsonObject {
                    put("p_group_id", snapshot.groupId)
                    put("p_before_message_id", snapshot.beforeMessageId?.let(::JsonPrimitive) ?: JsonNull)
                }).decodeList<HomeworkRow>()
                currentCoroutineContext().ensureActive()
                val assignments = page.take(30).map(HomeworkRow::archivedAssignment)
                mutableState.value = mutableState.value.copy(
                    homeworkArchive = snapshot.copy(
                        assignments = snapshot.assignments.addAll(assignments),
                        beforeMessageId = assignments.lastOrNull()?.assignment?.messageId ?: snapshot.beforeMessageId,
                        hasMore = page.size > assignments.size,
                        error = false
                    )
                )
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(homeworkArchive = snapshot.copy(error = true))
            }
        }
    }

    internal fun saveHomeworkAnswer(
        key: HomeworkAssignmentKey,
        attempt: HomeworkAttempt?,
        requestId: String,
        answer: String,
        url: String,
        onSaved: () -> Unit
    ) {
        updateHomework(key) {
            try {
                val saved = if (attempt?.status == HomeworkReviewStatus.Pending) {
                    submissions.edit(attempt, answer, url)
                } else {
                    submissions.submit(key, requestId, attempt?.id, answer, url)
                }
                updateHomeworkAttempt(key, saved)
                onSaved()
            } catch (cause: PostgrestRestException) {
                if (cause.code != "PT409") throw cause
                val latest = submissions.history(key).firstOrNull()
                updateHomeworkAttempt(key, latest)
                mutableState.value = mutableState.value.copy(
                    homeworkStatusErrorKey = key,
                    homeworkStatusError = "Работа изменилась. Закрой форму и открой актуальный ответ."
                )
            }
        }
    }

    private fun updateHomeworkAttempt(key: HomeworkAssignmentKey, attempt: HomeworkAttempt?) {
        val current = mutableState.value
        val archive = current.homeworkArchive
        mutableState.value = current.copy(
            homework = current.homework.map { group ->
                if (group.id == key.groupId && group.current.messageId == key.messageId) group.copy(attempt = attempt)
                else group
            }.toPersistentList(),
            homeworkArchive = if (archive?.groupId == key.groupId) archive.copy(
                assignments = archive.assignments.map { item ->
                    if (item.assignment.messageId == key.messageId) item.copy(attempt = attempt) else item
                }.toPersistentList()
            ) else archive
        )
    }

    internal fun clearHomeworkActionError(key: HomeworkAssignmentKey) {
        val current = mutableState.value
        if (current.homeworkStatusErrorKey == key) mutableState.value = current.copy(
            homeworkStatusErrorKey = null, homeworkStatusError = null
        )
    }

    internal fun setArchivedHomeworkDone(groupId: String, item: ArchivedStudentHomework, done: Boolean) {
        if (item.assignment.acceptsSubmissions) return
        val messageId = item.assignment.messageId
        updateHomework(HomeworkAssignmentKey(groupId, messageId)) {
            client.postgrest.rpc("set_student_homework_done", buildJsonObject {
                put("p_group_id", groupId)
                put("p_message_id", messageId)
                put("p_done", done)
            })
            val current = mutableState.value
            val archive = current.homeworkArchive?.takeIf { it.groupId == groupId } ?: return@updateHomework
            mutableState.value = current.copy(homeworkArchive = archive.copy(
                assignments = archive.assignments.map {
                    if (it.assignment.messageId == messageId) it.copy(completed = done) else it
                }.toPersistentList()
            ))
        }
    }

    private fun updateHomework(key: HomeworkAssignmentKey, action: suspend () -> Unit) {
        if (!mutableState.value.canChangeHomework) return
        mutableState.value = mutableState.value.copy(
            savingHomework = key,
            homeworkStatusErrorKey = null, homeworkStatusError = null
        )
        homeworkStatusJob = dataScope.launch {
            try {
                action()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(
                    homeworkStatusErrorKey = key,
                    homeworkStatusError = "Не удалось сохранить. Попробуй ещё раз."
                )
            } finally {
                mutableState.value = mutableState.value.copy(savingHomework = null)
            }
        }
    }

    fun respond(invitationId: String, accept: Boolean) {
        val snapshot = mutableState.value
        if (snapshot.respondingId != null || snapshot.invitations.none { it.id == invitationId }) return
        mutableState.value = snapshot.copy(respondingId = invitationId, invitationError = null)
        dataScope.launch {
            try {
                invitationRepository.respond(invitationId, accept)
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(
                    respondingId = null,
                    invitations = mutableState.value.invitations.removeAll { it.id == invitationId }
                )
                load()
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(
                    respondingId = null,
                    invitationError = InvitationResponseError(invitationId, accept)
                )
            }
        }
    }

    fun retryInvitationResponse(invitationId: String) {
        val error = mutableState.value.invitationError?.takeIf { it.invitationId == invitationId } ?: return
        respond(error.invitationId, error.accept)
    }

    fun clearError() { mutableState.value = mutableState.value.copy(error = null) }
    fun clearLeaveError() {
        mutableState.value = mutableState.value.copy(leaveError = null)
    }

    fun leaveGroup(groupId: String, onLeft: () -> Unit) {
        if (mutableState.value.leavingGroup) return
        mutableState.value = mutableState.value.copy(leavingGroup = true, leaveError = null)
        dataScope.launch {
            try {
                repository.leave(groupId)
                homeworkJob?.cancel()
                val current = mutableState.value
                val archive = current.homeworkArchive?.takeUnless { it.groupId == groupId }
                if (archive == null) archiveJob?.cancel()
                mutableState.value = current.copy(
                    leavingGroup = false,
                    homework = current.homework.removeAll { it.id == groupId },
                    homeworkArchive = archive,
                    homeworkLoading = false
                )
                onLeft()
                load()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(leavingGroup = false, leaveError = "Не удалось покинуть группу. Попробуй ещё раз")
            }
        }
    }

    fun reset() {
        cancelRequests()
        loadJob?.cancel()
        homeworkJob?.cancel()
        archiveJob?.cancel()
        homeworkStatusJob?.cancel()
        mutableState.value = StudentGroupsState()
    }

}
