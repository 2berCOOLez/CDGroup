package com.example.cdgroup.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.cdgroup.ui.theme.LocalAppColors

/** Visual indicator; the containing row owns checkbox semantics and the touch target. */
@Composable
internal fun GlassCheckbox(checked: Boolean, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    val fill by animateColorAsState(
        if (checked) colors.accentBlue else if (colors.isDark) Color.White.copy(alpha = 0.06f) else Color(0xFFF1F5F9),
        animationSpec = tween(160), label = "Checkbox fill"
    )
    val border by animateColorAsState(
        if (checked) colors.accentBlue else if (colors.isDark) Color.White.copy(alpha = 0.25f) else Color(0xFFCBD5E1),
        animationSpec = tween(160), label = "Checkbox border"
    )
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier.padding(top = 1.dp).size(22.dp)
            .background(fill, shape).border(1.5.dp, border, shape),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = checked,
            enter = scaleIn(initialScale = 0.65f, animationSpec = tween(160)) + fadeIn(tween(160)),
            exit = scaleOut(targetScale = 0.65f, animationSpec = tween(160)) + fadeOut(tween(160))
        ) {
            Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = Color.White)
        }
    }
}
