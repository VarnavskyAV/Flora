package com.alaka_ala.flora.ui.viewmodel.collections

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CollectionUiState(
    val title: String = "",
    val movies: List<MovieDetailsData> = emptyList(),
    val page: Int = 1,
    val totalPages: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    @StringRes val errorRes: Int? = null,
    val endReached: Boolean = false,
    /** Сохранённая позиция скролла (индекс первого видимого элемента). */
    val scrollIndex: Int = 0,
    /** Сохранённое смещение скролла. */
    val scrollOffset: Int = 0
)

class CollectionMoviesViewModel(
    private val repository: KinopoiskRepository
) : ViewModel() {

    private val _state = MutableStateFlow(CollectionUiState())
    val state: StateFlow<CollectionUiState> = _state.asStateFlow()

    private var currentKey: String? = null

    /**
     * Грузит коллекцию.
     * - Если key ТОТ ЖЕ и данные уже есть → ничего не делает (возврат с фильма).
     * - Если key ДРУГОЙ или данных нет → сбрасывает состояние и грузит первую страницу.
     */
    fun load(key: String, title: String) {
        val sameKey = currentKey == key
        val hasData = _state.value.movies.isNotEmpty()

        if (sameKey && hasData) {
            // Возврат на ту же коллекцию — сохраняем состояние и позицию.
            return
        }

        currentKey = key
        _state.value = CollectionUiState(title = title, isLoading = true)
        fetchPage(key, page = 1, append = false)
    }

    fun loadNextPage() {
        val s = _state.value
        if (s.isLoading || s.isLoadingMore || s.endReached || s.errorRes != null) return
        val key = currentKey ?: return
        fetchPage(key, page = s.page + 1, append = true)
    }

    fun retry() {
        val key = currentKey ?: return
        if (_state.value.movies.isEmpty()) {
            _state.update { it.copy(isLoading = true, errorRes = null) }
            fetchPage(key, page = 1, append = false)
        } else {
            _state.update { it.copy(errorRes = null) }
            loadNextPage()
        }
    }

    /** Сохраняет позицию скролла (вызывается из UI при каждом изменении). */
    fun saveScrollPosition(index: Int, offset: Int) {
        _state.update { it.copy(scrollIndex = index, scrollOffset = offset) }
    }

    private fun fetchPage(key: String, page: Int, append: Boolean) {
        viewModelScope.launch {
            _state.update {
                if (append) it.copy(isLoadingMore = true, errorRes = null)
                else it.copy(isLoading = true, errorRes = null)
            }
            try {
                val response = repository.getCollection(type = key, page = page)
                if (response == null) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorRes = R.string.collection_error
                        )
                    }
                    return@launch
                }
                val items = response.items.filterIsInstance<MovieDetailsData>()

                _state.update { s ->
                    val merged = if (append) s.movies + items else items
                    val totalPages = response.totalPages ?: s.totalPages
                    s.copy(
                        movies = merged.distinctBy { it.kinopoiskId },
                        page = page,
                        totalPages = totalPages,
                        isLoading = false,
                        isLoadingMore = false,
                        errorRes = null,
                        endReached = page >= totalPages || items.isEmpty()
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorRes = R.string.collection_error
                    )
                }
            }
        }
    }
}
