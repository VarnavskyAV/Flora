package com.alaka_ala.flora.domain.viewmodels.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.SearchResponse
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Success(val response: SearchResponse) : SearchUiState
    data class Error(val message: String) : SearchUiState
}

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: KinopoiskRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _state = MutableStateFlow<SearchUiState>(SearchUiState.Idle)
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    init {
        // debounce 400 мс — чтобы не дёргать API на каждую букву
        viewModelScope.launch {
            _query
                .debounce(400)
                .distinctUntilChanged()
                .collectLatest { q ->
                    if (q.isBlank()) {
                        _state.value = SearchUiState.Idle
                    } else {
                        performSearch(q)
                    }
                }
        }
    }

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun searchNow() {
        val q = _query.value
        if (q.isNotBlank()) {
            viewModelScope.launch { performSearch(q, forceRefresh = true) }
        }
    }

    private suspend fun performSearch(keyword: String, forceRefresh: Boolean = false) {
        _state.value = SearchUiState.Loading
        try {
            val result = repository.searchByKeyword(keyword, forceRefresh = forceRefresh)
            _state.value = if (result != null) {
                SearchUiState.Success(result)
            } else {
                SearchUiState.Error("Ничего не найдено")
            }
        } catch (e: Exception) {
            _state.value = SearchUiState.Error(e.message ?: "Ошибка поиска")
        }
    }
}