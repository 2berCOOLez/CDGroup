package com.example.cdgroup.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

@Composable
internal actual fun KeyboardAwareDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val window = (LocalView.current.parent as DialogWindowProvider).window
        // GlassDialog draws its own full-screen scrim.
        SideEffect { window.setDimAmount(0f) }
        content()
    }
}

@Composable
internal actual fun HomeworkDialog(onDismissRequest: () -> Unit, content: @Composable () -> Unit) {
    KeyboardAwareDialog(onDismissRequest, content)
}

@Composable
internal actual fun keyboardViewportPadding(active: Boolean): Modifier = Modifier
