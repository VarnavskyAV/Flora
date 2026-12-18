package com.alaka_ala.flora.data.network.kinopoisk.enums

enum class OrderParam(val value: String, val label: String) {
    RATING("RATING", "По рейтингу"),
    NUM_VOTE("NUM_VOTE", "По голосам"),
    YEAR("YEAR", "По году")
}

enum class TypeParam(val value: String, val label: String) {
    ALL("ALL", "Все"),
    FILM("FILM", "Фильмы"),
    TV_SHOW("TV_SHOW", "ТВ-шоу"),
    TV_SERIES("TV_SERIES", "Сериалы"),
    MINI_SERIES("MINI_SERIES", "Мини-сериалы")
}