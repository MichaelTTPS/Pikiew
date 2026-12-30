package com.example.pikiew.v2.data

import com.example.pikiew.v2.domain.AccountException
import com.example.pikiew.v2.domain.AccountFailure
import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.AccountInput
import com.example.pikiew.v2.domain.AccountProfile
import com.example.pikiew.v2.domain.AccountRepository
import com.example.pikiew.v2.domain.decodeAccountProfile
import com.example.pikiew.v2.domain.safeCatalogId
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class FirebaseAccountRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AccountRepository {
    private fun FirebaseUser.identity() = AccountIdentity(uid, email.orEmpty(), isEmailVerified)

    override fun currentIdentity(): AccountIdentity? = auth.currentUser?.identity()

    override fun identityChanges(): Flow<AccountIdentity?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.identity()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private fun user(uid: String): FirebaseUser =
        auth.currentUser?.takeIf { it.uid == uid } ?: throw AccountException(AccountFailure.SESSION_EXPIRED)

    private suspend fun <T> mapped(block: suspend () -> T): T = try {
        block()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (known: AccountException) {
        throw known
    } catch (_: FirebaseNetworkException) {
        throw AccountException(AccountFailure.NETWORK)
    } catch (_: FirebaseTooManyRequestsException) {
        throw AccountException(AccountFailure.RATE_LIMITED)
    } catch (_: FirebaseAuthWeakPasswordException) {
        throw AccountException(AccountFailure.WEAK_PASSWORD)
    } catch (error: FirebaseFirestoreException) {
        throw AccountException(
            if (error.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
                error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) AccountFailure.NETWORK
            else AccountFailure.OTHER
        )
    } catch (_: Exception) {
        // Never expose raw Firebase messages (they can contain personal information)
        // or distinguish non-existent accounts from bad credentials.
        throw AccountException(AccountFailure.OTHER)
    }

    override suspend fun refreshIdentity(uid: String): AccountIdentity = mapped {
        try {
            user(uid).reload().await()
            // Refresh the ID token as well as the user metadata after verification.
            user(uid).getIdToken(true).await()
            user(uid).identity()
        } catch (_: FirebaseAuthInvalidUserException) {
            if (auth.currentUser?.uid == uid) auth.signOut()
            throw AccountException(AccountFailure.SESSION_EXPIRED)
        }
    }

    override suspend fun register(email: String, password: String): AccountIdentity = mapped {
        require(auth.currentUser == null)
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: throw AccountException(AccountFailure.OTHER)
        user(uid).identity()
    }

    override suspend fun signIn(email: String, password: String): AccountIdentity = mapped {
        require(auth.currentUser == null)
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: throw AccountException(AccountFailure.OTHER)
        user(uid).identity()
    }

    override suspend fun resetPassword(email: String) = mapped {
        auth.useAppLanguage()
        try {
            auth.sendPasswordResetEmail(email.trim()).await()
        } catch (error: FirebaseAuthInvalidUserException) {
            // Same confirmation for an unknown account, also with legacy
            // projects where email enumeration protection is not yet enabled.
            if (error.errorCode != "ERROR_USER_NOT_FOUND" && error.errorCode != "ERROR_USER_DISABLED") throw error
        }
        Unit
    }

    override suspend fun sendVerification(uid: String) = mapped {
        auth.useAppLanguage()
        val current = user(uid)
        if (!current.isEmailVerified) current.sendEmailVerification().await()
        user(uid)
        Unit
    }

    override suspend fun readProfile(uid: String): AccountProfile? = mapped {
        user(uid)
        val snapshot = firestore.collection("usuarios").document(uid).get(Source.SERVER).await()
        user(uid)
        if (!snapshot.exists()) null
        else decodeAccountProfile(snapshot.data.orEmpty()) ?: throw AccountException(AccountFailure.OTHER)
    }

    override suspend fun ensureProfile(uid: String, name: String, preferredMunicipalityId: String): AccountProfile = mapped {
        require(AccountInput.validName(name) && safeCatalogId(preferredMunicipalityId))
        user(uid)
        val ref = firestore.collection("usuarios").document(uid)
        val result = firestore.runTransaction { transaction ->
            user(uid)
            val snapshot = transaction.get(ref)
            if (snapshot.exists()) {
                // A retry or a second device must never overwrite an already-created profile.
                decodeAccountProfile(snapshot.data.orEmpty()) ?: throw AccountException(AccountFailure.OTHER)
            } else {
                val profile = AccountProfile(name.trim(), preferredMunicipalityId)
                transaction.set(ref, mapOf(
                    "nombre" to profile.name,
                    "municipioPreferido" to preferredMunicipalityId,
                    "creadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ))
                profile
            }
        }.await()
        user(uid)
        result
    }

    override fun signOut() = auth.signOut()
}
