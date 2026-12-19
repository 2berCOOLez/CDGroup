package com.example.cdgroup.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

@Composable
internal actual fun rememberThemePreferenceStore(): ThemePreferenceStore {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        val preferences = context.getSharedPreferences("appearance", android.content.Context.MODE_PRIVATE)
        object : ThemePreferenceStore {
            override fun read() = preferences.getString("theme_mode", null)
            override fun write(value: String) { preferences.edit().putString("theme_mode", value).apply() }
        }
    }
}
