package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_keyboard_arrow_right
import org.jetbrains.compose.resources.painterResource

@Composable
internal actual fun GroupCardActions(groupName: String, onClick: () -> Unit, enabled: Boolean) {
    Icon(
        painterResource(Res.drawable.ic_keyboard_arrow_right), contentDescription = null,
        modifier = Modifier.size(24.dp), tint = GlassAccent
    )
}
