package com.example.pikiew.v2.ui.account

import com.example.pikiew.v2.domain.AccountException
import com.example.pikiew.v2.domain.AccountFailure
import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.AccountInput
import com.example.pikiew.v2.domain.AccountInputError
import com.example.pikiew.v2.domain.AccountProfile
import com.example.pikiew.v2.domain.AccountRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

enum class ProfileStatus { NONE, LOADING, READY, MISSING, FAILED }

enum class AccountMessage(val isError: Boolean = true) {
    INVALID_NAME, INVALID_EMAIL, PASSWORD_REQUIRED, PASSWORD_TOO_SHORT, PASSWORD_MISMATCH,
    LOGIN_FAILED, REGISTER_FAILED, RESET_FAILED, VERIFICATION_FAILED, PROFILE_FAILED,
    NETWORK, RATE_LIMITED, SESSION_EXPIRED,
    RESET_SENT(false), VERIFICATION_SENT(false), SIGNED_OUT(false)
}

data class AccountState(
    val initialized: Boolean = false,
    val identity: AccountIdentity? = null,
    val profile: AccountProfile? = null,
    val profileStatus: ProfileStatus = ProfileStatus.NONE,
    val busy: Boolean = false,
    val message: AccountMessage? = null
)

// All calls and state transitions run on the supplied scope (Main in production).
// No credentials are stored in the state; Firebase owns the persisted session.
class AccountController(
    private val repository: AccountRepository,
    private val scope: CoroutineScope
) {
    private val mutableState = MutableStateFlow(AccountState())
    val state: StateFlow<AccountState> = mutableState.asStateFlow()

    init {
        scope.launch {
            repository.identityChanges().collect {
                val current = repository.currentIdentity()
                if (!mutableState.value.initialized || current?.uid != mutableState.value.identity?.uid) {
                    if (mutableState.value.busy) adopt(current)
                    else refresh()
                }
            }
        }
    }

    private fun adopt(identity: AccountIdentity?) {
        mutableState.value = mutableState.value.copy(
            initialized = true,
            identity = identity,
            profile = null,
            profileStatus = if (identity == null) ProfileStatus.NONE else ProfileStatus.LOADING
        )
    }

    private fun current(uid: String) =
        repository.currentIdentity()?.uid == uid && mutableState.value.identity?.uid == uid

    private fun profile(uid: String, value: AccountProfile?) {
        if (current(uid)) mutableState.value = mutableState.value.copy(
            profile = value,
            profileStatus = if (value == null) ProfileStatus.MISSING else ProfileStatus.READY
        )
    }

    private fun failure(error: Exception, fallback: AccountMessage) = when ((error as? AccountException)?.failure) {
        AccountFailure.NETWORK -> AccountMessage.NETWORK
        AccountFailure.RATE_LIMITED -> AccountMessage.RATE_LIMITED
        AccountFailure.WEAK_PASSWORD -> AccountMessage.PASSWORD_TOO_SHORT
        AccountFailure.SESSION_EXPIRED -> AccountMessage.SESSION_EXPIRED
        else -> fallback
    }

    private fun message(value: AccountMessage?) {
        mutableState.value = mutableState.value.copy(message = value)
    }

    fun clearMessage() {
        if (!mutableState.value.busy) message(null)
    }

    private fun start(fallback: AccountMessage, block: suspend () -> Unit): Boolean {
        if (mutableState.value.busy) return false
        mutableState.value = mutableState.value.copy(busy = true, message = null)
        scope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // In particular a failed server read must not display an old private profile.
                if (mutableState.value.profileStatus == ProfileStatus.LOADING) {
                    mutableState.value = mutableState.value.copy(profile = null, profileStatus = ProfileStatus.FAILED)
                }
                message(failure(error, fallback))
            } finally {
                val identity = repository.currentIdentity()
                if (identity?.uid != mutableState.value.identity?.uid) adopt(identity)
                mutableState.value = mutableState.value.copy(initialized = true, busy = false)
                // A session change during a request discards the old result and loads the new owner.
                if (identity != null && mutableState.value.profileStatus == ProfileStatus.LOADING) refresh()
            }
        }
        return true
    }

    private fun reject(error: AccountInputError?): Boolean {
        if (error == null) return false
        message(when (error) {
            AccountInputError.NAME -> AccountMessage.INVALID_NAME
            AccountInputError.EMAIL -> AccountMessage.INVALID_EMAIL
            AccountInputError.PASSWORD_REQUIRED -> AccountMessage.PASSWORD_REQUIRED
            AccountInputError.PASSWORD_TOO_SHORT -> AccountMessage.PASSWORD_TOO_SHORT
            AccountInputError.PASSWORD_MISMATCH -> AccountMessage.PASSWORD_MISMATCH
        })
        return true
    }

    fun refresh() {
        start(AccountMessage.PROFILE_FAILED) {
            val identity = repository.currentIdentity()
            adopt(identity)
            if (identity != null) {
                val refreshed = repository.refreshIdentity(identity.uid)
                if (repository.currentIdentity()?.uid == refreshed.uid) {
                    adopt(refreshed)
                    profile(refreshed.uid, repository.readProfile(refreshed.uid))
                }
            }
        }
    }

    fun signIn(email: String, password: String): Boolean {
        if (mutableState.value.busy || repository.currentIdentity() != null) return false
        if (reject(AccountInput.login(email, password))) return false
        return start(AccountMessage.LOGIN_FAILED) {
            val identity = repository.signIn(email.trim(), password)
            if (repository.currentIdentity()?.uid == identity.uid) {
                adopt(identity)
                try {
                    profile(identity.uid, repository.readProfile(identity.uid))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (current(identity.uid)) {
                        mutableState.value = mutableState.value.copy(profile = null, profileStatus = ProfileStatus.FAILED)
                        message(failure(error, AccountMessage.PROFILE_FAILED))
                    }
                }
            }
        }
    }

    fun register(name: String, email: String, password: String, confirmation: String, townId: String): Boolean {
        if (mutableState.value.busy || repository.currentIdentity() != null) return false
        if (reject(AccountInput.registration(name, email, password, confirmation))) return false
        return start(AccountMessage.REGISTER_FAILED) {
            val identity = repository.register(email.trim(), password)
            if (repository.currentIdentity()?.uid != identity.uid) return@start
            adopt(identity)
            // Auth creation and Firestore creation are separate operations. Never delete
            // the account on a transient profile error; a subsequent sign-in can repair it.
            var mail = AccountMessage.VERIFICATION_SENT
            try {
                repository.sendVerification(identity.uid)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                mail = failure(error, AccountMessage.VERIFICATION_FAILED)
            }
            if (!current(identity.uid)) return@start
            try {
                profile(identity.uid, repository.ensureProfile(identity.uid, name.trim(), townId))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (current(identity.uid)) {
                    mutableState.value = mutableState.value.copy(profile = null, profileStatus = ProfileStatus.FAILED)
                }
            }
            if (current(identity.uid)) message(mail)
        }
    }

    fun completeProfile(name: String, townId: String): Boolean {
        val identity = mutableState.value.identity ?: return false
        if (mutableState.value.busy || mutableState.value.profileStatus != ProfileStatus.MISSING) return false
        if (reject(if (AccountInput.validName(name)) null else AccountInputError.NAME)) return false
        return start(AccountMessage.PROFILE_FAILED) {
            if (!current(identity.uid)) return@start
            mutableState.value = mutableState.value.copy(profileStatus = ProfileStatus.LOADING)
            profile(identity.uid, repository.ensureProfile(identity.uid, name.trim(), townId))
        }
    }

    fun resetPassword(email: String): Boolean {
        if (mutableState.value.busy || repository.currentIdentity() != null) return false
        if (reject(if (AccountInput.validEmail(email)) null else AccountInputError.EMAIL)) return false
        return start(AccountMessage.RESET_FAILED) {
            repository.resetPassword(email.trim())
            message(AccountMessage.RESET_SENT)
        }
    }

    fun resendVerification() {
        val identity = mutableState.value.identity ?: return
        if (identity.emailVerified) return
        start(AccountMessage.VERIFICATION_FAILED) {
            if (current(identity.uid)) {
                repository.sendVerification(identity.uid)
                if (current(identity.uid)) message(AccountMessage.VERIFICATION_SENT)
            }
        }
    }

    fun signOut() {
        if (mutableState.value.busy) return
        start(AccountMessage.PROFILE_FAILED) {
            repository.signOut()
            adopt(null)
            message(AccountMessage.SIGNED_OUT)
        }
    }
}
