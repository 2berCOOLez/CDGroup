package com.example.cdgroup.feature.profile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.example.cdgroup.feature.common.ProfileRules
import com.example.cdgroup.ui.components.PlatformTextField

@Composable
internal actual fun PlatformProfileField(
    kind: ProfileFieldKind,
    value: String,
    onValueChange: (String) -> Unit,
    visible: Boolean,
    fallback: @Composable () -> Unit
) {
    PlatformTextField(
        value = value, onValueChange = onValueChange, label = kind.label,
        modifier = Modifier.fillMaxWidth(), placeholder = kind.placeholder,
        visible = visible, singleLine = kind != ProfileFieldKind.Bio, minLines = 4,
        maxLength = if (kind == ProfileFieldKind.Bio) ProfileRules.bioMaxLength else null,
        autocomplete = when (kind) {
            ProfileFieldKind.FullName -> "name"
            ProfileFieldKind.Username -> "username"
            ProfileFieldKind.Bio -> "off"
        },
        keyboardOptions = KeyboardOptions(
            capitalization = when (kind) {
                ProfileFieldKind.FullName -> KeyboardCapitalization.Words
                ProfileFieldKind.Username -> KeyboardCapitalization.None
                ProfileFieldKind.Bio -> KeyboardCapitalization.Sentences
            },
            autoCorrectEnabled = kind != ProfileFieldKind.Username
        ),
        prefix = if (kind == ProfileFieldKind.Username) "@" else "",
        showLabel = false, fallback = fallback
    )
}
