package com.alaka_ala.flora.data.profile.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** История поиска: одна строка на запрос, порядок задаётся временем использования. */
@Entity(
    tableName = "search_history",
    primaryKeys = ["userId", "normalizedQuery"],
    indices = [Index(value = ["userId"])],
)
data class SearchHistoryEntity(
    val userId: String,
    val normalizedQuery: String,
    val query: String,
    val lastUsedAt: Long,
)

@Entity(tableName = "profile_appearance")
data class AppearanceEntity(
    @PrimaryKey
    val userId: String,
    val themeMode: String,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val backgroundArgb: Long,
    val navSameAsBackground: Boolean,
    val playerControlStyle: String,
    val playerFocusArgb: Long?,
    val playerSelectedArgb: Long?,
    val playerInactiveArgb: Long?,
    val updatedAt: Long,
)

@Entity(tableName = "profile_onboarding")
data class OnboardingEntity(
    @PrimaryKey
    val userId: String,
    val permissionsOnboardingShown: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "profile_update_preferences")
data class UpdatePreferencesEntity(
    @PrimaryKey
    val userId: String,
    val dismissedVersionCode: Long,
    val updatedAt: Long,
)
