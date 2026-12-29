package com.alaka_ala.flora.domain.viewmodels.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.alaka_ala.flora.data.local.preferences.SearchHistoryPrefs
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository

class SearchViewModelFactory(
    private val repository: KinopoiskRepository,
    private val historyPrefs: SearchHistoryPrefs,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return SearchViewModel(repository, historyPrefs) as T
    }
}
