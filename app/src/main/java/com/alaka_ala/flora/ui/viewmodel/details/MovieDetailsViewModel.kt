package com.alaka_ala.flora.ui.viewmodel.details

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.network.cdn.collapse.CollapseRepository
import com.alaka_ala.flora.data.network.cdn.collapse.common.CollapseApi
import com.alaka_ala.flora.data.network.cdn.collapse.common.CollapseRetrofitClient
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DetailsUiState {
    data object Loading : DetailsUiState
    data class Success(val movie: MovieDetailsData) : DetailsUiState
    data class Error(@StringRes val messageRes: Int) : DetailsUiState
}

class MovieDetailsViewModel(
    private val repository: KinopoiskRepository,
    private val favoritesRepository: FavoritesRepository,
    progressRepository: PlaybackProgressRepository,
    private val activityRepository: ActivityRepository,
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

    private val _facts = MutableStateFlow<SectionState<FactItem>>(SectionState.Loading)
    val facts: StateFlow<SectionState<FactItem>> = _facts.asStateFlow()

    // Закладки объявлены до init: collect ниже может прийти синхронно,
    // и тогда обращение к _isBookmarked не должно встречать null.
    private var viewEventRecorded = false
    private val _isBookmarked = MutableStateFlow(false)
    val isBookmarked: StateFlow<Boolean> = _isBookmarked.asStateFlow()

    /**
     * Сохранённая точка именно этого фильма/сериала. Поток читает отдельную
     * запись по id, поэтому история других фильмов и последний просмотр на
     * главной на неё не влияют.
     */
    val playbackProgress: StateFlow<PlaybackProgress?> =
        progressRepository.observe(kinopoiskId.toString())
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = null,
            )

    init {
        viewModelScope.launch {
            favoritesRepository.observeIsFavorite(kinopoiskId).collect { isFavorite ->
                _isBookmarked.value = isFavorite
            }
        }
        loadAll()
    }

    fun loadAll(forceRefresh: Boolean = false) {
        loadDetails(forceRefresh)
        loadSimilar(forceRefresh)
        loadSequelsAndPrequels(forceRefresh)
        loadFacts(forceRefresh)
    }

    private fun loadDetails(forceRefresh: Boolean) {
        viewModelScope.launch {
            _detailsState.value = DetailsUiState.Loading
            try {
                val movie = repository.getMovieDetails(kinopoiskId, forceRefresh)
                _detailsState.value = if (movie != null) {
                    if (!viewEventRecorded) {
                        viewEventRecorded = true
                        recordEvent("view_film", mapOf("filmId" to kinopoiskId.toString()))
                    }
                    DetailsUiState.Success(movie)
                } else {
                    DetailsUiState.Error(R.string.details_error)
                }
            } catch (e: Exception) {
                _detailsState.value = DetailsUiState.Error(R.string.player_error_load_short)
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

    fun loadFacts(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            _facts.value = SectionState.Loading
            try {
                val resp = repository.getFacts(kinopoiskId, forceRefresh)
                val items = resp?.items ?: emptyList()
                _facts.value = if (items.isEmpty()) SectionState.Empty
                else SectionState.Content(items)
            } catch (e: Exception) {
                _facts.value = SectionState.Empty
            }
        }
    }

    fun checkBookmark(kinopoiskId: Int) {
        viewModelScope.launch {
            _isBookmarked.value = runCatching {
                favoritesRepository.isFavorite(kinopoiskId)
            }.getOrDefault(false)
        }
    }

    fun toggleBookmark(movie: MovieDetailsData) {
        viewModelScope.launch {
            val id = movie.kinopoiskId ?: return@launch
            try {
                if (favoritesRepository.isFavorite(id)) {
                    favoritesRepository.removeFavorite(id)
                    _isBookmarked.value = false
                    recordEvent("remove_favorite", mapOf("filmId" to id.toString()))
                } else {
                    favoritesRepository.addFavorite(
                        FavoriteItem(
                            filmId = id,
                            type = mediaTypeOf(movie),
                            title = movie.nameRu ?: movie.nameEn ?: movie.nameOriginal ?: "",
                            posterUrl = movie.posterUrl ?: movie.posterUrlPreview
                                ?: movie.coverUrl,
                            addedAt = System.currentTimeMillis(),
                            isFavorite = true,
                            genres = movie.genres?.mapNotNull { it.name }
                                .orEmpty()
                                .filter { it.isNotBlank() },
                        )
                    )
                    _isBookmarked.value = true
                    recordEvent("add_favorite", mapOf("filmId" to id.toString()))
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                // Состояние останется прежним: UI получит его из реактивного потока.
            }
        }
    }

    private fun mediaTypeOf(movie: MovieDetailsData): String {
        val apiType = movie.type.orEmpty().uppercase()
        return if (movie.serial == true || apiType.contains("SERIES")) {
            MediaTypes.SERIES
        } else {
            MediaTypes.MOVIE
        }
    }

    private fun recordEvent(type: String, metadata: Map<String, String>) {
        viewModelScope.launch {
            try {
                activityRepository.recordEvent(type, metadata)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                // Аналитика не должна ломать просмотр фильма.
            }
        }
    }
}
