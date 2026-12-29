package com.example.pikiew.v2.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pikiew.v2.domain.CatalogRepository
import com.example.pikiew.v2.domain.PublicCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CatalogState(
    val municipalityId: String? = null,
    val catalog: PublicCatalog? = null,
    val loading: Boolean = true,
    val failed: Boolean = false
)

class CatalogViewModel(private val repository: CatalogRepository) : ViewModel() {
    private val mutableState = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = mutableState.asStateFlow()
    private var loadJob: Job? = null

    fun reload(municipalityId: String) {
        loadJob?.cancel()
        mutableState.value = CatalogState(municipalityId = municipalityId)
        loadJob = viewModelScope.launch {
            try {
                val catalog = repository.load(municipalityId)
                mutableState.value = CatalogState(municipalityId, catalog, loading = false)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Do not display potentially revoked catalog data when the server read fails.
                mutableState.value = CatalogState(municipalityId, loading = false, failed = true)
            }
        }
    }

    fun clear() {
        loadJob?.cancel()
        mutableState.value = CatalogState()
    }
}
