package com.example.cdgroup

import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.core.content.edit
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.WindowInsetsControllerCompat
import com.example.cdgroup.feature.auth.PendingRegistration
import com.example.cdgroup.feature.group.BunOperationStore
import com.example.cdgroup.feature.common.LocalAppUpdateSettings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MainActivity : ComponentActivity() {
    private val updates = AndroidAppUpdates(this)
    private var appliedSplashTheme: Int? = null
    private val confirmation = EmailConfirmation(
        BuildConfig.EMAIL_CONFIRMATION_HOST.takeIf { it.isNotEmpty() }
            ?.let { "https://$it/email-confirmed" }
            ?: "com.example.cdgroup://auth/email-confirmed"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialDarkTheme = when (getSharedPreferences("appearance", MODE_PRIVATE).getString("theme_mode", null)) {
            "Dark" -> true
            "Light" -> false
            else -> resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        }
        updateSystemBars(initialDarkTheme)
        val registration = AndroidPendingRegistration(getSharedPreferences("pending_registration", MODE_PRIVATE))
        if (savedInstanceState == null) handleEmailConfirmation(intent)
        val bunOperations = AndroidBunOperationStore(getSharedPreferences("bun_operations", MODE_PRIVATE))
        updates.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalAppUpdateSettings provides updates.settings) {
                CDGroupApp(
                    registration, confirmation, bunOperations,
                    onThemeChanged = ::updateSystemBars,
                    overlay = { updates.Dialog() }
                )
            }
        }
    }

    private fun updateSystemBars(isDarkTheme: Boolean) {
        window.setBackgroundDrawable((if (isDarkTheme) Color.rgb(11, 15, 25) else Color.rgb(250, 251, 253)).toDrawable())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val mode = getSharedPreferences("appearance", MODE_PRIVATE).getString("theme_mode", null)
            val splashTheme = when {
                mode != "Light" && mode != "Dark" -> R.style.Theme_CDGroup
                isDarkTheme -> R.style.Theme_CDGroup_StartupDark
                else -> R.style.Theme_CDGroup_StartupLight
            }
            if (appliedSplashTheme != splashTheme) {
                splashScreen.setSplashScreenTheme(splashTheme)
                appliedSplashTheme = splashTheme
            }
        }
        val style = if (isDarkTheme) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        window.isNavigationBarContrastEnforced = false
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isDarkTheme
            isAppearanceLightNavigationBars = !isDarkTheme
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        updates.saveState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleEmailConfirmation(intent)
    }

    private fun handleEmailConfirmation(intent: Intent) {
        if (intent.action == Intent.ACTION_VIEW) intent.dataString?.let(confirmation::open)
    }
}

private class AndroidPendingRegistration(private val preferences: SharedPreferences) : PendingRegistration {
    override val email get() = preferences.getString("email", null)

    override fun save(email: String) {
        preferences.edit { putString("email", email) }
    }

    override fun clear() {
        preferences.edit { clear() }
    }
}

private class AndroidBunOperationStore(private val preferences: SharedPreferences) : BunOperationStore {
    companion object { private val lock = Mutex() }

    override suspend fun <T> locked(key: String, action: suspend () -> T): T = lock.withLock { action() }

    override fun read(key: String): String? = preferences.getString(key, null)

    override fun write(key: String, value: String?) {
        check(preferences.edit().putString(key, value).commit()) {
            "Не удалось сохранить изменение на устройстве"
        }
    }
}
