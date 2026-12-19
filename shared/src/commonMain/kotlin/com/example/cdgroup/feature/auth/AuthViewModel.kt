package com.example.cdgroup.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.platform.connectionError
import com.example.cdgroup.platform.isValidEmail
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UserRole(val databaseValue: String) {
    STUDENT("student"), TEACHER("teacher");

    companion object {
        fun fromDatabase(value: String?): UserRole =
            entries.firstOrNull { it.databaseValue.equals(value, ignoreCase = true) } ?: STUDENT
    }
}

data class AuthUiState(
    val restoringSession: Boolean = true,
    val restoreError: Boolean = false,
    val role: UserRole? = null,
    val isRegistration: Boolean = false,
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
    val legalRelease: LegalRelease? = null,
    val legalLoading: Boolean = false,
    val legalError: String? = null,
    val consentChecked: Boolean = false,
    val termsChecked: Boolean = false,
    val age14Checked: Boolean = false,
    val deleting: Boolean = false,
    val deletionError: String? = null,
    val account: AuthAccount? = null
)

class AuthViewModel(
    private val repository: AuthRepository,
    private val pendingRegistration: PendingRegistration
) : ViewModel() {
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState = _uiState.asStateFlow()

    init {
        restoreSession()
    }

    fun restoreSession() {
        _uiState.update { it.copy(restoringSession = true, restoreError = false) }
        viewModelScope.launch {
            try {
                val account = repository.currentAccount()
                _uiState.update { it.copy(
                    restoringSession = false,
                    account = account
                ) }
            } catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                _uiState.update { it.copy(restoringSession = false, restoreError = true) }
            }
        }
    }

    fun selectRole(role: UserRole) = _uiState.update {
        if (it.isRegistration && it.role == null) it.copy(role = role) else it
    }

    fun openSignInFromEmail(linkFailed: Boolean) {
        val email = pendingRegistration.email.orEmpty()
        _uiState.update {
            if (it.account != null || it.isLoading) it
            else it.copy(
                isRegistration = false,
                role = null,
                email = email,
                password = "",
                confirmPassword = "",
                error = if (linkFailed) "Ссылка недействительна или срок её действия истёк" else null,
                notice = null
            )
        }
    }
    fun goBack() = _uiState.update {
        when {
            it.isLoading -> it
            it.isRegistration && it.role != null ->
                it.copy(role = null, password = "", confirmPassword = "", error = null)
            else -> it.copy(isRegistration = false, password = "", error = null, notice = null)
        }
    }

    fun loadLegalRelease(onSuccess: () -> Unit = {}) {
        if (_uiState.value.legalLoading) return
        _uiState.update { it.copy(legalLoading = true, legalError = null, error = null) }
        viewModelScope.launch {
            try {
                val release = repository.legalRelease()
                _uiState.update { it.copy(legalRelease = release,
                    legalError = if (release == null) "Документы пока не опубликованы" else null,
                    consentChecked = it.consentChecked && it.legalRelease?.version == release?.version,
                    termsChecked = it.termsChecked && it.legalRelease?.termsVersion == release?.termsVersion) }
                if (release != null) onSuccess()
            }
            catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(error = "Не удалось загрузить документы. Попробуйте ещё раз",
                    legalError = "Не удалось загрузить документы. Проверьте интернет и попробуйте ещё раз") }
            } finally {
                _uiState.update { it.copy(legalLoading = false) }
            }
        }
    }
    fun setTerms(value: Boolean) = _uiState.update { it.copy(termsChecked = value, error = null) }
    fun setConsent(value: Boolean) = _uiState.update { it.copy(consentChecked = value, error = null) }
    fun setAge14(value: Boolean) = _uiState.update { it.copy(age14Checked = value, error = null) }

    fun acceptConsent() {
        val s = _uiState.value
        val release = s.legalRelease ?: return
        if (!s.consentChecked || !s.termsChecked || !s.age14Checked || s.isLoading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                repository.acceptConsent(release.version, s.age14Checked, release.termsVersion)
                val account = repository.currentAccount()
                    ?: throw AuthUserMessageException("Войдите снова")
                _uiState.update { it.copy(account = account, isLoading = false) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(isLoading = false, error = "Не удалось сохранить согласие. Попробуйте ещё раз") }
            }
        }
    }

    fun deleteAccount(password: String) {
        if (_uiState.value.deleting || password.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(deleting = true, deletionError = null) }
            try {
                repository.deleteAccount(password)
                pendingRegistration.clear()
                _uiState.value = AuthUiState(restoringSession = false,
                    notice = null, error = "Запрос принят. Аккаунт закрыт; очистка данных выполняется на сервере")
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update { it.copy(deleting = false, deletionError = e.toAuthMessage()) }
            }
        }
    }

    fun setRegistration(enabled: Boolean) {
        if (enabled) loadLegalRelease()
        _uiState.update {
        if (it.isLoading) it
        else it.copy(
            isRegistration = enabled, role = null, password = "", confirmPassword = "",
            error = null, notice = null, consentChecked = false, termsChecked = false, age14Checked = false
        )
    }
    }
    fun setEmail(value: String) = _uiState.update { it.copy(email = value, error = null) }
    fun setPassword(value: String) = _uiState.update { it.copy(password = value, error = null) }
    fun setConfirmPassword(value: String) = _uiState.update { it.copy(confirmPassword = value, error = null) }

    fun submit() {
        val state = _uiState.value
        if (state.isLoading || state.notice != null || state.account != null) return
        val role = state.role.takeIf { state.isRegistration }
        if (state.isRegistration && role == null) return
        val email = state.email.trim()
        val error = when {
            state.isRegistration && state.legalRelease == null -> "Регистрация пока недоступна: документы не опубликованы"
            state.isRegistration && !state.age14Checked -> "Подтвердите, что вам исполнилось 14 лет"
            state.isRegistration && !state.termsChecked -> "Примите условия пользования"
            state.isRegistration && !state.consentChecked -> "Для регистрации необходимо отдельное согласие на обработку данных"
            !isValidEmail(email) -> "Введите корректную почту"
            state.password.length < 8 -> "Пароль должен содержать не менее 8 символов"
            state.isRegistration && state.password != state.confirmPassword -> "Пароли не совпадают"
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(error = error) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, notice = null) }
            runCatching {
                if (role != null) repository.register(email, state.password, role, checkNotNull(state.legalRelease).version, checkNotNull(state.legalRelease).termsVersion)
                else RegistrationResult.SignedIn(repository.signIn(email, state.password))
            }.onSuccess { result ->
                when (result) {
                    is RegistrationResult.SignedIn -> {
                        if (pendingRegistration.email?.equals(email, ignoreCase = true) == true) {
                            pendingRegistration.clear()
                        }
                        _uiState.update { it.copy(account = result.account, isLoading = false, password = "", confirmPassword = "") }
                    }
                    RegistrationResult.ConfirmationRequired -> {
                        pendingRegistration.save(email)
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                isRegistration = false,
                                role = null,
                                email = email,
                                notice = "Откройте письмо и нажмите «Подтвердить почту»",
                                password = "",
                                confirmPassword = ""
                            )
                        }
                    }
                }
            }.onFailure { cause ->
                if (cause is CancellationException) throw cause
                _uiState.update { it.copy(isLoading = false, error = cause.toAuthMessage()) }
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            runCatching { repository.signOut() }
                .onSuccess { _uiState.value = AuthUiState(restoringSession = false) }
                .onFailure { cause ->
                    if (cause is CancellationException) throw cause
                    _uiState.update { it.copy(error = "Не удалось выйти. Попробуйте ещё раз") }
                }
        }
    }

}

