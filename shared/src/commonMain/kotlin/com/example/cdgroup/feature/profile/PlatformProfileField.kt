package com.example.cdgroup.feature.profile

import androidx.compose.runtime.Composable

internal enum class ProfileFieldKind(val label: String, val placeholder: String) {
    FullName("Имя и фамилия", "Алексей Смирнов"),
    Username("Юзернейм", "username"),
    Bio("О себе", "Расскажи немного о себе...")
}

@Composable
internal expect fun PlatformProfileField(
    kind: ProfileFieldKind,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean = true,
    fallback: @Composable () -> Unit
)
