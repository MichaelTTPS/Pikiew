package com.example.pikiew.v2.ui.favorites

import com.example.pikiew.v2.domain.FavoriteKey
import com.example.pikiew.v2.domain.FavoritesRepository
import com.example.pikiew.v2.domain.SavedFavorite
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FavoritesState(
    val uid: String? = null,
    val records: Map<FavoriteKey, SavedFavorite> = emptyMap(),
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val failed: Boolean = false,
    val pending: Map<FavoriteKey, Boolean> = emptyMap()
) {
    fun isSaved(key: FavoriteKey): Boolean = pending[key] ?: records.containsKey(key)
    fun canChange(key: FavoriteKey): Boolean = uid != null && loaded && !loading && key !in pending
}

enum class FavoriteNotice { SAVED, REMOVED, CHANGE_FAILED, LOAD_FAILED, CONCURRENT_CHANGE }

class FavoritesController(
    private val repository: FavoritesRepository,
    private val scope: CoroutineScope
) {
    private val mutableState = MutableStateFlow(FavoritesState())
    val state = mutableState.asStateFlow()
    private val mutableNotices = MutableSharedFlow<FavoriteNotice>(extraBufferCapacity = 8)
    val notices = mutableNotices.asSharedFlow()

    // All state transitions on Main (or an injected scope in tests).
    private var generation = 0L
    private var loadJob: Job? = null
    private val writes = mutableMapOf<FavoriteKey, Job>()
    private var refreshAfterWrites = false

    fun bind(uid: String?) {
        if (mutableState.value.uid == uid) return
        generation++
        loadJob?.cancel()
        writes.values.forEach { it.cancel() }
        writes.clear()
        refreshAfterWrites = false
        mutableState.value = FavoritesState(uid = uid)
        if (uid != null) refresh()
    }

    private fun sameSession(uid: String, version: Long) =
        generation == version && mutableState.value.uid == uid

    fun refresh() {
        val current = mutableState.value
        val uid = current.uid ?: return
        if (current.loading) return
        if (current.pending.isNotEmpty()) {
            refreshAfterWrites = true
            return
        }
        val version = generation
        mutableState.value = current.copy(loading = true, failed = false)
        loadJob = scope.launch {
            try {
                val records = repository.load(uid).associateBy { it.key }
                if (sameSession(uid, version)) mutableState.value = mutableState.value.copy(
                    records = records, loading = false, loaded = true, failed = false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // No stale private data when a server read fails or credentials are revoked.
                if (sameSession(uid, version)) {
                    mutableState.value = FavoritesState(uid = uid, failed = true)
                    mutableNotices.tryEmit(FavoriteNotice.LOAD_FAILED)
                }
            }
        }
    }

    fun toggle(uid: String, key: FavoriteKey) = set(uid, key, !mutableState.value.isSaved(key))

    fun set(uid: String, key: FavoriteKey, desired: Boolean): Boolean {
        val current = mutableState.value
        if (current.uid != uid || !current.canChange(key) || current.isSaved(key) == desired) return false
        val version = generation
        mutableState.value = current.copy(pending = current.pending + (key to desired))
        // Lazy start registers the job before execution even on Main.immediate.
        val job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            try {
                val result = repository.setSaved(uid, key, desired)
                if (sameSession(uid, version)) {
                    check(result == null || result.key == key)
                    val records = mutableState.value.records
                    mutableState.value = mutableState.value.copy(
                        records = if (result == null) records - key else records + (key to result)
                    )
                    mutableNotices.tryEmit(when {
                        (result != null) != desired -> FavoriteNotice.CONCURRENT_CHANGE
                        desired -> FavoriteNotice.SAVED
                        else -> FavoriteNotice.REMOVED
                    })
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (sameSession(uid, version)) {
                    // Roll back the optimistic heart and reconcile if a write
                    // committed but its response was lost.
                    refreshAfterWrites = true
                    mutableNotices.tryEmit(FavoriteNotice.CHANGE_FAILED)
                }
            } finally {
                if (sameSession(uid, version)) {
                    writes.remove(key)
                    mutableState.value = mutableState.value.copy(pending = mutableState.value.pending - key)
                    if (mutableState.value.pending.isEmpty() && refreshAfterWrites) {
                        refreshAfterWrites = false
                        refresh()
                    }
                }
            }
        }
        writes[key] = job
        job.start()
        return true
    }
}
