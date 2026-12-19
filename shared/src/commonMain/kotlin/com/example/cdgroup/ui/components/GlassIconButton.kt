package com.example.cdgroup.ui.components

import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.cdgroup.resources.Res
import com.example.cdgroup.resources.ic_arrow_back
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun GlassBackButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    bordered: Boolean = false,
    enabled: Boolean = true
) {
    if (bordered) {
        IconButton(
            onClick = onClick,
            modifier = modifier.size(48.dp).border(GlassBorder, CircleShape),
            enabled = enabled,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = LocalAppColors.current.cardSurface.copy(alpha = 0.64f), contentColor = GlassInk
            )
        ) {
            Icon(painterResource(Res.drawable.ic_arrow_back), label, Modifier.size(19.dp))
        }
    } else {
        GlassIconButton(Res.drawable.ic_arrow_back, label, onClick, modifier, iconSize, enabled)
    }
}

@Composable
internal fun GlassIconButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    enabled: Boolean = true
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.size(48.dp).glassCard(24.dp, opacity = 0.75f),
        enabled = enabled
    ) {
        Icon(painterResource(icon), label, Modifier.size(iconSize), tint = GlassInk)
    }
}
