package com.example.cdgroup.feature.teacher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.feature.common.UsernameRules
import com.example.cdgroup.feature.common.isValidUsername
import com.example.cdgroup.feature.common.normalizeUsername
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.RoundedButton
import com.example.cdgroup.ui.components.GlassInk
import com.example.cdgroup.ui.components.GlassMuted
import com.example.cdgroup.ui.components.KeyboardAwareDialog
import com.example.cdgroup.ui.components.PlatformTextField
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun InviteStudentDialog(
    onDismiss: () -> Unit,
    onInvite: suspend (String) -> String?
) {
    var input by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var sent by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val username = normalizeUsername(input)
    val canSend = isValidUsername(username) && !sending && !sent
    val submit: () -> Unit = {
        if (canSend) {
            sending = true
            error = null
            scope.launch {
                try {
                    error = onInvite(username)
                    sent = error == null
                } catch (cause: CancellationException) {
                    throw cause
                } catch (_: Exception) {
                    error = "Не удалось отправить приглашение. Попробуй ещё раз"
                } finally {
                    sending = false
                }
            }
        }
    }
    KeyboardAwareDialog(onDismissRequest = { if (!sending) onDismiss() }) {
        GlassDialog(
            onDismissRequest = onDismiss,
            dismissEnabled = !sending,
            maxWidth = 440.dp,
            panelModifier = Modifier.imePadding().statusBarsPadding().navigationBarsPadding()
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Пригласить ученика", color = GlassInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Введи точный юзернейм ученика. Он получит приглашение и сможет принять или отклонить его.", color = GlassMuted)
                PlatformTextField(
                    value = input,
                    onValueChange = { input = it; error = null },
                    label = "Юзернейм ученика",
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "@username",
                    enabled = !sending && !sent,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, autoCorrectEnabled = false),
                    onSubmit = submit
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it; error = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Юзернейм ученика") },
                        placeholder = { Text("@username") },
                        enabled = !sending && !sent,
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onSend = { submit() })
                    )
                }
                if (input.isNotBlank() && !isValidUsername(username)) {
                    Text(UsernameRules.validationMessage, color = GlassMuted, fontSize = 13.sp)
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (sent) Text("Приглашение для @$username отправлено", color = GlassAccent)
                Button(
                    onClick = if (sent) onDismiss else submit,
                    enabled = sent || canSend,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = GlassAccent)
                ) {
                    Text(if (sent) "Готово" else if (sending) "Отправляем…" else "Отправить приглашение")
                }
                if (!sent) {
                    RoundedButton(
                        onClick = onDismiss,
                        shape = ButtonDefaults.textShape,
                        colors = ButtonDefaults.textButtonColors(),
                        contentPadding = ButtonDefaults.TextButtonContentPadding,
                        enabled = !sending
                    ) { Text("Отмена") }
                }
            }
        }
    }
}
