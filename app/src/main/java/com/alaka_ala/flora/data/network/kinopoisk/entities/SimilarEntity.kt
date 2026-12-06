package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "similar")
data class SimilarEntity(
    @PrimaryKey val kinopoiskId: Int,
    val total: Int,
    val itemsJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)
