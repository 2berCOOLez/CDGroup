package com.example.cdgroup.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cdgroup.platform.isValidEmail
import io.github.jan.supabase.auth.exception.AuthErrorCode
import io.github.jan.supabase.auth.exception.AuthRestException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val RECOVERY_CODE_LENGTH = 8

enum class RecoveryStep { Email, Code, Password, Complete }

data class PasswordRecoveryState(
    val active: Boolean = false,
    val step: RecoveryStep = RecoveryStep.Email,
    val email: String = "",
    val code: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val loading: Boolean = false,
    val resendInSeconds: Int = 0,
    val error: String? = null
)

class PasswordRecoveryViewModel(private val createRepository: () -> PasswordRecoveryRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(PasswordRecoveryState())
    val state = mutableState.asStateFlow()
    private class Session(val repository: PasswordRecoveryRepository, val job: Job, val scope: CoroutineScope)
    private var session: Session? = null
    private var cooldown: Job? = null

    fun open(email: String) {
        cancel()
        val repository = createRepository()
        val job = viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() }
            finally { withContext(NonCancellable) { repository.close() } }
        }
        session = Session(repository, job, CoroutineScope(viewModelScope.coroutineContext + job))
        mutableState.value = PasswordRecoveryState(active = true, email = email.trim())
    }

    fun cancel() {
        val old = session
        session = null
        cooldown?.cancel()
        old?.job?.cancel()
        mutableState.value = PasswordRecoveryState()
    }

    fun setEmail(value: String) {
        val state = mutableState.value
        if (!state.loading && state.step == RecoveryStep.Email) mutableState.value = state.copy(email = value, error = null)
    }

    fun setCode(value: String) {
        val state = mutableState.value
        if (!state.loading && state.step == RecoveryStep.Code) {
            mutableState.value = state.copy(code = value.filter { it in '0'..'9' }.take(RECOVERY_CODE_LENGTH), error = null)
        }
    }

    fun setPassword(value: String) {
        val state = mutableState.value
        if (!state.loading && state.step == RecoveryStep.Password) mutableState.value = state.copy(password = value, error = null)
    }

    fun setConfirmPassword(value: String) {
        val state = mutableState.value
        if (!state.loading && state.step == RecoveryStep.Password) mutableState.value = state.copy(confirmPassword = value, error = null)
    }

    fun submit() {
        val state = mutableState.value
        if (!state.active || state.loading) return
        when (state.step) {
            RecoveryStep.Email -> requestCode()
            RecoveryStep.Code -> verifyCode()
            RecoveryStep.Password -> savePassword()
            RecoveryStep.Complete -> cancel()
        }
    }

    fun resend() {
        val state = mutableState.value
        if (state.step == RecoveryStep.Code && state.resendInSeconds == 0) requestCode()
    }

    fun changeEmail() {
        if (!mutableState.value.loading) open(mutableState.value.email)
    }

    private fun requestCode() {
        val snapshot = mutableState.value
        if (snapshot.loading || snapshot.step !in listOf(RecoveryStep.Email, RecoveryStep.Code)) return
        val email = snapshot.email.trim()
        if (!isValidEmail(email)) {
            mutableState.value = snapshot.copy(error = "Введите корректную почту")
            return
        }
        execute { current ->
            current.repository.requestCode(email)
            if (session === current) {
                mutableState.value = mutableState.value.copy(step = RecoveryStep.Code, email = email, code = "", loading = false)
                startCooldown(current)
            }
        }
    }

    private fun verifyCode() {
        val snapshot = mutableState.value
        if (snapshot.code.length != RECOVERY_CODE_LENGTH) {
            mutableState.value = snapshot.copy(error = "Введите восьмизначный код из письма")
            return
        }
        execute { current ->
            current.repository.verifyCode(snapshot.email, snapshot.code)
            if (session === current) {
                cooldown?.cancel()
                mutableState.value = mutableState.value.copy(step = RecoveryStep.Password, code = "", loading = false)
            }
        }
    }

    private fun savePassword() {
        val snapshot = mutableState.value
        val error = when {
            snapshot.password.length < 8 -> "Пароль должен содержать не менее 8 символов"
            snapshot.password != snapshot.confirmPassword -> "Пароли не совпадают"
            else -> null
        }
        if (error != null) { mutableState.value = snapshot.copy(error = error); return }
        execute { current ->
            current.repository.updatePassword(snapshot.password)
            if (session === current) {
                mutableState.value = mutableState.value.copy(
                    step = RecoveryStep.Complete, loading = false, password = "", confirmPassword = ""
                )
            }
        }
    }

    private fun execute(action: suspend (Session) -> Unit) {
        val current = session ?: return
        if (mutableState.value.loading) return
        mutableState.value = mutableState.value.copy(loading = true, error = null)
        current.scope.launch {
            try { action(current) }
            catch (cause: Throwable) {
                if (cause is CancellationException) throw cause
                if (session === current) {
                    val code = (cause as? AuthRestException)?.errorCode
                    val expired = mutableState.value.step == RecoveryStep.Password && code in setOf(
                        AuthErrorCode.SessionExpired, AuthErrorCode.SessionNotFound, AuthErrorCode.BadJwt,
                        AuthErrorCode.NoAuthorization, AuthErrorCode.RefreshTokenNotFound
                    )
                    mutableState.value = mutableState.value.copy(
                        loading = false,
                        step = if (expired) RecoveryStep.Email else mutableState.value.step,
                        password = if (expired) "" else mutableState.value.password,
                        confirmPassword = if (expired) "" else mutableState.value.confirmPassword,
                        error = if (expired) "Сеанс восстановления истёк. Запросите новый код" else cause.toAuthMessage()
                    )
                }
            }
        }
    }

    private fun startCooldown(current: Session) {
        cooldown?.cancel()
        mutableState.value = mutableState.value.copy(resendInSeconds = 60)
        cooldown = current.scope.launch {
            repeat(60) {
                delay(1_000)
                if (session === current) mutableState.value = mutableState.value.copy(resendInSeconds = 59 - it)
            }
        }
    }
}
