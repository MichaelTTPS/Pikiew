package com.example.pikiew.v2.ui.favorites

import com.example.pikiew.v2.domain.AccountIdentity
import com.example.pikiew.v2.domain.AccountProfile
import com.example.pikiew.v2.domain.FavoriteKey
import com.example.pikiew.v2.domain.FavoriteKind
import com.example.pikiew.v2.domain.FavoritesRepository
import com.example.pikiew.v2.domain.SavedFavorite
import com.example.pikiew.v2.ui.account.AccountState
import com.example.pikiew.v2.ui.account.ProfileStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class FavoritesControllerTest {
    private val key = FavoriteKey(FavoriteKind.SHOP, "orduna", "demo-shop")
    private val second = FavoriteKey(FavoriteKind.OFFER, "orduna", "demo-offer")
    private val timestamp = Instant.parse("2026-12-30T12:00:00Z")

    private class FakeRepository : FavoritesRepository {
        val data = mutableMapOf<String, MutableMap<FavoriteKey, SavedFavorite>>()
        var writeGate: CompletableDeferred<Unit>? = null
        var failLoad = false
        var failWrite = false
        var writes = 0

        override suspend fun load(uid: String): List<SavedFavorite> {
            if (failLoad) error("network")
            return data[uid].orEmpty().values.toList()
        }

        override suspend fun setSaved(uid: String, key: FavoriteKey, saved: Boolean): SavedFavorite? {
            writes++
            writeGate?.await()
            if (failWrite) error("network")
            val items = data.getOrPut(uid) { mutableMapOf() }
            if (!saved) { items.remove(key); return null }
            return items.getOrPut(key) { SavedFavorite(key, Instant.parse("2026-12-30T12:00:00Z")) }
        }
    }

    private fun scenario(block: suspend (FavoritesController, FakeRepository) -> Unit) = runBlocking {
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        try {
            val repository = FakeRepository()
            val controller = FavoritesController(repository, scope)
            block(controller, repository)
        } finally { scope.cancel() }
    }

    private suspend fun FavoritesController.idle(): FavoritesState =
        withTimeout(5_000) { state.first { !it.loading && it.pending.isEmpty() && (it.loaded || it.failed || it.uid == null) } }

    @Test
    fun optimisticHeartAndDoubleTapProduceOnlyOneWrite() = scenario { controller, repository ->
        controller.bind("alice")
        controller.idle()
        val gate = CompletableDeferred<Unit>()
        repository.writeGate = gate
        assertTrue(controller.toggle("alice", key))
        assertTrue(controller.state.value.isSaved(key))
        assertFalse(controller.state.value.canChange(key))
        assertFalse(controller.toggle("alice", key))
        gate.complete(Unit)
        val saved = controller.idle()
        assertTrue(saved.records.containsKey(key))
        assertEquals(1, repository.writes)
        assertFalse(controller.set("alice", key, true))
        assertTrue(controller.set("alice", key, false))
        assertFalse(controller.state.value.isSaved(key))
        assertFalse(controller.idle().records.containsKey(key))
        assertEquals(2, repository.writes)
    }

    @Test
    fun failureRollsBackAndReconcilesFromServer() = scenario { controller, repository ->
        controller.bind("alice")
        controller.idle()
        repository.failWrite = true
        assertTrue(controller.toggle("alice", key))
        assertTrue(controller.state.value.isSaved(key))
        assertFalse(controller.idle().isSaved(key))
        repository.failWrite = false
        assertTrue(controller.toggle("alice", key))
        assertTrue(controller.idle().isSaved(key))
    }

    @Test
    fun sessionSwitchClearsPendingAndRejectsActionsFromPreviousAccount() = scenario { controller, repository ->
        repository.data["bob"] = mutableMapOf(second to SavedFavorite(second, timestamp))
        controller.bind("alice")
        controller.idle()
        val gate = CompletableDeferred<Unit>()
        repository.writeGate = gate
        assertTrue(controller.toggle("alice", key))
        controller.bind("bob")
        val bob = controller.idle()
        assertEquals("bob", bob.uid)
        assertEquals(setOf(second), bob.records.keys)
        assertTrue(bob.pending.isEmpty())
        assertFalse(controller.toggle("alice", key))
        gate.complete(Unit)
        assertFalse(controller.state.value.isSaved(key))
        controller.bind(null)
        assertTrue(controller.state.value.records.isEmpty())
        assertFalse(controller.toggle("bob", second))
    }

    @Test
    fun serverRefreshPicksUpOtherDeviceChangesAndFailureClearsPrivateState() = scenario { controller, repository ->
        controller.bind("alice")
        assertTrue(controller.idle().records.isEmpty())
        repository.data["alice"] = mutableMapOf(key to SavedFavorite(key, timestamp))
        controller.refresh()
        assertTrue(controller.idle().isSaved(key))
        repository.failLoad = true
        controller.refresh()
        val failed = controller.idle()
        assertTrue(failed.failed)
        assertTrue(failed.records.isEmpty())
        assertFalse(controller.toggle("alice", second))
        repository.failLoad = false
        controller.refresh()
        assertTrue(controller.idle().isSaved(key))
    }

    @Test
    fun accountsMustBeVerifiedWithReadyProfile() {
        val identity = AccountIdentity("alice", "user@example.com", false)
        val guest = AccountState(initialized = true)
        val pending = guest.copy(identity = identity, profileStatus = ProfileStatus.READY, profile = AccountProfile("User", "orduna"))
        assertEquals(FavoriteAccess.GUEST, guest.favoriteAccess())
        assertEquals(FavoriteAccess.VERIFY, pending.favoriteAccess())
        assertEquals(FavoriteAccess.READY, pending.copy(identity = identity.copy(emailVerified = true)).favoriteAccess())
        assertEquals(FavoriteAccess.PROFILE, pending.copy(identity = identity.copy(emailVerified = true), profileStatus = ProfileStatus.MISSING, profile = null).favoriteAccess())
    }
}
