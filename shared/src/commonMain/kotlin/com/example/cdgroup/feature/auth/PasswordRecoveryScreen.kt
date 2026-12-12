package com.example.cdgroup.feature.auth

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted

@Composable
internal fun PasswordRecoveryScreen(
    state: PasswordRecoveryState,
    onEmailChange: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onResend: () -> Unit,
    onChangeEmail: () -> Unit,
    onCancel: () -> Unit
) {
    BackHandler(onBack = onCancel)
    AuthGlassPanel("Назад ко входу", onCancel) {
        Brand()
        Spacer(Modifier.height(15.dp))
        Text(
            when (state.step) {
                RecoveryStep.Email -> "Забыли пароль?"
                RecoveryStep.Code -> "Код из письма"
                RecoveryStep.Password -> "Новый пароль"
                RecoveryStep.Complete -> "Пароль изменён"
            },
            color = GlassInk, fontSize = 28.sp, lineHeight = 34.sp, textAlign = TextAlign.Center,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            when (state.step) {
                RecoveryStep.Email -> "Укажите почту аккаунта. Мы отправим код для восстановления доступа."
                RecoveryStep.Code -> "Если аккаунт ${state.email} существует, на эту почту отправлен код. Введите его ниже."
                RecoveryStep.Password -> "Придумайте новый пароль длиной не менее 8 символов."
                RecoveryStep.Complete -> "Теперь войдите в CDGroup с новым паролем."
            },
            color = GlassMuted, textAlign = TextAlign.Center, fontSize = 15.sp, lineHeight = 22.sp
        )
        Spacer(Modifier.height(22.dp))
        when (state.step) {
            RecoveryStep.Email -> CredentialsField(
                "Электронная почта", state.email, onEmailChange, KeyboardType.Email, onSubmit, "email"
            )
            RecoveryStep.Code -> CredentialsField(
                "Код из письма", state.code, onCodeChange, KeyboardType.Number, onSubmit, "one-time-code"
            )
            RecoveryStep.Password -> {
                CredentialsField("Новый пароль", state.password, onPasswordChange, KeyboardType.Password, onSubmit, "new-password")
                Spacer(Modifier.height(10.dp))
                CredentialsField(
                    "Повторите пароль", state.confirmPassword, onConfirmPasswordChange,
                    KeyboardType.Password, onSubmit, "new-password",
                    isError = state.confirmPassword.isNotEmpty() && state.password != state.confirmPassword
                )
            }
            RecoveryStep.Complete -> Unit
        }
        state.error?.let { AuthError(it) }
        Spacer(Modifier.height(18.dp))
        AuthButton(
            when (state.step) {
                RecoveryStep.Email -> "Отправить код"
                RecoveryStep.Code -> "Подтвердить код"
                RecoveryStep.Password -> "Сохранить пароль"
                RecoveryStep.Complete -> "Перейти ко входу"
            }, onClick = onSubmit, loading = state.loading
        )
        if (state.step == RecoveryStep.Code) {
            TextButton(onClick = onResend, enabled = !state.loading && state.resendInSeconds == 0) {
                Text(if (state.resendInSeconds > 0) "Отправить снова через ${state.resendInSeconds} с" else "Отправить код снова")
            }
            TextButton(onClick = onChangeEmail, enabled = !state.loading) { Text("Указать другую почту") }
        }
    }
}
