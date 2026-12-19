package com.example.cdgroup.feature.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.platform.WebSubmitOnEnter
import com.example.cdgroup.platform.rememberOpenMailApp
import com.example.cdgroup.ui.components.GlassAccent as Accent
import com.example.cdgroup.ui.components.FixedBackButtonLayout
import com.example.cdgroup.ui.components.GlassInk as Ink
import com.example.cdgroup.ui.components.GlassMuted as Muted
import com.example.cdgroup.ui.components.glassCard
import com.example.cdgroup.ui.components.RoundedButton

private val FieldError = Color(0xFFA4262C)
private val FieldBorder = Color(0xFF7D8CA8)
private val ControlShape = RoundedCornerShape(16.dp)

@Composable
internal fun RoleSelectionScreen(onBack: () -> Unit, onRoleSelected: (UserRole) -> Unit) {
    val colors = LocalAppColors.current
    val roleBorder = if (colors.isDark) Color.White.copy(alpha = 0.14f) else FieldBorder
    val roleFill = Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.54f)
    BackHandler(onBack = onBack)
    AuthGlassPanel(backLabel = "Назад ко входу", onBack = onBack) {
        Brand()
        Spacer(Modifier.height(12.dp))
        Text("Выберите роль", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(24.dp))
        RoundedButton(
            onClick = { onRoleSelected(UserRole.STUDENT) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, roleBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = roleFill, contentColor = Ink
            )
        ) {
            Text("Я ученик", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        RoundedButton(
            onClick = { onRoleSelected(UserRole.TEACHER) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            shape = ControlShape,
            border = BorderStroke(1.dp, roleBorder),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = roleFill, contentColor = Ink
            )
        ) {
            Text("Я учитель", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun CredentialsScreen(
    state: AuthUiState,
    onBack: (() -> Unit)?,
    onRegistrationChange: (Boolean) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onForgotPassword: () -> Unit,
    onSubmit: () -> Unit,
    onConsentChange: (Boolean) -> Unit,
    onAge14Change: (Boolean) -> Unit
) {
    if (onBack != null) BackHandler(onBack = onBack)
    val notice = state.notice
    val title = when {
        notice != null -> "Подтвердите почту"
        state.isRegistration -> "Регистрация"
        else -> "Вход"
    }

    AuthGlassPanel(
        backLabel = if (state.isRegistration) "Назад к выбору роли" else "Назад ко входу",
        onBack = onBack
    ) {
        Brand()
        Spacer(Modifier.height(15.dp))
        Text(
            title, color = Ink, textAlign = TextAlign.Center, fontSize = 30.sp,
            lineHeight = 36.sp, letterSpacing = (-0.7).sp, fontWeight = FontWeight.SemiBold
        )
        if (notice != null) {
            EmailConfirmation(notice, onSignIn = { onRegistrationChange(false) })
        } else {
            if (state.isRegistration) {
                val role = if (state.role == UserRole.TEACHER) "учителя" else "ученика"
                Text(
                    "Для $role", color = Muted, fontSize = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            Spacer(Modifier.height(22.dp))
            val submit = { if (!state.isLoading) onSubmit() }
            CredentialsField("Электронная почта", state.email, onEmailChange, KeyboardType.Email, submit,
                autocomplete = "username")
            Spacer(Modifier.height(10.dp))
            CredentialsField("Пароль", state.password, onPasswordChange, KeyboardType.Password, submit,
                autocomplete = if (state.isRegistration) "new-password" else "current-password")
            if (!state.isRegistration) {
                TextButton(onClick = onForgotPassword, enabled = !state.isLoading) {
                    Text("Забыли пароль?", color = Accent)
                }
            }
            if (state.isRegistration) {
                Spacer(Modifier.height(10.dp))
                CredentialsField(
                    "Повторите пароль", state.confirmPassword, onConfirmPasswordChange,
                    KeyboardType.Password, submit,
                    autocomplete = "new-password",
                    isError = state.confirmPassword.isNotEmpty() && state.password != state.confirmPassword
                )
            }
            if (state.isRegistration) ConsentControls(state, onConsentChange, onAge14Change)
            if (state.error != null) AuthError(state.error)
            Spacer(Modifier.height(18.dp))
            AuthButton(
                if (state.isRegistration) "Зарегистрироваться" else "Войти",
                onClick = onSubmit,
                loading = state.isLoading
            )
            TextButton(
                onClick = { onRegistrationChange(!state.isRegistration) },
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = Accent)
            ) {
                Text(
                    if (state.isRegistration) "Уже есть аккаунт? Войти" else "Нет аккаунта? Зарегистрироваться",
                    textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun EmailConfirmation(notice: String, onSignIn: () -> Unit) {
    val openMailApp = rememberOpenMailApp()
    val uriHandler = LocalUriHandler.current
    var showMailServices by remember { mutableStateOf(false) }
    Text(
        notice, color = Muted, fontSize = 16.sp, lineHeight = 23.sp,
        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp, bottom = 22.dp)
    )
    AuthButton("Открыть почту", onClick = { if (!openMailApp()) showMailServices = true })
    TextButton(onClick = onSignIn, colors = ButtonDefaults.textButtonColors(contentColor = Accent)) {
        Text("Перейти ко входу", fontWeight = FontWeight.SemiBold)
    }
    if (showMailServices) {
        BackHandler { showMailServices = false }
        AlertDialog(
            onDismissRequest = { showMailServices = false },
            title = { Text("Открыть почту") },
            text = {
                Column {
                    for ((name, url) in MailServices) {
                        TextButton(
                            onClick = {
                                showMailServices = false
                                uriHandler.openUri(url)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.textButtonColors(contentColor = Accent)
                        ) {
                            Text(name)
                        }
                    }
                }
            },
            confirmButton = {
                RoundedButton(
                    onClick = { showMailServices = false },
                    shape = ButtonDefaults.textShape,
                    colors = ButtonDefaults.textButtonColors(),
                    contentPadding = ButtonDefaults.TextButtonContentPadding
                ) { Text("Закрыть") }
            }
        )
    }
}

private val MailServices = listOf(
    "Gmail" to "https://mail.google.com/",
    "Яндекс Почта" to "https://mail.yandex.ru/",
    "Почта Mail" to "https://e.mail.ru/",
    "Outlook" to "https://outlook.live.com/mail/"
)

@Composable
internal fun Brand() {
    Text("CDG", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
}

@Composable
internal fun AuthError(message: String) {
    Text(message, color = FieldError, fontSize = 14.sp, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
}

@Composable
internal fun AuthButton(label: String, onClick: () -> Unit, loading: Boolean = false) {
    RoundedButton(
        onClick = onClick,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = Accent,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF5067C7),
            disabledContentColor = Color.White
        )
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White)
        } else {
            Text(label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun CredentialsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    onSubmit: () -> Unit,
    autocomplete: String,
    isError: Boolean = false
) {
    PlatformCredentialsField(label, value, onValueChange, keyboardType, onSubmit, autocomplete, isError) {
        ComposeCredentialsField(label, value, onValueChange, keyboardType, onSubmit, isError)
    }
}

@Composable
internal expect fun PlatformCredentialsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    onSubmit: () -> Unit,
    autocomplete: String,
    isError: Boolean,
    fallback: @Composable () -> Unit
)

@Composable
private fun ComposeCredentialsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    onSubmit: () -> Unit,
    isError: Boolean
) {
    var focused by remember { mutableStateOf(false) }
    WebSubmitOnEnter(focused, onSubmit)
    val colors = LocalAppColors.current
    val fieldBackground = Color.White.copy(alpha = 0.07f)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(label) },
        textStyle = TextStyle(fontSize = 16.sp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        visualTransformation = if (keyboardType == KeyboardType.Password) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
        isError = isError,
        supportingText = if (isError) ({ Text("Пароли не совпадают") }) else null,
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label },
        shape = ControlShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Ink,
            unfocusedTextColor = Ink,
            errorTextColor = Ink,
            focusedContainerColor = if (colors.isDark) fieldBackground else Color.White.copy(alpha = 0.74f),
            unfocusedContainerColor = if (colors.isDark) fieldBackground else Color.White.copy(alpha = 0.48f),
            errorContainerColor = if (colors.isDark) fieldBackground else Color.White.copy(alpha = 0.58f),
            cursorColor = Accent,
            focusedBorderColor = Accent,
            unfocusedBorderColor = if (colors.isDark) Color.White.copy(alpha = 0.14f) else FieldBorder,
            focusedPlaceholderColor = colors.secondaryText,
            unfocusedPlaceholderColor = colors.secondaryText,
            errorPlaceholderColor = colors.secondaryText,
            focusedLabelColor = Accent,
            unfocusedLabelColor = Muted,
            errorBorderColor = FieldError,
            errorCursorColor = FieldError,
            errorLabelColor = FieldError,
            errorSupportingTextColor = FieldError
        )
    )
}

@Composable
internal fun AuthGlassPanel(
    backLabel: String,
    onBack: (() -> Unit)?,
    maxWidth: androidx.compose.ui.unit.Dp = 420.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scrollState = rememberScrollState()
        FixedBackButtonLayout(
            label = backLabel,
            onBack = onBack,
            scrollState = scrollState,
            modifier = Modifier.fillMaxSize(),
            bordered = true
        ) { backButtonAnchor ->
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .verticalScroll(scrollState).heightIn(min = maxHeight)
                    .padding(horizontal = 18.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.widthIn(max = maxWidth).fillMaxWidth().glassCard(30.dp, opacity = 0.65f)) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        content = content
                    )
                    if (onBack != null) {
                        Spacer(Modifier.align(Alignment.TopStart).padding(12.dp).then(backButtonAnchor).size(48.dp))
                    }
                }
            }
        }
    }
}
