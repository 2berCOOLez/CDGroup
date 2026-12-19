package com.example.cdgroup.ui.theme

import androidx.compose.runtime.*

enum class ThemeMode(val label: String) {
    Light("Светлая"), Dark("Тёмная"), System("Системная")
}

internal interface ThemePreferenceStore {
    fun read(): String?
    fun write(value: String)
}

@Composable
internal expect fun rememberThemePreferenceStore(): ThemePreferenceStore

@Stable
internal class ThemePreference(private val store: ThemePreferenceStore) {
    var mode by mutableStateOf(ThemeMode.entries.firstOrNull { it.name == store.read() } ?: ThemeMode.System)
        private set

    fun select(mode: ThemeMode) {
        this.mode = mode
        store.write(mode.name)
    }
}

internal val LocalThemePreference = staticCompositionLocalOf<ThemePreference> {
    error("ThemePreference must be provided at the app root")
}
