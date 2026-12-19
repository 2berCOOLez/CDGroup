package com.example.cdgroup.feature.profile

import com.example.cdgroup.data.SessionViewModel
import com.example.cdgroup.feature.common.ProfileRules
import com.example.cdgroup.feature.common.UsernameRules
import com.example.cdgroup.feature.common.isValidUsername
import com.example.cdgroup.feature.common.normalizeUsername
import com.example.cdgroup.platform.Photo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val loading: Boolean = true,
    val saving: Boolean = false,
    val saved: UserProfile? = null,
    val draft: UserProfile? = null,
    val avatarChanged: Boolean = false,
    val avatarRemoved: Boolean = false,
    val error: String? = null
) {
    val editing: Boolean get() = draft != null
    val complete: Boolean get() = saved?.isComplete == true
    private val displayed: UserProfile get() = draft ?: saved ?: UserProfile()
    val fullName: String get() = displayed.fullName
    val username: String get() = displayed.username
    val bio: String get() = displayed.bio
    val avatar: Photo? get() = displayed.avatar
}

class ProfileViewModel(private val repository: ProfileRepository) : SessionViewModel() {
    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState = _uiState.asStateFlow()
    private var loadJob: Job? = null

    suspend fun loadStudentStats(groupId: String, studentId: String) =
        repository.loadStudentStats(groupId, studentId)

    suspend fun findPublicProfile(userId: String) =
        repository.findPublicProfile(userId)

    fun load() {
        if (_uiState.value.saving) return
        loadJob?.cancel()
        _uiState.update { it.copy(loading = true, error = null) }
        loadJob = dataScope.launch {
            try {
                val profile = repository.load()
                currentCoroutineContext().ensureActive()
                _uiState.value = ProfileUiState(
                    loading = false,
                    saved = profile,
                    draft = profile.takeUnless { it.isComplete }
                )
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                _uiState.update { it.copy(loading = false, error = "Не удалось загрузить профиль. Попробуйте ещё раз") }
            }
        }
    }

    fun reset() {
        cancelRequests()
        _uiState.value = ProfileUiState()
    }

    fun edit() = _uiState.update {
        if (it.loading || it.saving) it
        else it.copy(draft = it.draft ?: it.saved ?: UserProfile(), error = null)
    }

    fun cancel() = _uiState.update {
        if (it.saving) it
        else it.copy(draft = it.saved?.takeUnless(UserProfile::isComplete), avatarChanged = false, avatarRemoved = false, error = null)
    }

    private fun updateDraft(change: (UserProfile) -> UserProfile) = _uiState.update {
        if (it.loading || it.saving) it
        else it.copy(draft = change(it.draft ?: it.saved ?: UserProfile()), error = null)
    }

    fun setName(value: String) = updateDraft { it.copy(fullName = value) }
    fun setUsername(value: String) = updateDraft { it.copy(username = value.lowercase()) }
    fun setBio(value: String) = updateDraft { it.copy(bio = value.take(ProfileRules.bioMaxLength)) }
    fun removeAvatar() {
        if (_uiState.value.loading || _uiState.value.saving) return
        updateDraft { it.copy(avatar = null) }
        _uiState.update { it.copy(avatarChanged = false, avatarRemoved = true) }
    }

    fun setAvatar(bytes: ByteArray?) {
        if (_uiState.value.loading || _uiState.value.saving) return
        if (bytes == null) _uiState.update { it.copy(error = "Не удалось открыть фото. Выберите другое") }
        else {
            updateDraft { it.copy(avatar = Photo(bytes)) }
            _uiState.update { it.copy(avatarChanged = true, avatarRemoved = false) }
        }
    }

    fun save(onSaved: () -> Unit = {}) {
        val state = _uiState.value
        if (state.loading || state.saving || state.draft == null) return
        val name = ProfileRules.normalizeName(state.fullName)
        val username = normalizeUsername(state.username)
        val error = when {
            name.length !in ProfileRules.nameMinLength..ProfileRules.nameMaxLength -> "Введите имя и фамилию (от ${ProfileRules.nameMinLength} до ${ProfileRules.nameMaxLength} символов)"
            !isValidUsername(username) -> UsernameRules.validationMessage
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        loadJob?.cancel()
        _uiState.update { it.copy(saving = true, error = null) }
        dataScope.launch {
            try {
                val profile = repository.save(name, username, state.bio.trim(), state.avatar?.takeIf { state.avatarChanged }?.copyBytes(), state.avatarRemoved)
                currentCoroutineContext().ensureActive()
                _uiState.value = ProfileUiState(loading = false, saved = profile)
                onSaved()
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                val message = if (cause.message?.contains("profiles_username_unique") == true ||
                    cause.message?.contains("23505") == true) "Этот юзернейм уже занят"
                else "Не удалось сохранить профиль. Попробуйте ещё раз"
                _uiState.update { it.copy(saving = false, error = message) }
            }
        }
    }

}
