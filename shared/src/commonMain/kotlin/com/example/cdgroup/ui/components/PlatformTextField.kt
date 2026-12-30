package com.example.cdgroup.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

internal enum class NativeFieldAppearance { Outlined, Plain, Number, Emoji, Time }

internal expect class PlatformTextFieldFocusRequester() {
    fun requestFocus()
}

/** Browser inputs own focus, selection and copy/paste; Android uses [fallback]. */
@Composable
internal expect fun PlatformTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    visible: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLength: Int? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    autocomplete: String = "off",
    prefix: String = "",
    showLabel: Boolean = true,
    placeholderColor: Color? = null,
    isError: Boolean = false,
    supportingText: String? = null,
    onSubmit: (() -> Unit)? = null,
    selectAllOnFocus: Boolean = false,
    appearance: NativeFieldAppearance = NativeFieldAppearance.Outlined,
    focusRequester: PlatformTextFieldFocusRequester? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    fallback: @Composable () -> Unit
)
