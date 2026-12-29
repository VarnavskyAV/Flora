package com.alaka_ala.flora.domain.viewmodels.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.local.bookmark.BookmarkDao
import com.alaka_ala.flora.data.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository

class MovieDetailsViewModelFactory(
    private val repository: KinopoiskRepository,
    private val bookmarkDao: BookmarkDao,
    private val progressRepository: PlaybackProgressRepository,
    private val movieId: Int
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MovieDetailsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MovieDetailsViewModel(repository, bookmarkDao, progressRepository, movieId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
