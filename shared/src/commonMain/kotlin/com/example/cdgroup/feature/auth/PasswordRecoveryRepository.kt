package com.example.cdgroup.feature.auth

import com.example.cdgroup.config.SupabaseConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.AuthConfig
import io.github.jan.supabase.auth.MemoryCodeVerifierCache
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.OtpVerifyResult
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.ktor.client.engine.HttpClientEngine
import kotlinx.coroutines.CancellationException

interface PasswordRecoveryRepository {
    suspend fun requestCode(email: String)
    suspend fun verifyCode(email: String, code: String)
    suspend fun updatePassword(password: String)
    suspend fun close()
}

internal expect fun AuthConfig.configureRecoveryPlatform()

/** Recovery tokens never enter the application's normal, persisted auth session. */
class SupabasePasswordRecoveryRepository(engine: HttpClientEngine? = null) : PasswordRecoveryRepository {
    private val client: SupabaseClient = createSupabaseClient(SupabaseConfig.url, SupabaseConfig.key) {
        if (engine != null) httpEngine = engine
        install(Auth) {
            autoLoadFromStorage = false
            autoSaveToStorage = false
            alwaysAutoRefresh = false
            enableLifecycleCallbacks = false
            sessionManager = MemorySessionManager()
            codeVerifierCache = MemoryCodeVerifierCache()
            configureRecoveryPlatform()
        }
    }
    private var verifiedEmail: String? = null

    override suspend fun requestCode(email: String) {
        client.auth.awaitInitialization()
        verifiedEmail = null
        client.auth.clearSession()
        client.auth.resetPasswordForEmail(email)
    }

    override suspend fun verifyCode(email: String, code: String) {
        val result = client.auth.verifyEmailOtp(OtpType.Email.RECOVERY, email, code)
        if (result !is OtpVerifyResult.Authenticated ||
            !result.session.user?.email.equals(email, ignoreCase = true)) {
            client.auth.clearSession()
            throw AuthUserMessageException("Не удалось подтвердить код. Запросите новый")
        }
        verifiedEmail = email
    }

    override suspend fun updatePassword(password: String) {
        if (verifiedEmail == null || client.auth.currentSessionOrNull() == null) {
            throw AuthUserMessageException("Сначала подтвердите код из письма")
        }
        client.auth.updateUser { this.password = password }
        // A logout failure must not turn a successful password update into a reported failure.
        try { client.auth.signOut() }
        catch (cause: Exception) { if (cause is CancellationException) throw cause }
        verifiedEmail = null
        client.auth.clearSession()
    }

    override suspend fun close() {
        verifiedEmail = null
        client.auth.clearSession()
        client.close()
    }
}
