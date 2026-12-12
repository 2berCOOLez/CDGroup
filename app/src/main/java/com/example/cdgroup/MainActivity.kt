package com.example.cdgroup

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.cdgroup.feature.auth.PendingRegistration
import com.example.cdgroup.feature.group.BunOperationStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MainActivity : ComponentActivity() {
    private val confirmation = EmailConfirmation(
        BuildConfig.EMAIL_CONFIRMATION_HOST.takeIf { it.isNotEmpty() }
            ?.let { "https://$it/email-confirmed" }
            ?: "com.example.cdgroup://auth/email-confirmed"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val registration = AndroidPendingRegistration(getSharedPreferences("pending_registration", MODE_PRIVATE))
        if (savedInstanceState == null) handleEmailConfirmation(intent)
        val bunOperations = AndroidBunOperationStore(getSharedPreferences("bun_operations", MODE_PRIVATE))
        setContent { CDGroupApp(registration, confirmation, bunOperations) }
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
        preferences.edit().putString("email", email).apply()
    }

    override fun clear() {
        preferences.edit().clear().apply()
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
