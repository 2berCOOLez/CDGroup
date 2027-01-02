package com.example.cdgroup.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.window.DialogProperties
import com.example.cdgroup.ui.navigation.LocalScreenActive
import com.example.cdgroup.ui.navigation.BrowserBackNavigation
import kotlin.math.roundToInt
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.get
import org.w3c.dom.CanvasRenderingContext2D
import org.w3c.dom.HTMLCanvasElement
import org.w3c.dom.HTMLImageElement
import org.w3c.dom.HTMLInputElement
import org.w3c.dom.events.EventListener
import org.w3c.dom.events.KeyboardEvent
import org.w3c.dom.url.URL
import org.w3c.files.Blob
import org.w3c.files.FileReader

@Composable
internal actual fun BackHandler(enabled: Boolean, onBack: () -> Unit) {
    val active = enabled && LocalScreenActive.current
    val callback = rememberUpdatedState(onBack)
    val id = remember { WebBackNavigation.controller.register() }
    SideEffect { WebBackNavigation.controller.update(id, active) { callback.value() } }
    DisposableEffect(id) {
        onDispose { WebBackNavigation.controller.unregister(id) }
    }
}

private object WebBackNavigation {
    private val previous = window.history.state?.asDynamic()?.cdgroupBack
    private val scope: String = previous?.scope as? String
        ?: "${kotlin.js.Date.now()}-${kotlin.random.Random.nextInt()}"
    private val initialDepth: Int = (previous?.depth as? Int)?.coerceAtLeast(0) ?: 0

    val controller = BrowserBackNavigation(
        initialDepth = initialDepth,
        push = { depth -> window.history.pushState(historyState(depth), "", window.location.href) },
        goBack = { steps -> window.history.go(-steps) },
        schedule = { action -> window.setTimeout(action, 0) }
    )

    init {
        window.history.replaceState(historyState(initialDepth), "", window.location.href)
        window.addEventListener("popstate", EventListener {
            val marker = window.history.state?.asDynamic()?.cdgroupBack
            if (marker?.scope == scope) controller.onHistoryChanged((marker.depth as? Int) ?: 0)
        })
    }

    private fun historyState(depth: Int): dynamic {
        val state = js("Object.assign({}, window.history.state)")
        val marker = js("({})")
        marker.scope = scope
        marker.depth = depth
        state.cdgroupBack = marker
        return state
    }
}

@Composable
internal actual fun dynamicColorScheme(darkTheme: Boolean): ColorScheme? = null

@Composable
internal actual fun rememberPhotoPicker(
    maxSize: Int, onProcessing: (Boolean) -> Unit, onResult: (ByteArray?) -> Unit
): () -> Unit {
    val scope = rememberCoroutineScope()
    val callback = rememberUpdatedState(onResult)
    val processing = rememberUpdatedState(onProcessing)
    return {
        val picker = document.createElement("input") as HTMLInputElement
        picker.type = "file"
        picker.accept = "image/*"
        picker.onchange = {
            picker.files?.item(0)?.let { file ->
                processing.value(true)
                preparePhoto(file, maxSize) { bytes ->
                    scope.launch {
                        try {
                            callback.value(bytes)
                        } finally {
                            processing.value(false)
                        }
                    }
                }
            }
        }
        picker.click()
    }
}

private fun preparePhoto(file: Blob, maxSize: Int, onResult: (ByteArray?) -> Unit) {
    val image = document.createElement("img") as HTMLImageElement
    val url = URL.createObjectURL(file)
    image.onerror = { _, _, _, _, _ ->
        URL.revokeObjectURL(url)
        onResult(null)
        null
    }
    image.onload = {
        URL.revokeObjectURL(url)
        val canvas = document.createElement("canvas") as HTMLCanvasElement
        val scale = minOf(1.0, maxSize.toDouble() / maxOf(image.naturalWidth, image.naturalHeight))
        canvas.width = (image.naturalWidth * scale).roundToInt().coerceAtLeast(1)
        canvas.height = (image.naturalHeight * scale).roundToInt().coerceAtLeast(1)

        val context = canvas.getContext("2d") as? CanvasRenderingContext2D
        if (context == null) {
            onResult(null)
        } else {
            context.drawImage(image, 0.0, 0.0, canvas.width.toDouble(), canvas.height.toDouble())
            canvas.toBlob({ blob ->
                if (blob == null) onResult(null) else readBytes(blob, onResult)
            }, "image/jpeg", 0.82)
        }
    }
    image.src = url
}

private fun readBytes(blob: Blob, onResult: (ByteArray?) -> Unit) {
    val reader = FileReader()
    reader.onerror = { onResult(null) }
    reader.onload = {
        val bytes = Int8Array(reader.result as ArrayBuffer)
        onResult(ByteArray(bytes.length) { index -> bytes[index] })
    }
    reader.readAsArrayBuffer(blob)
}

internal actual fun decodePhoto(bytes: ByteArray, maxSide: Int?): ImageBitmap? = runCatching {
    val image = Image.makeFromEncoded(bytes)
    if (maxSide != null && (image.width !in 1..maxSide || image.height !in 1..maxSide)) {
        image.close()
        null
    } else image.toComposeImageBitmap()
}.getOrNull()

internal actual fun connectionError(causes: List<Throwable>): String? = null

internal actual fun keyboardDialogProperties() = DialogProperties()

@Composable
internal actual fun rememberOpenMailApp(): () -> Boolean = { false }

@Composable
internal actual fun WebSubmitOnEnter(enabled: Boolean, onSubmit: () -> Unit) {
    val submit = rememberUpdatedState(onSubmit)
    if (enabled && LocalScreenActive.current) {
        DisposableEffect(Unit) {
            val listener = EventListener { event ->
                val key = event as? KeyboardEvent
                if (key?.key == "Enter" && key.asDynamic().isComposing != true) {
                    key.preventDefault()
                    key.stopPropagation()
                    if (!key.repeat) submit.value()
                }
            }
            // The web text input receives native DOM events before Compose key modifiers.
            window.addEventListener("keydown", listener, true)
            onDispose { window.removeEventListener("keydown", listener, true) }
        }
    }
}
