package com.alaka_ala.flora.domain.viewmodels.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository

class CollectionMoviesViewModelFactory (
    private val repository: KinopoiskRepository
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(CollectionMoviesViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return CollectionMoviesViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
}