internal fun Throwable.toAuthMessage(): String {
    if (this is AuthUserMessageException) return message ?: "Не удалось выполнить действие"
    val causes = generateSequence(this) { it.cause }.toList()
    val code = causes.filterIsInstance<AuthRestException>().firstOrNull()?.errorCode
    return when (code) {
        AuthErrorCode.OverEmailSendRateLimit -> "Слишком много писем. Попробуйте позже"
        AuthErrorCode.OverRequestRateLimit -> "Слишком много попыток. Попробуйте позже"
        AuthErrorCode.EmailNotConfirmed -> "Сначала подтвердите почту по ссылке из письма"
        AuthErrorCode.InvalidCredentials -> "Неверная почта или пароль"
        AuthErrorCode.EmailExists, AuthErrorCode.UserAlreadyExists ->
            "Аккаунт с этой почтой уже существует"
        AuthErrorCode.WeakPassword -> "Пароль слишком простой"
        AuthErrorCode.SamePassword -> "Новый пароль должен отличаться от прежнего"
        AuthErrorCode.OtpExpired -> "Код неверный или срок его действия истёк. Запросите новый"
        AuthErrorCode.EmailAddressInvalid -> "Укажите другой адрес почты"
        AuthErrorCode.EmailAddressNotAuthorized -> "На эту почту пока нельзя отправить письмо"
        AuthErrorCode.SignupDisabled, AuthErrorCode.EmailProviderDisabled ->
            "Регистрация по почте сейчас недоступна"
        AuthErrorCode.UserBanned -> "Доступ к аккаунту ограничен"
        AuthErrorCode.SessionExpired, AuthErrorCode.SessionNotFound,
        AuthErrorCode.RefreshTokenNotFound, AuthErrorCode.RefreshTokenAlreadyUsed ->
            "Сеанс завершился. Войдите снова"
        AuthErrorCode.RequestTimeout -> "Сервер не ответил. Попробуйте ещё раз"
        AuthErrorCode.ValidationFailed -> "Проверьте введённые данные"
        AuthErrorCode.CaptchaFailed -> "Не удалось пройти проверку. Попробуйте ещё раз"
        else -> connectionError(causes) ?: "Не удалось выполнить действие. Попробуйте позже"
    }
}
