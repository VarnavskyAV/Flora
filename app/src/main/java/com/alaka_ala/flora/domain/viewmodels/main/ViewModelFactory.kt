package com.alaka_ala.flora.domain.viewmodels.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel

class ViewModelFactory(
    private val repository: KinopoiskRepository,
    private val movieId: Int? = null // Добавили опциональный ID
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository) as T
        }
        if (modelClass.isAssignableFrom(MovieDetailsViewModel::class.java)) {
            val id = movieId ?: throw IllegalArgumentException("movieId is required for MovieDetailsViewModel")
            return MovieDetailsViewModel(repository, id) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}