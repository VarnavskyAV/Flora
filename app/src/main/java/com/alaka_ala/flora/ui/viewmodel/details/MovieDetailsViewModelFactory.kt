package com.alaka_ala.flora.ui.viewmodel.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository

class MovieDetailsViewModelFactory(
    private val repository: KinopoiskRepository,
    private val favoritesRepository: FavoritesRepository,
    private val progressRepository: PlaybackProgressRepository,
    private val activityRepository: ActivityRepository,
    private val movieId: Int
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MovieDetailsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MovieDetailsViewModel(
                repository,
                favoritesRepository,
                progressRepository,
                activityRepository,
                movieId,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
