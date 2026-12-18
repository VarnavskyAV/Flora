package com.alaka_ala.flora.domain.viewmodels.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository

class ViewModelFactory(
    private val kinopoiskRepository: KinopoiskRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        // Проверяем, какой ViewModel хочет создать Android
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            // Создаем MainViewModel с ОБОИМИ репозиториями
            return MainViewModel(kinopoiskRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}