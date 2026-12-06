package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "searches")
data class SearchEntity(
    @PrimaryKey val cacheKey: String, // "$keyword:$page"
    val keyword: String,
    val page: Int,
    val pagesCount: Int,
    val searchFilmsCountResult: Int,
    val filmsJson: String, // сериализованный список фильмов
    val cachedAt: Long = System.currentTimeMillis()
)