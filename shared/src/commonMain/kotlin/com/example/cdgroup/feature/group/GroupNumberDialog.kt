package com.example.cdgroup.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.cdgroup.platform.keyboardDialogProperties
import com.example.cdgroup.platform.BackHandler
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_edit
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.NativeFieldAppearance
import org.jetbrains.compose.resources.painterResource

private val Background = Color(0xFFF7F6F0)
private val Ink = Color(0xFF181916)
private val Muted = Color(0xFF63665F)
private val Lime = Color(0xFFC4F038)
private val NumberSelectionColors = TextSelectionColors(Lime, Lime.copy(alpha = 0.32f))

@Composable
internal fun GroupNumberDialog(
    student: GroupMember,
    heading: String,
    label: String,
    symbol: String,
    currentValue: Int?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit,
    error: String? = null,
    retryOnly: Boolean = false,
    quickActions: @Composable (value: Int?, onChange: (Int) -> Unit) -> Unit = { _, _ -> }
) {
    val initialText = currentValue?.toString().orEmpty()
    var input by remember(student.userId) { mutableStateOf(TextFieldValue(initialText)) }
    val value = input.text.toIntOrNull()
    val hasChanges = value != currentValue
    val canSave = !saving && value != null && currentValue != null && (hasChanges || retryOnly)
    BackHandler { if (!saving) onDismiss() }
    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = keyboardDialogProperties()
    ) {
        val focusManager = LocalFocusManager.current
        var numberFocused by remember(student.userId) { mutableStateOf(false) }
        LaunchedEffect(numberFocused) {
            if (numberFocused) input = input.copy(selection = TextRange(0, input.text.length))
        }
        Surface(
            modifier = Modifier.safeDrawingPadding().imePadding(),
            shape = RoundedCornerShape(28.dp),
            color = Background,
            contentColor = Ink
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(heading, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(
                    student.fullName?.takeIf { it.isNotBlank() } ?: "Ученик",
                    fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold
                )
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ink).padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(label, color = Color.White, fontSize = 12.sp)
                            Icon(painterResource(Res.drawable.ic_edit), null, Modifier.size(14.dp), tint = Color.White)
                        }
                        PlatformTextField(
                            value = input.text,
                            onValueChange = { number ->
                                val valid = number.length <= 10 && number.all { it in '0'..'9' } && number.toIntOrNull() != null
                                if (number.isEmpty() || valid) input = TextFieldValue(number, selection = TextRange(number.length))
                            },
                            label = label, modifier = Modifier.fillMaxWidth(), enabled = !saving && !retryOnly,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            selectAllOnFocus = true, maxLength = 10,
                            showLabel = false, appearance = NativeFieldAppearance.Number
                        ) {
                            CompositionLocalProvider(LocalTextSelectionColors provides NumberSelectionColors) {
                                BasicTextField(
                                    value = input,
                                    enabled = !saving && !retryOnly,
                                    onValueChange = { updated ->
                                        val number = updated.text
                                        val valid = number.length <= 10 && number.all { it in '0'..'9' } && number.toIntOrNull() != null
                                        if (number.isEmpty() || valid) {
                                            input = updated
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                        .onFocusChanged { numberFocused = it.isFocused }
                                        .semantics { contentDescription = label },
                                    singleLine = true,
                                    textStyle = TextStyle(color = Lime, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold),
                                    cursorBrush = SolidColor(Lime),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                                )
                            }
                        }
                    }
                    Text(symbol, fontSize = 28.sp)
                }
                quickActions(value.takeUnless { saving || retryOnly }) { updated ->
                    if (!saving) {
                        val text = updated.toString()
                        input = TextFieldValue(text, selection = TextRange(text.length))
                    }
                }
                when {
                    saving -> Text("Сохраняем…", color = Muted, fontSize = 12.sp)
                    error != null -> {
                        Text(error, color = Color(0xFFB3261E))
                    }
                    value == null -> Text("Введите неотрицательное целое число", color = Muted, fontSize = 12.sp)
                    hasChanges -> Text("Изменения не сохранены", color = Muted, fontSize = 12.sp)
                    else -> Text("Текущее значение сохранено", color = Muted, fontSize = 12.sp)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !saving,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = Muted,
                            disabledContentColor = Muted.copy(alpha = 0.5f)
                        )
                    ) { Text(if (hasChanges) "Отмена" else "Закрыть") }
                    Button(
                        onClick = {
                            if (canSave) {
                                focusManager.clearFocus()
                                onSave(value)
                            }
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Lime)
                    ) {
                        Text(when {
                            saving -> "Сохраняем…"
                            error != null || retryOnly -> "Повторить"
                            else -> "Сохранить"
                        })
                    }
                }
            }
        }
    }
}
