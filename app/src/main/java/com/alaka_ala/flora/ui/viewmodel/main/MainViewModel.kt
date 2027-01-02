package com.alaka_ala.flora.ui.viewmodel.main

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.data.network.kinopoisk.enums.CollectionType
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Модель для одной горизонтальной секции на главной
data class HomeSection(
    val id: String,
    @StringRes val titleRes: Int,
    val movies: List<MovieDetailsData>
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(@StringRes val messageRes: Int) : UiState<Nothing>
}

class MainViewModel(
    private val repo: KinopoiskRepository,
    progressRepository: PlaybackProgressRepository,
) : ViewModel() {

    private val _sections = MutableStateFlow<UiState<List<HomeSection>>>(UiState.Loading)
    val sections: StateFlow<UiState<List<HomeSection>>> = _sections.asStateFlow()

    /** Незавершённые фильмы и сериалы, последние — первыми. */
    val recentProgress: StateFlow<List<PlaybackProgress>> =
        progressRepository.observeRecent(limit = 10)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList(),
            )

    init {
        loadHomeData()
    }

    fun loadHomeData(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _sections.value = UiState.Loading
            try {
                // Запускаем загрузку нескольких коллекций параллельно
                val popularDeferred = async {
                    repo.getCollection(CollectionType.TOP_POPULAR_ALL.name, 1, forceRefresh)
                }
                val seriesDeferred = async {
                    repo.getCollection(CollectionType.POPULAR_SERIES.name, 1, forceRefresh)
                }
                val top250Deferred = async {
                    repo.getCollection(CollectionType.TOP_250_MOVIES.name, 1, forceRefresh)
                }

                // Ждем результаты
                val popular = popularDeferred.await()
                val series = seriesDeferred.await()
                val top250 = top250Deferred.await()

                val resultSections = mutableListOf<HomeSection>()

                if (popular != null && popular.items.isNotEmpty()) {
                    resultSections.add(HomeSection(CollectionType.TOP_POPULAR_ALL.name, R.string.home_section_popular, popular.items))
                }
                if (series != null && series.items.isNotEmpty()) {
                    resultSections.add(HomeSection(CollectionType.POPULAR_SERIES.name, R.string.home_section_popular_series, series.items))
                }
                if (top250 != null && top250.items.isNotEmpty()) {
                    resultSections.add(HomeSection(CollectionType.TOP_250_MOVIES.name, R.string.home_section_top250, top250.items))
                }
                if (resultSections.isNotEmpty()) {
                    _sections.value = UiState.Success(resultSections)
                } else {
                    _sections.value = UiState.Error(R.string.home_error_data)
                }

            } catch (e: Exception) {
                _sections.value = UiState.Error(R.string.home_error_network)
            }
        }
    }
}
