package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "search_filters")
data class SearchFilterEntity(
    @PrimaryKey val cacheKey: String,
    val order: String,
    val type: String,
    val ratingFrom: Int,
    val ratingTo: Int,
    val yearFrom: Int,
    val yearTo: Int,
    val keyword: String?,
    val page: Int,
    val total: Int,
    val totalPages: Int,
    val itemsJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)