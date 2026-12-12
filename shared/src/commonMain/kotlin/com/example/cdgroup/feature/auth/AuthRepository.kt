package com.example.cdgroup.feature.auth

interface AuthRepository {
    suspend fun register(email: String, password: String, role: UserRole): RegistrationResult
    suspend fun signIn(email: String, password: String): AuthAccount
    suspend fun currentAccount(): AuthAccount?
    suspend fun signOut()
}

data class AuthAccount(val email: String, val role: UserRole)

class AuthUserMessageException(message: String) : RuntimeException(message)

sealed interface RegistrationResult {
    data class SignedIn(val account: AuthAccount) : RegistrationResult
    data object ConfirmationRequired : RegistrationResult
}
