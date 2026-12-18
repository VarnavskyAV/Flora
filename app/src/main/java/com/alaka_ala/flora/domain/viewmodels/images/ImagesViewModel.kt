package com.alaka_ala.flora.domain.viewmodels.images

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.models.ImageItems
import com.alaka_ala.flora.domain.viewmodels.details.SectionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ImagesViewModel(
    private val repository: KinopoiskRepository,
    private val kinopoiskId: Int
) : ViewModel() {

    private val _images = MutableStateFlow<SectionState<ImageItems>>(SectionState.Loading)
    val images: StateFlow<SectionState<ImageItems>> = _images.asStateFlow()

    private val _selectedType = MutableStateFlow("STILL")
    val selectedType: StateFlow<String> = _selectedType.asStateFlow()

    init {
        load("STILL")
    }

    fun selectType(type: String) {
        if (_selectedType.value == type) return
        _selectedType.value = type
        load(type)
    }

    fun load(type: String) {
        viewModelScope.launch {
            _images.value = SectionState.Loading
            try {
                val resp = repository.getImages(kinopoiskId, type = type)
                val items = resp?.items ?: emptyList()
                _images.value = if (items.isEmpty()) SectionState.Empty
                else SectionState.Content(items)
            } catch (e: Exception) {
                _images.value = SectionState.Empty
            }
        }
    }
}