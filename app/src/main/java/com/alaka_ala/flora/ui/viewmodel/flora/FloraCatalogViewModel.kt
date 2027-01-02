package com.alaka_ala.flora.ui.viewmodel.flora

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.catalog.FloraCatalogRepository
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.domain.catalog.FloraCatalogResult
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FloraCatalogUiState(
    val collections: List<FloraCatalogCollection> = emptyList(),
    val collectionsLoading: Boolean = true,
    val collectionsOffline: Boolean = false,
    val collectionsError: Boolean = false,
    val films: List<FloraCatalogFilm> = emptyList(),
    val query: String = "",
    val filter: FloraFilmFilter = FloraFilmFilter.ALL,
    val page: Int = 1,
    val pages: Int = 1,
    val total: Int = 0,
    val catalogLoading: Boolean = true,
    val catalogLoadingMore: Boolean = false,
    val catalogOffline: Boolean = false,
    val catalogError: Boolean = false,
) {
    val isOffline: Boolean
        get() = collectionsOffline || catalogOffline
}

class FloraCatalogViewModel(
    private val repository: FloraCatalogRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(FloraCatalogUiState())
    val state: StateFlow<FloraCatalogUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var catalogRequestId = 0

    init {
        loadCollections(forceRefresh = false)
        loadCatalogFirst(forceRefresh = false)
    }

    fun refresh() {
        searchJob?.cancel()
        loadCollections(forceRefresh = true)
        loadCatalogFirst(forceRefresh = true)
    }

    fun retryCollections() {
        loadCollections(forceRefresh = true)
    }

    fun retryCatalog() {
        val current = _state.value
        if (current.films.isEmpty() || current.page >= current.pages) {
            loadCatalogFirst(forceRefresh = true)
        } else {
            loadNextPage()
        }
    }

    fun onQueryChange(value: String) {
        if (value == _state.value.query) return
        _state.update { it.copy(query = value) }
        // Отменяем устаревшие ответы сразу, не дожидаясь дебаунса.
        catalogRequestId++
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            loadCatalogFirst(forceRefresh = false)
        }
    }

    fun clearQuery() {
        onQueryChange("")
    }

    fun onFilterChange(filter: FloraFilmFilter) {
        if (filter == _state.value.filter) return
        _state.update { it.copy(filter = filter) }
        catalogRequestId++
        searchJob?.cancel()
        loadCatalogFirst(forceRefresh = false)
    }

    fun loadNextPage() {
        val current = _state.value
        if (current.catalogLoading || current.catalogLoadingMore || current.page >= current.pages) return
        val requestId = catalogRequestId
        val nextPage = current.page + 1
        viewModelScope.launch {
            _state.update { it.copy(catalogLoadingMore = true, catalogError = false) }
            when (val result = repository.films(current.query, current.filter, nextPage, false)) {
                is FloraCatalogResult.Success -> if (requestId == catalogRequestId) {
                    _state.update { state ->
                        state.copy(
                            films = (state.films + result.value.items).distinctBy { it.id },
                            page = result.value.page,
                            pages = result.value.pages.coerceAtLeast(1),
                            total = result.value.total,
                            catalogLoadingMore = false,
                            catalogOffline = result.offline,
                            catalogError = false,
                        )
                    }
                }

                is FloraCatalogResult.Failure -> if (requestId == catalogRequestId) {
                    _state.update { it.copy(catalogLoadingMore = false, catalogError = true) }
                }
            }
        }
    }

    private fun loadCollections(forceRefresh: Boolean) {
        viewModelScope.launch {
            _state.update { it.copy(collectionsLoading = true, collectionsError = false) }
            when (val result = repository.collections(forceRefresh)) {
                is FloraCatalogResult.Success -> _state.update {
                    it.copy(
                        collections = result.value,
                        collectionsLoading = false,
                        collectionsOffline = result.offline,
                        collectionsError = false,
                    )
                }

                is FloraCatalogResult.Failure -> _state.update {
                    it.copy(
                        collectionsLoading = false,
                        collectionsOffline = false,
                        collectionsError = true,
                    )
                }
            }
        }
    }

    private fun loadCatalogFirst(forceRefresh: Boolean) {
        val requestId = ++catalogRequestId
        val query = _state.value.query
        val filter = _state.value.filter
        viewModelScope.launch {
            _state.update {
                it.copy(catalogLoading = true, catalogLoadingMore = false, catalogError = false)
            }
            when (val result = repository.films(query, filter, 1, forceRefresh)) {
                is FloraCatalogResult.Success -> if (requestId == catalogRequestId) {
                    _state.update {
                        it.copy(
                            films = result.value.items,
                            page = result.value.page,
                            pages = result.value.pages.coerceAtLeast(1),
                            total = result.value.total,
                            catalogLoading = false,
                            catalogOffline = result.offline,
                            catalogError = false,
                        )
                    }
                }

                is FloraCatalogResult.Failure -> if (requestId == catalogRequestId) {
                    _state.update {
                        it.copy(
                            films = emptyList(),
                            page = 1,
                            pages = 1,
                            total = 0,
                            catalogLoading = false,
                            catalogOffline = false,
                            catalogError = true,
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}

class FloraCatalogViewModelFactory(
    private val repository: FloraCatalogRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FloraCatalogViewModel::class.java)) {
            return FloraCatalogViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
