package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import com.example.cdgroup.data.SessionViewModel
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    val archiveLoading: Boolean = false,
    val archiveLoaded: Boolean = false,
    val archiveError: Boolean = false,
    val archiveHasMore: Boolean = false
)

class TeacherHomeworkViewModel(private val repository: TeacherHomeworkRepository) : SessionViewModel() {
    private val mutableState = MutableStateFlow(TeacherHomeworkState())
    val state = mutableState.asStateFlow()
    private var archiveJob: Job? = null

    fun load(groupId: String, onSuccess: (() -> Unit)? = null) {
        cancelRequests()
        mutableState.value = TeacherHomeworkState(groupId = groupId, loading = true)
        dataScope.launch {
            try {
                val latest = repository.latest(groupId)
                currentCoroutineContext().ensureActive()
                mutableState.value = TeacherHomeworkState(groupId = groupId, current = latest)
                onSuccess?.invoke()
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(loading = false, error = true)
            }
        }
    }

    fun openArchive() {
        val snapshot = mutableState.value
        if (snapshot.loading || snapshot.error || snapshot.groupId == null) return
        archiveJob?.cancel()
        mutableState.value = snapshot.copy(
            archive = persistentListOf(), archiveLoading = false, archiveLoaded = false,
            archiveError = false, archiveHasMore = snapshot.current != null
        )
        loadMoreArchive()
    }

    fun loadMoreArchive() {
        val snapshot = mutableState.value
        val groupId = snapshot.groupId ?: return
        if (snapshot.loading || snapshot.error || snapshot.archiveLoading ||
            (snapshot.archiveLoaded && !snapshot.archiveHasMore)
        ) return
        val before = snapshot.archive.lastOrNull() ?: snapshot.current
        if (before == null) {
            mutableState.value = snapshot.copy(archiveLoaded = true)
            return
        }
        mutableState.value = snapshot.copy(archiveLoading = true, archiveError = false)
        archiveJob = dataScope.launch {
            try {
                val page = repository.archive(groupId, before)
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(
                    archive = snapshot.archive.addAll(page.assignments), archiveLoaded = true,
                    archiveLoading = false, archiveHasMore = page.hasMore
                )
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                currentCoroutineContext().ensureActive()
                mutableState.value = mutableState.value.copy(archiveLoading = false, archiveError = true)
            }
        }
    }

    fun reset() {
        cancelRequests()
        mutableState.value = TeacherHomeworkState()
    }
}
