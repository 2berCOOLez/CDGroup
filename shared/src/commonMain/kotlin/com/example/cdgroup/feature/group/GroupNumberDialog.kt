package com.example.cdgroup.feature.group

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cdgroup.ui.theme.LocalAppColors
import com.example.cdgroup.ui.components.GlassAccent
import com.example.cdgroup.ui.components.GlassDialog
import com.example.cdgroup.ui.components.NativeFieldAppearance
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.RoundedButton

private val Ink: Color @Composable get() = LocalAppColors.current.primaryText
private val Muted: Color @Composable get() = if (LocalAppColors.current.isDark) LocalAppColors.current.secondaryText else Color(0xFF64748B)
private val NumberBackground: Color @Composable get() = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.07f) else Color(0xFFF1F5F9)
private val NumberBorder: Color @Composable get() = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)
private val SavedInk: Color @Composable get() = if (LocalAppColors.current.isDark) LocalAppColors.current.successText else Color(0xFF23765B)
private val NumberActionShape = RoundedCornerShape(16.dp)
private val NumberSelectionColors: TextSelectionColors @Composable get() = TextSelectionColors(GlassAccent, GlassAccent.copy(alpha = 0.20f))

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
    savedValueRevision: Int? = null,
    extraContent: @Composable () -> Unit = {}
) {
    val colors = LocalAppColors.current
    val closeBackground = if (colors.isDark) Color.White.copy(alpha = 0.08f) else NumberBackground
    val closeInk = if (colors.isDark) Color(0xFFE2E8F0) else Muted
    var input by rememberSaveable(
        student.userId,
        savedValueRevision,
        currentValue.takeIf { savedValueRevision != null },
        stateSaver = TextFieldValue.Saver
    ) {
        mutableStateOf(TextFieldValue(currentValue?.toString().orEmpty()))
    }
    val value = input.text.toIntOrNull()
    val hasChanges = value != currentValue
    val canSave = !saving && value != null && currentValue != null && (hasChanges || retryOnly)
    val focusManager = LocalFocusManager.current
    var numberFocused by remember(student.userId) { mutableStateOf(false) }
    LaunchedEffect(numberFocused) {
        if (numberFocused) input = input.copy(selection = TextRange(0, input.text.length))
    }
    fun adjust(delta: Int) {
        val updated = value?.toLong()?.plus(delta) ?: return
        if (!saving && !retryOnly && updated in 0L..Int.MAX_VALUE.toLong()) {
            val text = updated.toString()
            input = TextFieldValue(text, selection = TextRange(text.length))
        }
    }
    Box(Modifier.fillMaxSize().imePadding()) {
        GlassDialog(
            onDismissRequest = onDismiss,
            dismissEnabled = !saving,
            maxWidth = 420.dp,
            backgroundOpacity = 0.96f,
            backgroundBaseColor = colors.backgroundBase
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(heading, color = GlassAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text(
                    student.fullName?.takeIf { it.isNotBlank() } ?: "Ученик",
                    color = Ink, fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold
                )
                Column(
                    Modifier.fillMaxWidth()
                        .background(NumberBackground, RoundedCornerShape(22.dp))
                        .border(1.dp, NumberBorder, RoundedCornerShape(22.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(symbol, fontSize = 24.sp)
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NumberStepButton(
                            "−", "Уменьшить на 1",
                            enabled = !saving && !retryOnly && value != null && value > 0,
                            onClick = { adjust(-1) }
                        )
                        PlatformTextField(
                            value = input.text,
                            onValueChange = { number ->
                                val valid = number.length <= 10 && number.all { it in '0'..'9' } && number.toIntOrNull() != null
                                if (number.isEmpty() || valid) input = TextFieldValue(number, selection = TextRange(number.length))
                            },
                            label = label, modifier = Modifier.weight(1f), enabled = !saving && !retryOnly,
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
                                    textStyle = TextStyle(
                                        color = Ink, fontSize = 36.sp, fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        textAlign = TextAlign.Center
                                    ),
                                    cursorBrush = SolidColor(GlassAccent),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() })
                                )
                            }
                        }
                        NumberStepButton(
                            "+", "Увеличить на 1",
                            enabled = !saving && !retryOnly && value != null && value < Int.MAX_VALUE,
                            onClick = { adjust(1) }
                        )
                    }
                }
                extraContent()
                when {
                    saving -> Text("Сохраняем…", color = Muted, fontSize = 12.sp)
                    error != null -> {
                        Text(error, color = if (colors.isDark) Color(0xFFF87171) else Color(0xFFB3261E))
                    }
                    value == null -> Text("Введите неотрицательное целое число", color = Muted, fontSize = 12.sp)
                    hasChanges -> Text("Есть несохранённые изменения", color = GlassAccent, fontSize = 12.sp)
                    else -> Text("Текущее значение сохранено", color = SavedInk, fontSize = 12.sp)
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    RoundedButton(
                        onClick = onDismiss,
                        enabled = !saving,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = NumberActionShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = closeBackground,
                            contentColor = closeInk,
                            disabledContainerColor = closeBackground,
                            disabledContentColor = closeInk.copy(alpha = 0.5f)
                        )
                    ) { Text("Закрыть") }
                    RoundedButton(
                        onClick = {
                            if (canSave) {
                                focusManager.clearFocus()
                                onSave(value)
                            }
                        },
                        enabled = canSave,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = NumberActionShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GlassAccent, contentColor = Color.White,
                            disabledContainerColor = GlassAccent.copy(alpha = 0.12f),
                            disabledContentColor = Muted
                        )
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

@Composable
private fun NumberStepButton(text: String, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = LocalAppColors.current
    val background = if (colors.isDark) Color(0xFF334155) else Color.White
    RoundedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(36.dp).semantics { contentDescription = description },
        shape = CircleShape,
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = background,
            contentColor = if (colors.isDark) colors.primaryText else GlassAccent,
            disabledContainerColor = background.copy(alpha = 0.6f),
            disabledContentColor = Muted.copy(alpha = 0.4f)
        ),
        border = BorderStroke(1.dp, NumberBorder)
    ) {
        Text(text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
    }
}
