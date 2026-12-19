package com.example.cdgroup.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.RippleDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoundedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val ripple = LocalRippleConfiguration.current
    val alpha = ripple?.rippleAlpha ?: RippleDefaults.RippleAlpha
    val hoverColor = ripple?.color?.takeIf { it != Color.Unspecified } ?: colors.contentColor
    val buttonColors = if (enabled && hovered && ripple != null) {
        colors.copy(containerColor = hoverColor.copy(alpha = alpha.hoveredAlpha).compositeOver(colors.containerColor))
    } else {
        colors
    }

    // Draw hover as part of the container fill so it covers the whole rounded surface on Web.
    val rippleWithoutHover = remember(ripple, alpha) {
        ripple?.let {
            RippleConfiguration(
                color = it.color,
                rippleAlpha = RippleAlpha(
                    draggedAlpha = alpha.draggedAlpha,
                    focusedAlpha = alpha.focusedAlpha,
                    pressedAlpha = alpha.pressedAlpha,
                    hoveredAlpha = 0f
                )
            )
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides rippleWithoutHover) {
        Button(
            onClick = onClick,
            modifier = modifier.clip(shape),
            enabled = enabled,
            shape = shape,
            colors = buttonColors,
            elevation = null,
            border = border,
            contentPadding = contentPadding,
            interactionSource = interactions,
            content = content
        )
    }
}
