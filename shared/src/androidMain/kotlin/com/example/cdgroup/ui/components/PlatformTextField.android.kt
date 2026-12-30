package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged

internal actual class PlatformTextFieldFocusRequester actual constructor() {
    internal val composeRequester = FocusRequester()

    actual fun requestFocus() {
        composeRequester.requestFocus()
    }
}

@Composable
internal actual fun PlatformTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier,
    placeholder: String,
    enabled: Boolean,
    visible: Boolean,
    singleLine: Boolean,
    minLines: Int,
    maxLength: Int?,
    keyboardOptions: KeyboardOptions,
    autocomplete: String,
    prefix: String,
    showLabel: Boolean,
    placeholderColor: Color?,
    isError: Boolean,
    supportingText: String?,
    onSubmit: (() -> Unit)?,
    selectAllOnFocus: Boolean,
    appearance: NativeFieldAppearance,
    focusRequester: PlatformTextFieldFocusRequester?,
    onFocusChanged: ((Boolean) -> Unit)?,
    fallback: @Composable () -> Unit
) {
    val focusModifier = if (focusRequester != null) Modifier.focusRequester(focusRequester.composeRequester) else Modifier
    val observer = if (onFocusChanged != null) Modifier.onFocusChanged { onFocusChanged(it.isFocused) } else Modifier
    Box(modifier.then(focusModifier).then(observer)) { fallback() }
}
