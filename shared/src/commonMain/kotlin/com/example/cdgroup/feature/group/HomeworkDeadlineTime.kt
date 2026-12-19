package com.example.cdgroup.feature.group

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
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
import com.example.cdgroup.ui.components.NativeFieldAppearance
import com.example.cdgroup.ui.components.PlatformTextField
import com.example.cdgroup.ui.components.PlatformTextFieldFocusRequester
import com.example.cdgroup.ui.theme.LocalAppColors

private val TimeFieldShape = RoundedCornerShape(16.dp)
private val TabularTimeStyle = TextStyle(fontFeatureSettings = "tnum")

internal fun Int.clockDigits(): String = toString().padStart(2, '0')

@Composable
internal fun HomeworkDeadlineTimeInput(
    hour: String,
    minute: String,
    onHourChange: (String) -> Unit,
    onMinuteChange: (String) -> Unit,
    onHourBlur: () -> Unit,
    onMinuteBlur: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val minuteFocus = remember { PlatformTextFieldFocusRequester() }
    val focusManager = LocalFocusManager.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DeadlineTimeField(
            value = hour, label = "Часы", imeAction = ImeAction.Next,
            onBlur = onHourBlur,
            onKeyboardAction = minuteFocus::requestFocus,
            onChange = { digits ->
                onHourChange(digits)
                if (digits.length == 2 && digits.toInt() <= 23) minuteFocus.requestFocus()
            }
        )
        Text(":", color = colors.primaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        DeadlineTimeField(
            value = minute, label = "Минуты", imeAction = ImeAction.Done, requester = minuteFocus,
            onBlur = onMinuteBlur, onKeyboardAction = { focusManager.clearFocus() }, onChange = onMinuteChange
        )
    }
}

@Composable
private fun DeadlineTimeField(
    value: String,
    label: String,
    imeAction: ImeAction,
    onBlur: () -> Unit,
    onKeyboardAction: () -> Unit,
    onChange: (String) -> Unit,
    requester: PlatformTextFieldFocusRequester? = null
) {
    val colors = LocalAppColors.current
    val options = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = imeAction, autoCorrectEnabled = false)
    PlatformTextField(
        value = value,
        onValueChange = { onChange(it.filter { digit -> digit in '0'..'9' }.take(2)) },
        label = label,
        modifier = Modifier.size(76.dp, 58.dp).clip(TimeFieldShape)
            .background(colors.subtleFill).border(1.dp, colors.cardBorder, TimeFieldShape),
        maxLength = 2, keyboardOptions = options, showLabel = false, selectAllOnFocus = true,
        appearance = NativeFieldAppearance.Time, focusRequester = requester,
        onSubmit = if (imeAction == ImeAction.Next) onKeyboardAction else null,
        onFocusChanged = { if (!it) onBlur() }
    ) {
        var edit by remember { mutableStateOf(TextFieldValue(value)) }
        var focused by remember { mutableStateOf(false) }
        val displayed = if (edit.text == value) edit else edit.copy(text = value)
        SideEffect { edit = displayed }
        LaunchedEffect(focused) {
            if (focused) {
                // Let a tap place its cursor before selecting the full time value.
                withFrameNanos { }
                edit = edit.copy(selection = TextRange(0, edit.text.length))
            }
        }
        BasicTextField(
            value = displayed,
            onValueChange = {
                if (it.text.length <= 2 && it.text.all { digit -> digit in '0'..'9' }) {
                    val textChanged = it.text != displayed.text
                    edit = it
                    if (textChanged) onChange(it.text)
                }
            },
            modifier = Modifier.fillMaxSize().semantics(mergeDescendants = true) { contentDescription = label }
                .onFocusChanged { focused = it.isFocused },
            textStyle = TabularTimeStyle.copy(
                color = colors.primaryText, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center
            ),
            cursorBrush = SolidColor(colors.accentBlue),
            keyboardOptions = options,
            keyboardActions = KeyboardActions(onNext = { onKeyboardAction() }, onDone = { onKeyboardAction() }),
            singleLine = true,
            decorationBox = { input -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { input() } }
        )
    }
}
