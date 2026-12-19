package com.example.cdgroup.ui.haptics

import androidx.compose.runtime.*

internal enum class HapticCue { Selection, Success, Reward, Warning, LongPress, Important }
internal interface HapticDriver {
    val supportsVibration: Boolean
    fun readEnabled(): Boolean
    fun writeEnabled(enabled: Boolean)
    fun play(cue: HapticCue)
}
@Composable internal expect fun rememberHapticDriver(): HapticDriver

@Stable
internal class AppHaptics(private val driver: HapticDriver) {
    val supportsVibration: Boolean get() = driver.supportsVibration
    var enabled by mutableStateOf(driver.readEnabled())
        private set
    fun selectEnabled(value: Boolean) {
        enabled = value
        driver.writeEnabled(value)
        if (value) play(HapticCue.Selection)
    }
    fun play(cue: HapticCue) { if (enabled) driver.play(cue) }
}
internal val LocalAppHaptics = staticCompositionLocalOf<AppHaptics> { error("AppHaptics missing") }
