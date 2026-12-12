package com.example.cdgroup.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import kotlinx.browser.document
import kotlinx.browser.window
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.events.EventListener
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private const val MaxBufferWidth = 960
private const val MaxBufferHeight = 540
private const val CycleMillis = 18_000.0

@Composable
internal actual fun AnimatedMeshBackground(modifier: Modifier) {
    DisposableEffect(Unit) {
        val canvas = document.getElementById("mesh-background") as? HTMLCanvasElement
        val context = canvas?.getContext("2d", js("({ alpha: false })")) as? CanvasRenderingContext2D
        if (canvas == null || context == null) return@DisposableEffect onDispose {}

        val background = MeshCanvas(canvas, context)
        val resize = EventListener { background.resize() }
        window.addEventListener("resize", resize)
        background.resize()
        background.start()

        onDispose {
            background.stop()
            window.removeEventListener("resize", resize)
        }
    }
}

private class MeshCanvas(
    private val canvas: HTMLCanvasElement,
    private val context: CanvasRenderingContext2D
) {
    private var radius = 0.0
    private var blue: HTMLCanvasElement? = null
    private var mint: HTMLCanvasElement? = null
    private var frameRequest = 0
    private val renderFrame: (Double) -> Unit = { time ->
        draw(time)
        start()
    }

    fun start() {
        frameRequest = window.requestAnimationFrame(renderFrame)
    }

    fun stop() {
        window.cancelAnimationFrame(frameRequest)
    }

    fun resize() {
        val width = canvas.clientWidth.coerceAtLeast(1)
        val height = canvas.clientHeight.coerceAtLeast(1)
        val scale = minOf(1.0, MaxBufferWidth.toDouble() / width, MaxBufferHeight.toDouble() / height)
        val bufferWidth = (width * scale).roundToInt().coerceAtLeast(1)
        val bufferHeight = (height * scale).roundToInt().coerceAtLeast(1)
        val spotRadius = (minOf(minOf(width, height) * 0.44, 480.0) * scale).coerceAtLeast(0.5)

        if (blue != null && canvas.width == bufferWidth && canvas.height == bufferHeight && radius == spotRadius) return

        canvas.width = bufferWidth
        canvas.height = bufferHeight
        radius = spotRadius
        context.fillStyle = "#f6f8fc"
        blue = lightSpot(radius, "rgba(186, 230, 253, 0.36)", "rgba(186, 230, 253, 0)")
        mint = lightSpot(radius, "rgba(209, 250, 229, 0.32)", "rgba(209, 250, 229, 0)")
        draw(window.performance.now())
    }

    private fun draw(time: Double) {
        val angle = time % CycleMillis / CycleMillis * (2 * PI)
        val dx = radius * 0.18 * cos(angle)
        val dy = radius * 0.13 * sin(angle)
        val width = canvas.width.toDouble()
        val height = canvas.height.toDouble()

        context.fillRect(0.0, 0.0, width, height)
        blue?.let { context.drawImage(it, width * 0.28 + dx - it.width / 2.0, height * 0.28 + dy - it.height / 2.0) }
        mint?.let { context.drawImage(it, width * 0.74 - dx - it.width / 2.0, height * 0.74 - dy - it.height / 2.0) }
    }
}

private fun lightSpot(radius: Double, center: String, edge: String): HTMLCanvasElement? {
    val diameter = ceil(radius * 2).toInt()
    val image = document.createElement("canvas") as HTMLCanvasElement
    image.width = diameter
    image.height = diameter
    val context = image.getContext("2d") as? CanvasRenderingContext2D ?: return null
    val midpoint = diameter / 2.0
    val gradient = context.createRadialGradient(midpoint, midpoint, 0.0, midpoint, midpoint, radius)
    gradient.addColorStop(0.0, center)
    gradient.addColorStop(1.0, edge)
    context.fillStyle = gradient
    context.fillRect(0.0, 0.0, diameter.toDouble(), diameter.toDouble())
    return image
}
