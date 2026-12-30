package com.example.pikiew.v2.domain

import kotlinx.coroutines.flow.Flow

data class AccountIdentity(val uid: String, val email: String, val emailVerified: Boolean)

data class AccountProfile(val name: String, val preferredMunicipalityId: String?)

enum class AccountInputError { NAME, EMAIL, PASSWORD_REQUIRED, PASSWORD_TOO_SHORT, PASSWORD_MISMATCH }

object AccountInput {
    const val MIN_NEW_PASSWORD_LENGTH = 8

    fun validName(name: String): Boolean = name.trim().length in 1..80

    fun validEmail(email: String): Boolean {
        val value = email.trim()
        return value.length <= 254 && value.matches(Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
    }

    fun login(email: String, password: String): AccountInputError? = when {
        !validEmail(email) -> AccountInputError.EMAIL
        password.isEmpty() -> AccountInputError.PASSWORD_REQUIRED
        else -> null
    }

    fun registration(name: String, email: String, password: String, confirmation: String): AccountInputError? = when {
        !validName(name) -> AccountInputError.NAME
        !validEmail(email) -> AccountInputError.EMAIL
        password.length < MIN_NEW_PASSWORD_LENGTH -> AccountInputError.PASSWORD_TOO_SHORT
        password != confirmation -> AccountInputError.PASSWORD_MISMATCH
        else -> null
    }
}

internal fun decodeAccountProfile(fields: Map<String, Any?>): AccountProfile? {
    val name = fields["nombre"] as? String ?: return null
    if (!AccountInput.validName(name) || !fields.containsKey("municipioPreferido")) return null
    val preferred = fields["municipioPreferido"]
    if (preferred != null && (preferred !is String || !safeCatalogId(preferred))) return null
    return AccountProfile(name.trim(), preferred as? String)
}

enum class AccountFailure { NETWORK, RATE_LIMITED, WEAK_PASSWORD, SESSION_EXPIRED, OTHER }

class AccountException(val failure: AccountFailure) : Exception()

interface AccountRepository {
    fun currentIdentity(): AccountIdentity?
    fun identityChanges(): Flow<AccountIdentity?>
    suspend fun refreshIdentity(uid: String): AccountIdentity
    suspend fun register(email: String, password: String): AccountIdentity
    suspend fun signIn(email: String, password: String): AccountIdentity
    suspend fun resetPassword(email: String)
    suspend fun sendVerification(uid: String)
    suspend fun readProfile(uid: String): AccountProfile?
    suspend fun ensureProfile(uid: String, name: String, preferredMunicipalityId: String): AccountProfile
    fun signOut()
}
