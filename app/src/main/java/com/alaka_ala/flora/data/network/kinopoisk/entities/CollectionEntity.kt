package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.alaka_ala.flora.data.network.kinopoisk.models.CollectionApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val cacheKey: String, // "$type:$page"
    val type: String,
    val page: Int,
    val total: Int,
    val totalPages: Int,
    val movieIds: List<Int>, // список kinopoiskId
    val cachedAt: Long = System.currentTimeMillis()
) {
    fun toModel(movies: List<MovieDetailsData>) =
        CollectionApiResponse(total = total, totalPages = totalPages, items = movies)
}