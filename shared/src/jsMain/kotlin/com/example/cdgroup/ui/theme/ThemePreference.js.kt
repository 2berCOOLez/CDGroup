package com.example.cdgroup.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.browser.window

@Composable
internal actual fun rememberThemePreferenceStore(): ThemePreferenceStore {
    return remember {
        object : ThemePreferenceStore {
            override fun read(): String? = runCatching { window.localStorage.getItem("cdgroup.theme_mode") }.getOrNull()
            override fun write(value: String) { runCatching { window.localStorage.setItem("cdgroup.theme_mode", value) } }
        }
    }
}
