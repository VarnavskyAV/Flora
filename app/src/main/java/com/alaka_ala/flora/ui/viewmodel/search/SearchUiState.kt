package com.alaka_ala.flora.ui.viewmodel.search

import androidx.annotation.StringRes
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.enums.OrderParam
import com.alaka_ala.flora.data.network.kinopoisk.enums.TypeParam
import com.alaka_ala.flora.data.network.kinopoisk.models.FilteredFilmItem
import java.time.Year

sealed interface SearchUiState {
    data object Idle : SearchUiState
    data object Loading : SearchUiState
    data class Error(@StringRes val messageRes: Int) : SearchUiState
    data class Success(
        val items: List<FilteredFilmItem>,
        val totalPages: Int,
        val page: Int,
        val isLoadingMore: Boolean = false
    ) : SearchUiState
}

const val MIN_YEAR = 1900
val MAX_YEAR = Year.now().value + 1   // задел на будущее, напр. 2027

data class FilterState(
    val order: OrderParam = OrderParam.RATING,
    val type: TypeParam = TypeParam.ALL,
    val ratingFrom: Int = 0,
    val ratingTo: Int = 10,
    val yearFrom: Int = MIN_YEAR,
    val yearTo: Int = MAX_YEAR
) {
    val activeFiltersCount: Int
        get() = listOf(
            order != OrderParam.RATING,
            type != TypeParam.ALL,
            ratingFrom != 0,
            ratingTo != 10,
            yearFrom != MIN_YEAR,
            yearTo != MAX_YEAR
        ).count { it }
}
