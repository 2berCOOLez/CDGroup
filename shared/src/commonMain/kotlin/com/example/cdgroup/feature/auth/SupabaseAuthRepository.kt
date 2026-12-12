package com.example.cdgroup.feature.auth

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.postgrest.from
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal class SupabaseAuthRepository(
    private val client: SupabaseClient,
    private val redirectUrl: String
) : AuthRepository {
    override suspend fun register(email: String, password: String, role: UserRole): RegistrationResult {
        client.auth.signUpWith(Email, redirectUrl = redirectUrl) {
            this.email = email
            this.password = password
            data = buildJsonObject { put("role", role.databaseValue) }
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
        val profile = client.from("profiles").select {
            filter { eq("id", user.id) }
        }.decodeSingle<ProfileRow>()
        val role = UserRole.fromDatabase(profile.role)
        return AuthAccount(user.email ?: "", role)
    }

    override suspend fun signOut() = client.auth.signOut()
}

@Serializable
private data class ProfileRow(val role: String)
