package com.example.cdgroup.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.window.DialogProperties

@Composable
internal expect fun BackHandler(enabled: Boolean = true, onBack: () -> Unit)

@Composable
internal expect fun dynamicColorScheme(darkTheme: Boolean): ColorScheme?

@Composable
internal expect fun rememberPhotoPicker(
    maxSize: Int,
    onProcessing: (Boolean) -> Unit = {},
    onResult: (ByteArray?) -> Unit
): () -> Unit

internal expect fun decodePhoto(bytes: ByteArray, maxSide: Int? = null): ImageBitmap?

private val emailPattern = Regex("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+")

internal fun isValidEmail(email: String): Boolean = emailPattern.matches(email)

internal expect fun connectionError(causes: List<Throwable>): String?

internal expect fun keyboardDialogProperties(): DialogProperties

@Composable
internal expect fun rememberOpenMailApp(): () -> Boolean

@Composable
internal expect fun WebSubmitOnEnter(enabled: Boolean, onSubmit: () -> Unit)
