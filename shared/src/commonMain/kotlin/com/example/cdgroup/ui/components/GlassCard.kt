package com.example.cdgroup.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.composed
import com.example.cdgroup.ui.theme.LocalAppColors
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val GlassInk: Color @Composable get() = LocalAppColors.current.primaryText
internal val GlassMuted: Color @Composable get() = LocalAppColors.current.secondaryText
internal val GlassAccent: Color @Composable get() = LocalAppColors.current.accentBlue
internal val GlassBorder: BorderStroke @Composable get() = BorderStroke(1.dp, LocalAppColors.current.cardBorder)

internal fun Modifier.glassCard(
    cornerRadius: Dp,
    opacity: Float,
    borderColor: Color? = null,
    surfaceColor: Color? = null
): Modifier = composed {
    val colors = LocalAppColors.current
    val shape = RoundedCornerShape(cornerRadius)
    clip(shape)
        .background((surfaceColor ?: colors.cardSurface).copy(alpha = opacity))
        .border(1.dp, borderColor ?: colors.cardBorder, shape)
}

internal fun Modifier.glassCardBehind(
    cornerRadius: Dp,
    opacity: Float,
    bounds: DrawScope.() -> Rect?
): Modifier = composed {
    val colors = LocalAppColors.current
    drawWithCache {
        val corner = CornerRadius(cornerRadius.toPx())
        val borderWidth = 1.dp.toPx()
        val inset = borderWidth / 2
        val borderOffset = Offset(inset, inset)
        val borderCorner = CornerRadius((corner.x - inset).coerceAtLeast(0f))
        val stroke = Stroke(borderWidth)
        val fill = colors.cardSurface.copy(alpha = opacity)
        onDrawBehind {
            val card = bounds()?.takeUnless { it.isEmpty } ?: return@onDrawBehind
            clipRect {
                drawRoundRect(fill, card.topLeft, card.size, corner)
                if (card.width > borderWidth && card.height > borderWidth) {
                    drawRoundRect(
                        colors.cardBorder,
                        card.topLeft + borderOffset,
                        Size(card.width - borderWidth, card.height - borderWidth),
                        borderCorner,
                        style = stroke
                    )
                }
            }
        }
    }
}
