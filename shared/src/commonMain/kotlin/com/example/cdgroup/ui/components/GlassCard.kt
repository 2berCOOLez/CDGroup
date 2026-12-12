package com.example.cdgroup.ui.components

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

internal val GlassInk = Color(0xFF172640)
internal val GlassMuted = Color(0xFF45546C)
internal val GlassAccent = Color(0xFF234BD9)
internal val GlassBorder = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f))
private val GlassCardBorderColor = Color.White.copy(alpha = 0.85f)

internal fun Modifier.glassCard(
    cornerRadius: Dp,
    opacity: Float,
    borderColor: Color = GlassCardBorderColor
): Modifier {
    val shape = RoundedCornerShape(cornerRadius)
    return clip(shape)
        .background(Color.White.copy(alpha = opacity))
        .border(1.dp, borderColor, shape)
}

internal fun Modifier.glassCardBehind(
    cornerRadius: Dp,
    opacity: Float,
    bounds: DrawScope.() -> Rect?
): Modifier = drawWithCache {
    val corner = CornerRadius(cornerRadius.toPx())
    val borderWidth = 1.dp.toPx()
    val inset = borderWidth / 2
    val borderOffset = Offset(inset, inset)
    val borderCorner = CornerRadius((corner.x - inset).coerceAtLeast(0f))
    val stroke = Stroke(borderWidth)
    val fill = Color.White.copy(alpha = opacity)
    onDrawBehind {
        val card = bounds()?.takeUnless { it.isEmpty } ?: return@onDrawBehind
        clipRect {
            drawRoundRect(fill, card.topLeft, card.size, corner)
            if (card.width > borderWidth && card.height > borderWidth) {
                drawRoundRect(
                    GlassCardBorderColor,
                    card.topLeft + borderOffset,
                    Size(card.width - borderWidth, card.height - borderWidth),
                    borderCorner,
                    style = stroke
                )
            }
        }
    }
}
