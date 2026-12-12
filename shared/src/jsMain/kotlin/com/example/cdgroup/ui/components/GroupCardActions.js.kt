package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_keyboard_arrow_right
import com.example.cdgroup.resources.ic_more_vert
import org.jetbrains.compose.resources.painterResource

@Composable
internal actual fun GroupCardActions(groupName: String, onClick: () -> Unit, enabled: Boolean) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = Res.drawable.ic_more_vert,
            label = "Действия с группой «$groupName»",
            onClick = onClick,
            enabled = enabled
        )
        Icon(
            painterResource(Res.drawable.ic_keyboard_arrow_right), contentDescription = null,
            modifier = Modifier.size(24.dp), tint = GlassAccent
        )
    }
}
