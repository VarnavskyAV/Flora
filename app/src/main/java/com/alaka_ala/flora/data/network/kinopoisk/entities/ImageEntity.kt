package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "images")
data class ImageEntity(
    @PrimaryKey val cacheKey: String, // "$kinopoiskId:$type:$page"
    val kinopoiskId: Int,
    val type: String,
    val page: Int,
    val total: Int,
    val totalPages: Int,
    val itemsJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)