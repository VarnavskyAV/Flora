package com.alaka_ala.flora.data.local.profile.entity

import androidx.room.Entity
import androidx.room.Index

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @androidx.room.PrimaryKey
    val id: String,
    val nickname: String,
    val avatarUri: String?,
    val createdAt: Long,
    val lastLoginAt: Long,
    val updatedAt: Long,
    val schemaVersion: Int,
)

@Entity(
    tableName = "favorite_items",
    primaryKeys = ["userId", "filmId", "type"],
    indices = [Index(value = ["userId"])],
)
data class FavoriteItemEntity(
    val userId: String,
    val filmId: Int,
    val type: String,
    val title: String,
    val posterUrl: String?,
    val addedAt: Long,
    val isFavorite: Boolean,
    val genresJson: String?,
)

@Entity(
    tableName = "watch_history",
    primaryKeys = ["userId", "filmId", "type"],
    indices = [Index(value = ["userId"])],
)
data class WatchHistoryEntity(
    val userId: String,
    val filmId: Int,
    val type: String,
    val title: String,
    val posterUrl: String?,
    val progressSeconds: Long,
    val totalDurationSeconds: Long,
    val lastWatchedAt: Long,
    val status: String,
    val genresJson: String?,
)

@Entity(
    tableName = "app_sessions",
    primaryKeys = ["userId", "sessionId"],
    indices = [Index(value = ["userId"]), Index(value = ["startedAt"])],
)
data class AppSessionEntity(
    val userId: String,
    val sessionId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val durationSeconds: Long,
)

@Entity(
    tableName = "activity_events",
    indices = [Index(value = ["userId"]), Index(value = ["timestamp"])],
)
data class ActivityEventEntity(
    @androidx.room.PrimaryKey
    val eventId: String,
    val userId: String,
    val type: String,
    val timestamp: Long,
    val metadataJson: String,
)

@Entity(tableName = "profile_settings")
data class SettingsEntity(
    @androidx.room.PrimaryKey
    val userId: String,
    val theme: String,
    val language: String,
    val autoDeleteHistoryDays: Int,
    val updatedAt: Long,
)
