package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_trailers")
data class VideosEntity(
    @PrimaryKey val kinopoiskId : Int,
    val total : Int,
    val itemsJson : String,
    val cachedAt: Long = System.currentTimeMillis()
)
