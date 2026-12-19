package com.example.cdgroup.ui.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

@Composable
internal actual fun rememberHapticDriver(): HapticDriver = remember {
    object : HapticDriver {
        override val supportsVibration = false
        override fun readEnabled() = false
        override fun writeEnabled(enabled: Boolean) = Unit
        override fun play(cue: HapticCue) = Unit
    }
}
