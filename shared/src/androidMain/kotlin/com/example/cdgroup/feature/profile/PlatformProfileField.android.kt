package com.example.cdgroup.feature.profile

import androidx.compose.runtime.Composable

@Composable
internal actual fun PlatformProfileField(
    kind: ProfileFieldKind,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    fallback: @Composable () -> Unit
) = fallback()
