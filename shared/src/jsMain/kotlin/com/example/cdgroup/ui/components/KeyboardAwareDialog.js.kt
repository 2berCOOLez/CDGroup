package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import kotlinx.browser.window
import org.w3c.dom.events.Event

@Composable
internal actual fun KeyboardAwareDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    Popup(
        alignment = Alignment.Center,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
        content = content
    )
}

private val LocalHomeworkOverlays = staticCompositionLocalOf<MutableList<@Composable () -> Unit>?> { null }

@Composable
internal fun WebHomeworkDialogHost(content: @Composable () -> Unit) {
    val overlays = remember { mutableStateListOf<@Composable () -> Unit>() }
    val viewportPadding = keyboardViewportPadding(overlays.isNotEmpty())
    CompositionLocalProvider(LocalHomeworkOverlays provides overlays) {
        Box(Modifier.fillMaxSize()) {
            Box(
                if (overlays.isEmpty()) Modifier.fillMaxSize() else Modifier.fillMaxSize().clearAndSetSemantics { },
                contentAlignment = Alignment.Center
            ) {
                content()
            }
            for (overlay in overlays) key(overlay) {
                Box(
                    Modifier.fillMaxSize().then(viewportPadding).then(
                        if (overlay === overlays.last()) Modifier else Modifier.clearAndSetSemantics { }
                    )
                ) {
                    overlay()
                }
            }
        }
    }
}

@Composable
internal actual fun keyboardViewportPadding(active: Boolean): Modifier {
    if (!active) return Modifier
    val viewport = window.asDynamic().visualViewport ?: return Modifier
    var padding by remember { mutableStateOf<Modifier>(Modifier) }
    DisposableEffect(viewport) {
        // Mobile browsers can shrink or pan the visual viewport without resizing the canvas.
        fun updatePadding() {
            val scale = viewport.scale as Double
            val top = viewport.offsetTop as Double
            val bottom = window.innerHeight - top - (viewport.height as Double)
            padding = if (scale == 1.0) {
                Modifier.padding(top = top.coerceAtLeast(0.0).dp, bottom = bottom.coerceAtLeast(0.0).dp)
            } else Modifier
        }
        val listener: (Event) -> Unit = { updatePadding() }
        updatePadding()
        viewport.addEventListener("resize", listener)
        viewport.addEventListener("scroll", listener)
        onDispose {
            viewport.removeEventListener("resize", listener)
            viewport.removeEventListener("scroll", listener)
        }
    }
    return padding
}

@Composable
internal actual fun HomeworkDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    val overlays = LocalHomeworkOverlays.current
    if (overlays == null) {
        KeyboardAwareDialog(onDismissRequest, content)
        return
    }
    // A Popup has its own semantics owner. Keeping this overlay in the root scene
    // lets the browser recover the underlying screen's accessibility tree on dismissal.
    val locals = rememberUpdatedState(currentCompositionLocalContext)
    val current = rememberUpdatedState(content)
    val overlay = remember {
        @Composable { CompositionLocalProvider(locals.value) { current.value() } }
    }
    DisposableEffect(overlays, overlay) {
        overlays.add(overlay)
        onDispose { overlays.remove(overlay) }
    }
}
