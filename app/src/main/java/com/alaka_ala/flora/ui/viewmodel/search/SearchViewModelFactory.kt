package com.alaka_ala.flora.ui.viewmodel.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.profile.repository.SearchHistoryRepository

class SearchViewModelFactory(
    private val repository: KinopoiskRepository,
    private val historyRepository: SearchHistoryRepository,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SearchViewModel(repository, historyRepository) as T
    }
}
