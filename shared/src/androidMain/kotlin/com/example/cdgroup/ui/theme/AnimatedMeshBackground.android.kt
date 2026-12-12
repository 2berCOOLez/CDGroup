package com.example.cdgroup.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal actual fun AnimatedMeshBackground(modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "Пятна фона")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing)),
        label = "Цикл фона"
    )

    Box(
        modifier.graphicsLayer().drawWithCache {
            val radius = (size.minDimension * 0.44f).coerceIn(1f, 480.dp.toPx())
            val blue = lightSpot(Color(0xFFBAE6FD), 0.36f, radius)
            val mint = lightSpot(Color(0xFFD1FAE5), 0.32f, radius)
            val blueCenter = Offset(size.width * 0.28f, size.height * 0.28f)
            val mintCenter = Offset(size.width * 0.74f, size.height * 0.74f)
            val driftX = radius * 0.18f
            val driftY = radius * 0.13f

            onDrawBehind {
                val angle = phase.value
                val dx = driftX * cos(angle)
                val dy = driftY * sin(angle)
                drawRect(Color(0xFFF6F8FC))

                translate(blueCenter.x + dx, blueCenter.y + dy) {
                    drawCircle(blue, radius, center = Offset.Zero)
                }
                translate(mintCenter.x - dx, mintCenter.y - dy) {
                    drawCircle(mint, radius, center = Offset.Zero)
                }
            }
        }
    )
}

private fun lightSpot(color: Color, centerAlpha: Float, radius: Float) = Brush.radialGradient(
    colors = listOf(color.copy(alpha = centerAlpha), color.copy(alpha = 0f)),
    center = Offset.Zero,
    radius = radius
)
