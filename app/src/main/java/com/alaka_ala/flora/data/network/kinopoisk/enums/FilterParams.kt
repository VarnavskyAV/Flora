package com.alaka_ala.flora.data.network.kinopoisk.enums

import androidx.annotation.StringRes
import com.alaka_ala.flora.R

enum class OrderParam(val value: String, @StringRes val labelRes: Int) {
    RATING("RATING", R.string.filter_order_rating),
    NUM_VOTE("NUM_VOTE", R.string.filter_order_votes),
    YEAR("YEAR", R.string.filter_order_year)
}

enum class TypeParam(val value: String, @StringRes val labelRes: Int) {
    ALL("ALL", R.string.filter_type_all),
    FILM("FILM", R.string.filter_type_movie),
    TV_SHOW("TV_SHOW", R.string.filter_type_tv_show),
    TV_SERIES("TV_SERIES", R.string.filter_type_tv_series),
    MINI_SERIES("MINI_SERIES", R.string.filter_type_mini_series)
}
