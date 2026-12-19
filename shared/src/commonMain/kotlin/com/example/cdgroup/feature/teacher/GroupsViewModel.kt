package com.example.cdgroup.feature.teacher

import androidx.compose.runtime.Immutable
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.group.Group
import com.example.cdgroup.feature.group.GroupRepository
import com.example.cdgroup.feature.common.isValidUsername
import com.example.cdgroup.feature.common.normalizeUsername
import com.example.cdgroup.feature.common.UsernameRules
import com.example.cdgroup.platform.Photo
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Immutable
data class GroupsUiState(
    val groups: PersistentList<Group> = persistentListOf(),
    val loading: Boolean = true,
    val creating: Boolean = false,
    val createError: String? = null,
    val deleting: Boolean = false,
    val deleteError: String? = null,
    val error: String? = null
)

class GroupsViewModel(private val client: SupabaseClient, private val repository: GroupRepository) : SessionViewModel() {
    private val mutableState = MutableStateFlow(GroupsUiState())
    val state = combine(mutableState, repository.groups) { ui, groups -> ui.copy(groups = groups) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, GroupsUiState())
    private var loadJob: kotlinx.coroutines.Job? = null

    fun load() {
        loadJob?.cancel()
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        loadJob = dataScope.launch {
            try {
                repository.loadList(teacherOnly = true)
                mutableState.value = mutableState.value.copy(loading = false)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                mutableState.value = mutableState.value.copy(loading = false, error = "Не удалось загрузить группы")
            }
        }
    }

    fun clearCreateError() {
        mutableState.value = mutableState.value.copy(createError = null)
    }

    fun create(
        name: String,
        description: String,
        badgeColor: String,
        usernames: List<String>,
        cover: Photo?,
        avatar: Photo?,
        emoji: String,
        currencyName: String,
        onCreated: (Group, Map<String, String>, List<String>) -> Unit
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || mutableState.value.creating) return
        val teacherId = client.auth.currentUserOrNull()?.id ?: return
        mutableState.value = mutableState.value.copy(creating = true, createError = null)
        dataScope.launch {
            val group = try {
                repository.create(cleanName, description, badgeColor, emoji, currencyName)
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                if (client.auth.currentUserOrNull()?.id == teacherId) {
                    mutableState.value = mutableState.value.copy(
                        creating = false,
                        createError = "Не удалось создать группу. Попробуйте ещё раз"
                    )
                }
                return@launch
            }

            val failedPhotos = mutableListOf<String>()
            savePhoto(group.id, teacherId, cover, "cover", failedPhotos)
            savePhoto(group.id, teacherId, avatar, "avatar", failedPhotos)
            val savedGroup = repository.groups.value.first { it.id == group.id }

            val invitationErrors = mutableMapOf<String, String>()
            for (username in usernames.distinct()) {
                if (client.auth.currentUserOrNull()?.id != teacherId) return@launch
                sendInvitation(group.id, username)?.let { invitationErrors[username] = it }
            }
            if (client.auth.currentUserOrNull()?.id != teacherId) return@launch
            mutableState.value = mutableState.value.copy(creating = false)
            onCreated(savedGroup, invitationErrors, failedPhotos)
        }
    }

    private suspend fun savePhoto(
        groupId: String,
        teacherId: String,
        photo: Photo?,
        kind: String,
        failures: MutableList<String>
    ): String? {
        if (photo == null || client.auth.currentUserOrNull()?.id != teacherId) return null
        return try {
            repository.savePhoto(groupId, kind, photo)
        } catch (cause: CancellationException) {
            throw cause
        } catch (_: Exception) {
            failures += if (kind == "cover") "шапка" else "аватарка"
            null
        }
    }

    fun clearDeleteError() {
        mutableState.value = mutableState.value.copy(deleteError = null)
    }

    fun deleteGroup(groupId: String, onDeleted: () -> Unit) {
        if (mutableState.value.deleting) return
        val teacherId = client.auth.currentUserOrNull()?.id ?: return
        mutableState.value = mutableState.value.copy(deleting = true, deleteError = null)
        dataScope.launch {
            try {
                repository.delete(groupId)
                if (client.auth.currentUserOrNull()?.id == teacherId) {
                    val current = mutableState.value
                    mutableState.value = current.copy(deleting = false)
                    onDeleted()
                }
            } catch (cause: CancellationException) {
                throw cause
            } catch (_: Exception) {
                if (client.auth.currentUserOrNull()?.id == teacherId) {
                    mutableState.value = mutableState.value.copy(deleting = false, deleteError = "Не удалось подтвердить удаление. Попробуй ещё раз")
                }
            }
        }
    }

    fun reset() {
        cancelRequests()
        mutableState.value = GroupsUiState()
    }

    fun resetGroups() = repository.reset()

    suspend fun sendInvitation(groupId: String, username: String): String? {
        val normalized = normalizeUsername(username)
        if (!isValidUsername(normalized)) return UsernameRules.validationMessage
        return try {
            client.postgrest.rpc("send_group_invitation", buildJsonObject {
                put("p_group_id", groupId)
                put("p_username", normalized)
            })
            null
        } catch (cause: CancellationException) {
            throw cause
        } catch (cause: Exception) {
            if (cause.message?.contains("already_member") == true) "Ученик уже в этой группе"
            else if (cause.message?.contains("student_not_found") == true) "Ученик с таким юзернеймом не найден. Проверь написание"
            else "Не удалось отправить приглашение"
        }
    }

}
