package com.example.cdgroup.feature.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.input.KeyboardType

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
) = fallback()
