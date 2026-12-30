package com.alaka_ala.flora.data.profile.local.bookmark

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey
    val kinopoiskId: Int,
    val title: String,
    val posterUrl: String,
    val isBookmarked: Boolean = true,
    val isHistory: Boolean = false
)