package com.alaka_ala.flora.ui.common

import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData

/** Короткая строка метаданных для hero-блока страницы фильма. */
fun movieMetaLine(movie: MovieDetailsData): String = buildList {
    movie.year?.takeIf { it.isNotBlank() }?.let(::add)
    movie.filmLength?.takeIf { it > 0 }?.let { add(formatMovieRuntime(it)) }
    movie.ratingAgeLimits?.takeIf { it.isNotBlank() }?.let(::add)
}.joinToString(" · ")

fun formatMovieRuntime(minutes: Int): String {
    if (minutes < 60) return "$minutes мин"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0) "$hours ч" else "$hours ч $rest мин"
}
