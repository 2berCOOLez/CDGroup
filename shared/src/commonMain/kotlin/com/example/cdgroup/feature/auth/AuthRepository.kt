package com.example.cdgroup.feature.auth

interface AuthRepository {
    suspend fun register(email: String, password: String, role: UserRole, consentVersion: String, termsVersion: String): RegistrationResult
    suspend fun signIn(email: String, password: String): AuthAccount
    suspend fun currentAccount(): AuthAccount?
    suspend fun legalRelease(): LegalRelease?
    suspend fun acceptConsent(version: String, age14: Boolean, termsVersion: String)
    suspend fun deleteAccount(password: String)
    suspend fun signOut()
}

data class AuthAccount(val email: String, val role: UserRole, val consentRequired: Boolean = false)

@kotlinx.serialization.Serializable
data class LegalRelease(
    val version: String,
    @kotlinx.serialization.SerialName("policy_text") val policyText: String,
    @kotlinx.serialization.SerialName("consent_text") val consentText: String,
    @kotlinx.serialization.SerialName("terms_version") val termsVersion: String,
    @kotlinx.serialization.SerialName("terms_text") val termsText: String
)

class AuthUserMessageException(message: String) : RuntimeException(message)

sealed interface RegistrationResult {
    data class SignedIn(val account: AuthAccount) : RegistrationResult
    data object ConfirmationRequired : RegistrationResult
}
