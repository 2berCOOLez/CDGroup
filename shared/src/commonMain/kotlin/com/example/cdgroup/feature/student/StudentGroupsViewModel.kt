package com.example.cdgroup.feature.student

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.group.Group
import com.example.cdgroup.feature.group.GroupRepository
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
    val dueAt: Instant? = null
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
    val postedAt: Instant? = null
)

@Immutable
data class ArchivedStudentHomework(
    val assignment: StudentHomework,
    val postedAt: Instant?,
    val completed: Boolean?
)

@Immutable
data class StudentHomeworkArchive(
    val groupId: String,
    val groupName: String,
    val beforeMessageId: String,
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
    val completed: Boolean? = null
) {
    fun assignment() = StudentHomework(messageId, guildId, channelId, content, attachmentNames.toPersistentList(), dueAt?.let(Instant::parse))

    fun archivedAssignment() = ArchivedStudentHomework(assignment(), postedAt?.let(Instant::parse), completed)

    fun group() = StudentHomeworkGroup(
        checkNotNull(groupId), checkNotNull(groupName), assignment(), archiveCount, completed == true,
        postedAt?.let(Instant::parse)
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
    val savingHomeworkGroupId: String? = null,
    val homeworkStatusErrorGroupId: String? = null,
    val loading: Boolean = true,
    val respondingId: String? = null,
    val invitationError: InvitationResponseError? = null,
    val error: String? = null
)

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
        if (homeworkJob?.isActive == true || homeworkStatusJob?.isActive == true) return
        mutableState.value = mutableState.value.copy(homeworkLoading = true, homeworkError = false)
        homeworkJob = dataScope.launch {
            try {
                val groups = client.postgrest.rpc("get_student_homework_with_deadlines").decodeList<HomeworkRow>()
                mutableState.value = mutableState.value.copy(
                    homework = groups.map(HomeworkRow::group).toPersistentList(),
                    homeworkLoading = false,
                    homeworkStatusErrorGroupId = null
                )
                onSuccess?.invoke()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(homeworkLoading = false, homeworkError = true)
            }
        }
    }

    fun openHomeworkArchive(group: StudentHomeworkGroup) {
        archiveJob?.cancel()
        mutableState.value = mutableState.value.copy(
            homeworkArchive = StudentHomeworkArchive(
                groupId = group.id,
                groupName = group.name,
                beforeMessageId = group.current.messageId
            )
        )
        loadMoreHomeworkArchive()
    }

    fun loadMoreHomeworkArchive() {
        val snapshot = mutableState.value.homeworkArchive ?: return
        if (snapshot.loading || !snapshot.hasMore) return
        mutableState.value = mutableState.value.copy(homeworkArchive = snapshot.copy(loading = true, error = false))
        archiveJob = dataScope.launch {
            try {
                val page = client.postgrest.rpc("get_student_homework_archive", buildJsonObject {
                    put("p_group_id", snapshot.groupId)
                    put("p_before_message_id", snapshot.beforeMessageId)
                }).decodeList<HomeworkRow>()
                val assignments = page.map(HomeworkRow::archivedAssignment)
                mutableState.value = mutableState.value.copy(
                    homeworkArchive = snapshot.copy(
                        assignments = snapshot.assignments.addAll(assignments),
                        beforeMessageId = assignments.lastOrNull()?.assignment?.messageId ?: snapshot.beforeMessageId,
                        hasMore = page.isNotEmpty(),
                        error = false
                    )
                )
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(homeworkArchive = snapshot.copy(error = true))
            }
        }
    }

    fun setHomeworkDone(group: StudentHomeworkGroup, done: Boolean) {
        val snapshot = mutableState.value
        if (snapshot.homeworkLoading || snapshot.savingHomeworkGroupId != null || group.completed == done) return
        val index = snapshot.homework.indexOf(group)
        if (index < 0) return
        mutableState.value = snapshot.copy(
            homework = snapshot.homework.set(index, group.copy(completed = done)),
            savingHomeworkGroupId = group.id,
            homeworkStatusErrorGroupId = null
        )
        homeworkStatusJob = dataScope.launch {
            try {
                client.postgrest.rpc("set_student_homework_done", buildJsonObject {
                    put("p_group_id", group.id)
                    put("p_message_id", group.current.messageId)
                    put("p_done", done)
                })
                val refreshed = client.postgrest.rpc("get_student_homework_with_deadlines").decodeList<HomeworkRow>()
                mutableState.value = mutableState.value.copy(
                    homework = refreshed.map(HomeworkRow::group).toPersistentList(),
                    savingHomeworkGroupId = null
                )
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                val current = mutableState.value
                val failedIndex = current.homework.indexOfFirst {
                    it.id == group.id && it.current.messageId == group.current.messageId
                }
                val restored = if (failedIndex >= 0) {
                    current.homework.set(failedIndex, current.homework[failedIndex].copy(completed = group.completed))
                } else {
                    current.homework
                }
                mutableState.value = current.copy(
                    homework = restored,
                    savingHomeworkGroupId = null,
                    homeworkStatusErrorGroupId = group.id
                )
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
