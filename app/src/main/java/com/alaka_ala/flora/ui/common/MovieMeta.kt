package com.alaka_ala.flora.ui.common

import android.content.res.Resources
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData

/** Короткая строка метаданных для hero-блока страницы фильма. */
fun movieMetaLine(movie: MovieDetailsData, resources: Resources): String = buildList {
    movie.year?.takeIf { it.isNotBlank() }?.let(::add)
    movie.filmLength?.takeIf { it > 0 }?.let { add(formatMovieRuntime(it, resources)) }
    movie.ratingAgeLimits?.takeIf { it.isNotBlank() }?.let(::add)
}.joinToString(" · ")

fun formatMovieRuntime(minutes: Int, resources: Resources): String {
    if (minutes < 60) return resources.getString(R.string.common_duration_minutes, minutes)
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) {
        resources.getString(R.string.common_duration_hours, hours)
    } else {
        resources.getString(R.string.common_duration_hours_minutes, hours, rest)
    }
}
