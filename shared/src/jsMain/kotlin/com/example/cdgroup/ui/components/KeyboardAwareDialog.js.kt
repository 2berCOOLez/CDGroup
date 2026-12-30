package com.example.cdgroup.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.currentCompositionLocalContext
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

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
                    if (overlay === overlays.last()) Modifier.fillMaxSize()
                    else Modifier.fillMaxSize().clearAndSetSemantics { }
                ) {
                    overlay()
                }
            }
        }
    }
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
