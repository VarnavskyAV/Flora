package com.alaka_ala.flora.ui.viewmodel.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository

class ViewModelFactory(
    private val kinopoiskRepository: KinopoiskRepository,
    private val progressRepository: PlaybackProgressRepository,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        // Проверяем, какой ViewModel хочет создать Android
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            // Создаем MainViewModel с ОБОИМИ репозиториями
            return MainViewModel(kinopoiskRepository, progressRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
