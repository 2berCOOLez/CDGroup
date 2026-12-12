package com.example.cdgroup.feature.auth

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import com.example.cdgroup.ui.components.PlatformTextField

@Composable
internal actual fun PlatformCredentialsField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    keyboardType: KeyboardType,
    onSubmit: () -> Unit,
    autocomplete: String,
    isError: Boolean,
    fallback: @Composable () -> Unit
) {
    PlatformTextField(
        value = value, onValueChange = onValueChange, label = label,
        modifier = Modifier.fillMaxWidth(), placeholder = label,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Go,
            autoCorrectEnabled = false),
        autocomplete = autocomplete, isError = isError, showLabel = false,
        supportingText = if (isError) "Пароли не совпадают" else null,
        onSubmit = onSubmit, fallback = fallback
    )
}
