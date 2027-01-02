package com.alaka_ala.flora.ui.viewmodel.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.profile.repository.SearchHistoryRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SearchViewModel(
    private val repository: KinopoiskRepository,
    private val historyRepository: SearchHistoryRepository,
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    private val _filters = MutableStateFlow(FilterState())
    val filters = _filters.asStateFlow()

    private val _state = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val state = _state.asStateFlow()

    val history: StateFlow<List<String>> = historyRepository.observeHistory()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var currentPage = 1
    private var totalPages = 1

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun onFiltersChange(value: FilterState) {
        _filters.value = value
    }

    fun resetFilters() {
        _filters.value = FilterState()
    }

    fun searchNow() {
        val keyword = _query.value.trim()
        if (keyword.isNotEmpty()) {
            viewModelScope.launch { historyRepository.add(keyword) }
        }
        currentPage = 1
        loadPage(reset = true)
    }

    fun removeHistoryQuery(value: String) {
        viewModelScope.launch { historyRepository.remove(value) }
    }

    fun clearHistory() {
        viewModelScope.launch { historyRepository.clear() }
    }

    fun loadNextPage() {
        val s = _state.value
        if (s !is SearchUiState.Success) return
        if (s.isLoadingMore || currentPage >= totalPages) return
        currentPage++
        loadPage(reset = false)
    }

    private fun loadPage(reset: Boolean) {
        viewModelScope.launch {
            val f = _filters.value
            val keyword = _query.value.takeIf { it.isNotBlank() }

            if (reset) {
                _state.value = SearchUiState.Loading
            } else {
                val cur = _state.value
                if (cur is SearchUiState.Success) {
                    _state.value = cur.copy(isLoadingMore = true)
                }
            }

            try {
                val resp = repository.searchByFilter(
                    order = f.order.value,
                    type = f.type.value,
                    ratingFrom = f.ratingFrom,
                    ratingTo = f.ratingTo,
                    yearFrom = f.yearFrom,
                    yearTo = f.yearTo,
                    keyword = keyword,
                    page = currentPage
                )

                if (resp == null) {
                    if (reset) _state.value = SearchUiState.Error(R.string.error_no_data)
                    else {
                        val cur = _state.value
                        if (cur is SearchUiState.Success) {
                            _state.value = cur.copy(isLoadingMore = false)
                        }
                    }
                    return@launch
                }

                totalPages = resp.totalPages
                val newItems = resp.items

                if (reset) {
                    _state.value = SearchUiState.Success(
                        items = newItems,
                        totalPages = totalPages,
                        page = currentPage
                    )
                } else {
                    val cur = _state.value
                    if (cur is SearchUiState.Success) {
                        _state.value = cur.copy(
                            items = cur.items + newItems,
                            page = currentPage,
                            isLoadingMore = false
                        )
                    }
                }
            } catch (e: Exception) {
                if (reset) {
                    _state.value = SearchUiState.Error(R.string.error_generic)
                } else {
                    val cur = _state.value
                    if (cur is SearchUiState.Success) {
                        _state.value = cur.copy(isLoadingMore = false)
                    }
                }
            }
        }
    }
}
