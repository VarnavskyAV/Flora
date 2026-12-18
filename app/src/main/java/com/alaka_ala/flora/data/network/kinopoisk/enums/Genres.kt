package com.alaka_ala.flora.data.network.kinopoisk.enums

import com.alaka_ala.flora.data.network.kinopoisk.models.Genre

object Genres {
    val ALL: List<Genre> = listOf(
        Genre(1, "триллер"),
        Genre(2, "драма"),
        Genre(3, "криминал"),
        Genre(4, "мелодрама"),
        Genre(5, "детектив"),
        Genre(6, "фантастика"),
        Genre(7, "приключения"),
        Genre(8, "биография"),
        Genre(9, "фильм-нуар"),
        Genre(10, "вестерн"),
        Genre(11, "боевик"),
        Genre(12, "фэнтези"),
        Genre(13, "комедия"),
        Genre(14, "военный"),
        Genre(15, "история"),
        Genre(16, "музыка"),
        Genre(17, "ужасы"),
        Genre(18, "мультфильм"),
        Genre(19, "семейный"),
        Genre(20, "мюзикл"),
        Genre(21, "спорт"),
        Genre(22, "документальный"),
        Genre(23, "короткометражка"),
        Genre(24, "аниме"),
        Genre(25, ""),
        Genre(26, "новости"),
        Genre(27, "концерт"),
        Genre(28, "для взрослых"),
        Genre(29, "церемония"),
        Genre(30, "реальное ТВ"),
        Genre(31, "игра"),
        Genre(32, "ток-шоу"),
        Genre(33, "детский")
    )

    private val byId: Map<Int, Genre> = ALL.associateBy { it.id }
    private val byName: Map<String, Genre> = ALL.associateBy { it.name }

    fun byId(id: Int): Genre? = byId[id]
    fun byName(name: String): Genre? = byName[name]
}