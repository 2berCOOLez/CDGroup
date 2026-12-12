package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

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
    isError: Boolean,
    supportingText: String?,
    onSubmit: (() -> Unit)?,
    selectAllOnFocus: Boolean,
    appearance: NativeFieldAppearance,
    fallback: @Composable () -> Unit
) {
    Box(modifier) { fallback() }
}
