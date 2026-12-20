package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.group.HomeworkAttempt
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class TeacherHomeworkState(
    val groupId: String? = null,
    val current: TeacherHomeworkEntry? = null,
    val loading: Boolean = false,
    val error: Boolean = false,
    val archive: PersistentList<TeacherHomeworkEntry> = persistentListOf(),
    val archiveHasMore: Boolean = false,
    val archiveLoading: Boolean = false,
    val archiveError: Boolean = false
)

class TeacherHomeworkViewModel(private val repository: TeacherHomeworkRepository) : SessionViewModel() {
    private val mutableState = MutableStateFlow(TeacherHomeworkState())
    val state = mutableState.asStateFlow()

    fun load(groupId: String, onSuccess: (() -> Unit)? = null) {
        cancelRequests()
        val previous = mutableState.value.takeIf { it.groupId == groupId }
            ?: TeacherHomeworkState(groupId = groupId)
        // Preserve the card's contents and height during refresh and on transient errors.
        mutableState.value = previous.copy(loading = true, error = false, archiveLoading = false)
        dataScope.launch {
            try {
                val recent = repository.recent(groupId)
                currentCoroutineContext().ensureActive()
                mutableState.value = TeacherHomeworkState(
                    groupId = groupId, current = recent.firstOrNull(),
                    archive = recent.drop(1).take(3).toPersistentList(), archiveHasMore = recent.size > 4
                )
                onSuccess?.invoke()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(loading = false, error = true)
            }
        }
    }

    fun loadMore() {
        val current = mutableState.value
        val groupId = current.groupId ?: return
        val cursor = current.archive.lastOrNull()?.assignment?.messageId ?: return
        if (current.loading || current.archiveLoading || !current.archiveHasMore) return
        mutableState.value = current.copy(archiveLoading = true, archiveError = false)
        dataScope.launch {
            try {
                val page = repository.previous(groupId, cursor)
                currentCoroutineContext().ensureActive()
                val snapshot = mutableState.value
                mutableState.value = snapshot.copy(
                    archive = snapshot.archive.addAll(page.take(30)),
                    archiveHasMore = page.size > 30, archiveLoading = false
                )
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(archiveLoading = false, archiveError = true)
            }
        }
    }

    internal suspend fun work(groupId: String, messageId: String): List<TeacherHomeworkWork> {
        val work = repository.work(groupId, messageId)
        val current = mutableState.value
        if (current.groupId == groupId) {
            val submitted = work.count { it.attempt != null }
            fun update(entry: TeacherHomeworkEntry) = if (entry.assignment.messageId == messageId) {
                entry.copy(submitted = submitted)
            } else entry
            mutableState.value = current.copy(
                current = current.current?.let(::update), archive = current.archive.map(::update).toPersistentList()
            )
        }
        return work
    }

    internal suspend fun history(groupId: String, messageId: String, studentId: String): List<HomeworkAttempt> =
        repository.history(groupId, messageId, studentId)

    internal suspend fun review(attempt: HomeworkAttempt, accept: Boolean, comment: String): HomeworkAttempt =
        repository.review(attempt, accept, comment)

    fun reset() {
        cancelRequests()
        mutableState.value = TeacherHomeworkState()
    }
}
