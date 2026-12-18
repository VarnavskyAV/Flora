package com.alaka_ala.flora.domain.viewmodels.details

sealed interface SectionState<out T> {
    data object Loading : SectionState<Nothing>
    data object Empty : SectionState<Nothing>
    data class Content<T>(val items: List<T>) : SectionState<T>
}