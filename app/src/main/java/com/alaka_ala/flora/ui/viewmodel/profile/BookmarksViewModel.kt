package com.alaka_ala.flora.ui.viewmodel.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.profile.local.bookmark.BookmarkEntity
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BookmarksViewModel(
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        favoritesRepository.observeFavorites()
            .map { favorites ->
                favorites.map { favorite ->
                    BookmarkEntity(
                        kinopoiskId = favorite.filmId,
                        title = favorite.title,
                        posterUrl = favorite.posterUrl.orEmpty(),
                        isBookmarked = true,
                        isHistory = false,
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    fun clearBookmarks() {
        viewModelScope.launch { favoritesRepository.clear() }
    }
}

class BookmarksViewModelFactory(
    private val favoritesRepository: FavoritesRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return BookmarksViewModel(favoritesRepository) as T
    }
}
