package com.alaka_ala.flora.data.network.kinopoisk.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sequels")
data class SequelsEntity(
    @PrimaryKey val kinopoiskId: Int,
    val itemsJson: String,
    val cachedAt: Long = System.currentTimeMillis()
)
