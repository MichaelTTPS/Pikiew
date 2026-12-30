package com.example.pikiew.v2.ui.account

import com.example.pikiew.v2.domain.AccountException
import com.example.pikiew.v2.domain.AccountFailure
import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.AccountProfile
import com.example.pikiew.v2.domain.AccountRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test

class AccountControllerTest {
    private class FakeRepository : AccountRepository {
        private val session = MutableStateFlow<AccountIdentity?>(null)
        val profiles = mutableMapOf<String, AccountProfile>()
        var failProfile = false
        var failVerification = false
        var verificationCalls = 0
        var registerCalls = 0
        var resetCalls = 0
        var expire = false
        private val account = AccountIdentity("uid-a", "user@example.com", false)
        override fun currentIdentity() = session.value
        override fun identityChanges() = session

        override suspend fun refreshIdentity(uid: String): AccountIdentity {
            if (expire) {
                signOut()
                throw AccountException(AccountFailure.SESSION_EXPIRED)
            }
            return requireNotNull(session.value).also { check(it.uid == uid) }
        }

        override suspend fun register(email: String, password: String): AccountIdentity {
            check(session.value == null)
            registerCalls++
            session.value = account
            return account
        }

        override suspend fun signIn(email: String, password: String): AccountIdentity {
            check(session.value == null)
            session.value = account
            return account
        }

        override suspend fun resetPassword(email: String) { resetCalls++ }

        override suspend fun sendVerification(uid: String) {
            check(uid == session.value?.uid)
            verificationCalls++
            if (failVerification) throw AccountException(AccountFailure.OTHER)
        }

        override suspend fun readProfile(uid: String): AccountProfile? {
            check(uid == session.value?.uid)
            return profiles[uid]
        }

        override suspend fun ensureProfile(uid: String, name: String, preferredMunicipalityId: String): AccountProfile {
            check(uid == session.value?.uid)
            if (failProfile) throw AccountException(AccountFailure.OTHER)
            return profiles.getOrPut(uid) { AccountProfile(name, preferredMunicipalityId) }
        }

        override fun signOut() { session.value = null }
        fun verify() { session.value = session.value?.copy(emailVerified = true) }
        fun switchTo(identity: AccountIdentity) { session.value = identity }
    }

    private fun scenario(block: suspend (AccountController, FakeRepository) -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val repository = FakeRepository()
            val controller = AccountController(repository, scope)
            controller.idle()
            block(controller, repository)
        } finally {
            scope.cancel()
        }
    }

    private suspend fun AccountController.idle(): AccountState =
        withTimeout(5_000) { state.first { it.initialized && !it.busy } }

    private fun AccountController.register() =
        register("  Demo  ", "user@example.com", "example-password", "example-password", "orduna")

    @Test
    fun registrationCreatesPrivateProfileAndSignInRestoresIt() = scenario { controller, repository ->
        assertNull(controller.state.value.identity)
        assertTrue(controller.register())
        assertFalse(controller.register())
        val registered = controller.idle()
        assertEquals(ProfileStatus.READY, registered.profileStatus)
        assertEquals(AccountProfile("Demo", "orduna"), registered.profile)
        assertFalse(registered.identity!!.emailVerified)
        assertEquals(AccountMessage.VERIFICATION_SENT, registered.message)
        assertEquals(1, repository.registerCalls)
        assertEquals(1, repository.verificationCalls)
        controller.signOut()
        assertNull(controller.idle().identity)
        assertNull(controller.state.value.profile)
        assertTrue(controller.signIn("user@example.com", "example-password"))
        assertEquals(registered.profile, controller.idle().profile)
    }

    @Test
    fun interruptedProfileCreationCanBeCompletedWithoutCreatingAnotherAccount() = scenario { controller, repository ->
        repository.failProfile = true
        assertTrue(controller.register())
        val incomplete = controller.idle()
        assertNotNull(incomplete.identity)
        assertEquals(ProfileStatus.FAILED, incomplete.profileStatus)
        assertTrue(repository.profiles.isEmpty())
        controller.signOut()
        controller.idle()
        repository.failProfile = false
        assertTrue(controller.signIn("user@example.com", "example-password"))
        assertEquals(ProfileStatus.MISSING, controller.idle().profileStatus)
        assertTrue(controller.completeProfile("Demo", "orduna"))
        assertEquals(ProfileStatus.READY, controller.idle().profileStatus)
        assertEquals(1, repository.registerCalls)
    }

    @Test
    fun verificationFailureDoesNotRollBackAccountAndCanBeRetried() = scenario { controller, repository ->
        repository.failVerification = true
        assertTrue(controller.register())
        val state = controller.idle()
        assertEquals(ProfileStatus.READY, state.profileStatus)
        assertEquals(AccountMessage.VERIFICATION_FAILED, state.message)
        repository.failVerification = false
        controller.resendVerification()
        assertEquals(AccountMessage.VERIFICATION_SENT, controller.idle().message)
        repository.verify()
        controller.refresh()
        assertTrue(controller.idle().identity!!.emailVerified)
        assertEquals(2, repository.verificationCalls)
    }

    @Test
    fun resetValidationAndGenericConfirmation() = scenario { controller, repository ->
        assertFalse(controller.resetPassword("invalid"))
        assertEquals(AccountMessage.INVALID_EMAIL, controller.state.value.message)
        assertEquals(0, repository.resetCalls)
        assertTrue(controller.resetPassword("user@example.com"))
        assertEquals(AccountMessage.RESET_SENT, controller.idle().message)
        assertNull(controller.state.value.identity)
        assertEquals(1, repository.resetCalls)
    }

    @Test
    fun changingSessionDoesNotReuseAnotherUsersProfile() = scenario { controller, repository ->
        assertTrue(controller.register())
        controller.idle()
        repository.profiles["uid-b"] = AccountProfile("Other", "orduna")
        repository.switchTo(AccountIdentity("uid-b", "other@example.com", true))
        val next = withTimeout(5_000) {
            controller.state.first { it.identity?.uid == "uid-b" && !it.busy }
        }
        assertEquals("Other", next.profile?.name)
        assertEquals(ProfileStatus.READY, next.profileStatus)
        repository.expire = true
        controller.refresh()
        val expired = controller.idle()
        assertNull(expired.identity)
        assertNull(expired.profile)
        assertEquals(AccountMessage.SESSION_EXPIRED, expired.message)
    }
}
