package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import com.example.cdgroup.data.SessionViewModel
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
    val archive: PersistentList<TeacherHomeworkEntry> = persistentListOf()
)

class TeacherHomeworkViewModel(private val repository: TeacherHomeworkRepository) : SessionViewModel() {
    private val mutableState = MutableStateFlow(TeacherHomeworkState())
    val state = mutableState.asStateFlow()

    fun load(groupId: String, onSuccess: (() -> Unit)? = null) {
        cancelRequests()
        val previous = mutableState.value.takeIf { it.groupId == groupId }
            ?: TeacherHomeworkState(groupId = groupId)
        // Preserve the card's contents and height during refresh and on transient errors.
        mutableState.value = previous.copy(loading = true, error = false)
        dataScope.launch {
            try {
                val recent = repository.recent(groupId)
                currentCoroutineContext().ensureActive()
                mutableState.value = TeacherHomeworkState(
                    groupId = groupId, current = recent.firstOrNull(),
                    archive = recent.drop(1).take(3).toPersistentList()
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

    fun reset() {
        cancelRequests()
        mutableState.value = TeacherHomeworkState()
    }
}
