package com.example.pikiew.v2.ui.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.v2.domain.FavoritesRepository
import com.example.pikiew.v2.ui.account.AccountState
import com.example.pikiew.v2.ui.account.ProfileStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

internal enum class FavoriteAccess { LOADING, GUEST, VERIFY, PROFILE, READY }

internal fun AccountState.favoriteAccess(): FavoriteAccess = when {
    !initialized -> FavoriteAccess.LOADING
    identity == null -> if (busy) FavoriteAccess.LOADING else FavoriteAccess.GUEST
    !identity.emailVerified -> if (busy) FavoriteAccess.LOADING else FavoriteAccess.VERIFY
    profileStatus == ProfileStatus.READY -> FavoriteAccess.READY
    profileStatus == ProfileStatus.LOADING || busy -> FavoriteAccess.LOADING
    else -> FavoriteAccess.PROFILE
}

class FavoritesViewModel(repository: FavoritesRepository) : ViewModel() {
    val controller = FavoritesController(repository, viewModelScope)
    val state = controller.state
    private var accountObserver: Job? = null

    fun observeAccount(account: StateFlow<AccountState>) {
        if (accountObserver != null) return
        accountObserver = viewModelScope.launch {
            account.collect { value ->
                val uid = value.identity?.uid
                // Keep an already-bound session during a same-UID profile refresh;
                // the UI hides it until the profile is confirmed again. A new
                // identity, failed profile or verification loss clears it immediately.
                val verifiedUid = uid?.takeIf {
                    value.identity?.emailVerified == true &&
                        (value.favoriteAccess() == FavoriteAccess.READY ||
                            (value.profileStatus == ProfileStatus.LOADING && controller.state.value.uid == it))
                }
                controller.bind(verifiedUid)
            }
        }
    }
}
