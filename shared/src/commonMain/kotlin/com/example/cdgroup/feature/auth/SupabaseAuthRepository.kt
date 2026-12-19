package com.example.cdgroup.feature.auth

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseAuthRepository(
    private val client: SupabaseClient,
    private val redirectUrl: String
) : AuthRepository {
    override suspend fun register(email: String, password: String, role: UserRole, consentVersion: String, termsVersion: String): RegistrationResult {
        client.auth.signUpWith(Email, redirectUrl = redirectUrl) {
            this.email = email
            this.password = password
            data = buildJsonObject {
                put("role", role.databaseValue)
                put("cdgroup_terms", buildJsonObject { put("version", termsVersion); put("accepted", true) })
                put("cdgroup_consent", buildJsonObject {
                    put("version", consentVersion); put("accepted", true); put("age_14", true)
                })
            }
        }
        val account = currentAccount()
        return if (account == null) RegistrationResult.ConfirmationRequired
        else RegistrationResult.SignedIn(account)
    }

    override suspend fun signIn(email: String, password: String): AuthAccount {
        client.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
        return currentAccount() ?: throw AuthUserMessageException("Не удалось загрузить профиль")
    }

    override suspend fun currentAccount(): AuthAccount? {
        when (client.auth.sessionStatus.first { it !is SessionStatus.Initializing }) {
            is SessionStatus.Authenticated -> Unit
            is SessionStatus.NotAuthenticated -> return null
            else -> throw AuthUserMessageException("Не удалось восстановить сеанс")
        }
        val user = client.auth.currentUserOrNull() ?: return null
        val accepted = client.postgrest.rpc("my_consent_status").decodeAs<Boolean>()
        if (!accepted) return AuthAccount(user.email ?: "", UserRole.STUDENT, consentRequired = true)
        val profile = client.from("profiles").select {
            filter { eq("id", user.id) }
        }.decodeSingle<ProfileRow>()
        val role = UserRole.fromDatabase(profile.role)
        return AuthAccount(user.email ?: "", role, consentRequired = !accepted)
    }

    override suspend fun legalRelease(): LegalRelease? =
        client.postgrest.rpc("current_legal_documents").decodeList<LegalRelease>().firstOrNull()

    override suspend fun acceptConsent(version: String, age14: Boolean, termsVersion: String) {
        client.postgrest.rpc("accept_legal_documents", buildJsonObject {
            put("p_version", version); put("p_age_14", age14)
            put("p_terms_version", termsVersion); put("p_terms_accepted", true)
        })
    }

    override suspend fun deleteAccount(password: String) {
        val user = client.auth.currentUserOrNull() ?: throw AuthUserMessageException("Войдите снова")
        val email = user.email ?: throw AuthUserMessageException("Нужна подтвержденная почта")
        // Creates a new password-authenticated session. A token refresh cannot pass
        // the server's fresh-session requirement.
        client.auth.signInWith(Email) { this.email = email; this.password = password }
        if (client.auth.currentUserOrNull()?.id != user.id) throw AuthUserMessageException("Войдите снова")
        client.postgrest.rpc("request_account_erasure", buildJsonObject { put("p_confirmation", "DELETE") })
        client.auth.clearSession()
    }

    override suspend fun signOut() = client.auth.signOut()
}

@Serializable
private data class ProfileRow(val role: String)
