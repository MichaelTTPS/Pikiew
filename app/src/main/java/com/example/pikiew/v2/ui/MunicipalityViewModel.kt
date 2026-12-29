package com.example.pikiew.v2.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.v2.domain.Municipality
import com.example.pikiew.v2.domain.MunicipalityRepository
import com.example.pikiew.v2.domain.MunicipalitySelectionStore
import com.example.pikiew.v2.domain.selectedBy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface MunicipalityState {
    data object Loading : MunicipalityState
    data class Error(val choosing: Boolean) : MunicipalityState
    data class Ready(
        val available: List<Municipality>,
        val selected: Municipality?,
        val choosing: Boolean,
        val saving: Boolean = false,
        val saveFailed: Boolean = false
    ) : MunicipalityState
}

class MunicipalityViewModel(
    private val repository: MunicipalityRepository,
    private val selectionStore: MunicipalitySelectionStore
) : ViewModel() {
    private val mutableState = MutableStateFlow<MunicipalityState>(MunicipalityState.Loading)
    val state: StateFlow<MunicipalityState> = mutableState.asStateFlow()
    private var loadJob: Job? = null

    init {
        reload()
    }

    fun reload(chooseAfterLoad: Boolean = false) {
        if ((mutableState.value as? MunicipalityState.Ready)?.saving == true) return
        loadJob?.cancel()
        mutableState.value = MunicipalityState.Loading
        loadJob = viewModelScope.launch {
            try {
                val available = repository.activeMunicipalities()
                val savedId = selectionStore.read()
                val selected = available.selectedBy(savedId)
                if (savedId != null && selected == null) selectionStore.clear()
                mutableState.value = MunicipalityState.Ready(
                    available = available,
                    selected = selected,
                    choosing = chooseAfterLoad || selected == null
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = MunicipalityState.Error(choosing = chooseAfterLoad)
            }
        }
    }

    fun changeMunicipality() {
        // Refresh the public directory before offering a new selection.
        reload(chooseAfterLoad = true)
    }

    fun cancelSelection() {
        val current = mutableState.value as? MunicipalityState.Ready ?: return
        if (!current.saving && current.selected != null) {
            mutableState.value = current.copy(choosing = false, saveFailed = false)
        }
    }

    fun select(id: String) {
        val current = mutableState.value as? MunicipalityState.Ready ?: return
        if (current.saving || !current.choosing) return
        val chosen = current.available.selectedBy(id) ?: return
        mutableState.value = current.copy(saving = true, saveFailed = false)
        viewModelScope.launch {
            try {
                selectionStore.save(chosen.id)
                mutableState.value = current.copy(
                    selected = chosen, choosing = false, saving = false, saveFailed = false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                mutableState.value = current.copy(saving = false, saveFailed = true)
            }
        }
    }
}
