package com.alaka_ala.flora.domain.profile.model

import java.time.DayOfWeek
import java.time.LocalDate

/** Идентификатор единственного локального пользователя до появления аккаунтов. */
const val LOCAL_USER_ID = "local-default"

/** Версия пользовательских данных профиля. Она не зависит от версии SQLite-схемы. */
const val PROFILE_SCHEMA_VERSION = 1

/** Версия формата JSON-экспорта. */
const val EXPORT_SCHEMA_VERSION = 1

const val EXPORT_FORMAT = "flora.profile"

object MediaTypes {
    const val MOVIE = "movie"
    const val SERIES = "series"

    fun normalize(raw: String?): String {
        val value = raw.orEmpty().trim().lowercase()
        return if (value.contains("series") || value.contains("serial") || value == "tv") {
            SERIES
        } else {
            MOVIE
        }
    }

    fun playerType(mediaType: String): String =
        if (normalize(mediaType) == SERIES) "SERIES" else "MOVIE"
}

data class UserProfile(
    val id: String,
    val nickname: String,
    val avatarUri: String?,
    val createdAt: Long,
    val lastLoginAt: Long,
    val updatedAt: Long,
    val schemaVersion: Int = PROFILE_SCHEMA_VERSION,
)

data class FavoriteItem(
    val userId: String = LOCAL_USER_ID,
    val filmId: Int,
    val type: String = MediaTypes.MOVIE,
    val title: String,
    val posterUrl: String? = null,
    val addedAt: Long,
    val isFavorite: Boolean = true,
    val genres: List<String> = emptyList(),
)

enum class WatchStatus(val value: String) {
    STARTED("started"),
    COMPLETED("completed");

    companion object {
        fun fromValue(value: String?): WatchStatus =
            entries.firstOrNull { it.value.equals(value, ignoreCase = true) } ?: STARTED
    }
}

data class WatchHistory(
    val userId: String = LOCAL_USER_ID,
    val filmId: Int,
    val type: String = MediaTypes.MOVIE,
    val title: String,
    val posterUrl: String? = null,
    val progressSeconds: Long = 0L,
    val totalDurationSeconds: Long = 0L,
    val lastWatchedAt: Long,
    val status: WatchStatus = WatchStatus.STARTED,
    val genres: List<String> = emptyList(),
) {
    val progressFraction: Float
        get() = if (totalDurationSeconds > 0L) {
            (progressSeconds.toFloat() / totalDurationSeconds.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class AppSession(
    val userId: String = LOCAL_USER_ID,
    val sessionId: String,
    val startedAt: Long,
    val endedAt: Long?,
    val durationSeconds: Long,
)

data class ActivityEvent(
    val userId: String = LOCAL_USER_ID,
    val eventId: String,
    val type: String,
    val timestamp: Long,
    val metadata: Map<String, String> = emptyMap(),
)

data class UserSettings(
    val userId: String = LOCAL_USER_ID,
    val theme: String = "system",
    val language: String = "ru",
    val autoDeleteHistoryDays: Int = 0,
    val updatedAt: Long = 0L,
)

enum class StatsPeriod(val labelKey: String) {
    ALL_TIME("all_time"),
    WEEK("week"),
    MONTH("month"),
}

enum class ChartPeriod(val labelKey: String) {
    WEEK("week"),
    MONTH("month"),
    ALL_TIME("all_time"),
}

data class ActivityStatistics(
    val period: StatsPeriod = StatsPeriod.ALL_TIME,
    val totalSeconds: Long = 0L,
    val averageSessionSeconds: Long = 0L,
    val sessionCount: Int = 0,
    val favoriteWeekday: DayOfWeek? = null,
    val streakDays: Int = 0,
    val hasData: Boolean = false,
)

data class ActivityBucket(
    val date: LocalDate,
    val seconds: Long,
)

data class ActivityChart(
    val period: ChartPeriod = ChartPeriod.WEEK,
    val buckets: List<ActivityBucket> = emptyList(),
    val peakDate: LocalDate? = null,
    val peakSeconds: Long = 0L,
    val totalSeconds: Long = 0L,
    val hasData: Boolean = false,
)

data class GenreCount(
    val name: String,
    val count: Int,
)

data class WatchStatistics(
    val completedCount: Int = 0,
    val startedCount: Int = 0,
    val totalWatchSeconds: Long = 0L,
    val topGenres: List<GenreCount> = emptyList(),
)

data class ProfileStorageInfo(
    val bytes: Long = 0L,
)

data class ProfileOperationError(
    val reason: ProfileFailure,
    val details: String? = null,
)

enum class ProfileFailure {
    CONFIRMATION_REQUIRED,
    INVALID_NICKNAME,
    INVALID_JSON,
    INVALID_FORMAT,
    UNSUPPORTED_SCHEMA_VERSION,
    CHECKSUM_MISMATCH,
    VALIDATION_FAILED,
    NOT_FOUND,
    IO_ERROR,
}

sealed interface ProfileOutcome<out T> {
    data class Success<T>(val value: T) : ProfileOutcome<T>
    data class Failure(val error: ProfileOperationError) : ProfileOutcome<Nothing>
}

fun <T> ProfileOutcome<T>.valueOrNull(): T? = (this as? ProfileOutcome.Success)?.value
