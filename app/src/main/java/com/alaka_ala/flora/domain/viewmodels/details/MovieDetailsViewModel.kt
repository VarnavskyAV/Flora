package com.alaka_ala.flora.domain.viewmodels.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data class Success(val movie: MovieDetailsData) : DetailsUiState
    data class Error(val message: String) : DetailsUiState
}

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data object Empty : SectionState<Nothing>
    data class Content<T>(val items: List<T>) : SectionState<T>
}

class MovieDetailsViewModel(
    private val repository: KinopoiskRepository,
    private val kinopoiskId: Int
) : ViewModel() {

    private val _detailsState = MutableStateFlow<DetailsUiState>(DetailsUiState.Loading)
    val detailsState: StateFlow<DetailsUiState> = _detailsState.asStateFlow()

    private val _similar = MutableStateFlow<SectionState<SimilarItem>>(SectionState.Loading)
    val similar: StateFlow<SectionState<SimilarItem>> = _similar.asStateFlow()

    private val _sequels = MutableStateFlow<SectionState<SequelsApiResponse>>(SectionState.Loading)
    val sequels: StateFlow<SectionState<SequelsApiResponse>> = _sequels.asStateFlow()

    private val _prequels = MutableStateFlow<SectionState<SequelsApiResponse>>(SectionState.Loading)
    val prequels: StateFlow<SectionState<SequelsApiResponse>> = _prequels.asStateFlow()

    init {
        loadAll()
    }

    fun loadAll(forceRefresh: Boolean = false) {
        loadDetails(forceRefresh)
        loadSimilar(forceRefresh)
        loadSequelsAndPrequels(forceRefresh)
    }

    private fun loadDetails(forceRefresh: Boolean) {
        viewModelScope.launch {
            _detailsState.value = DetailsUiState.Loading
            try {
                val movie = repository.getMovieDetails(kinopoiskId, forceRefresh)
                _detailsState.value = if (movie != null) {
                    DetailsUiState.Success(movie)
                } else {
                    DetailsUiState.Error("Не удалось загрузить фильм")
                }
            } catch (e: Exception) {
                _detailsState.value = DetailsUiState.Error(e.message ?: "Ошибка загрузки")
            }
        }
    }

    private fun loadSimilar(forceRefresh: Boolean) {
        viewModelScope.launch {
            _similar.value = SectionState.Loading
            try {
                val resp = repository.getSimilar(kinopoiskId, forceRefresh)
                val items = resp?.items ?: emptyList()
                _similar.value = if (items.isEmpty()) SectionState.Empty
                else SectionState.Content(items)
            } catch (e: Exception) {
                _similar.value = SectionState.Empty
            }
        }
    }

    private fun loadSequelsAndPrequels(forceRefresh: Boolean) {
        viewModelScope.launch {
            _sequels.value = SectionState.Loading
            _prequels.value = SectionState.Loading
            try {
                val all = repository.getSequelsAndPrequels(kinopoiskId, forceRefresh) ?: emptyList()
                val seq = all.filter { it.relationType == "SEQUEL" }
                val pre = all.filter { it.relationType == "PREQUEL" }
                _sequels.value = if (seq.isEmpty()) SectionState.Empty else SectionState.Content(seq)
                _prequels.value = if (pre.isEmpty()) SectionState.Empty else SectionState.Content(pre)
            } catch (e: Exception) {
                _sequels.value = SectionState.Empty
                _prequels.value = SectionState.Empty
            }
        }
    }
}