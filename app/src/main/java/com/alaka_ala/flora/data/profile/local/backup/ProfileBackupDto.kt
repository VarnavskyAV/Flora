package com.alaka_ala.flora.data.profile.local.backup

import androidx.annotation.Keep
import com.google.gson.annotations.SerializedName

/*
 * DTO формата экспорта. Все поля nullable намеренно: файл приходит извне,
 * поэтому сначала проверяется контрольная сумма и схема, и только потом DTO
 * превращается в доменные модели. @Keep и @SerializedName защищают имена от R8.
 */

@Keep
internal data class ProfileBackupData(
    @SerializedName("profile") val profile: BackupProfile? = null,
    @SerializedName("favorites") val favorites: List<BackupFavorite>? = null,
    @SerializedName("watchHistory") val watchHistory: List<BackupHistory>? = null,
    @SerializedName("sessions") val sessions: List<BackupSession>? = null,
    @SerializedName("activityEvents") val activityEvents: List<BackupEvent>? = null,
    @SerializedName("settings") val settings: BackupSettings? = null,
    @SerializedName("resumePoints") val resumePoints: List<BackupResumePoint>? = null,
    @SerializedName("searchHistory") val searchHistory: List<BackupSearchQuery>? = null,
    @SerializedName("appearance") val appearance: BackupAppearance? = null,
    @SerializedName("onboarding") val onboarding: BackupOnboarding? = null,
    @SerializedName("updatePreferences") val updatePreferences: BackupUpdatePreferences? = null,
)

@Keep
internal data class BackupProfile(
    @SerializedName("id") val id: String? = null,
    @SerializedName("nickname") val nickname: String? = null,
    @SerializedName("avatarUri") val avatarUri: String? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("lastLoginAt") val lastLoginAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
    @SerializedName("schemaVersion") val schemaVersion: Int? = null,
)

@Keep
internal data class BackupFavorite(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("filmId") val filmId: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("addedAt") val addedAt: Long? = null,
    @SerializedName("isFavorite") val isFavorite: Boolean? = null,
    @SerializedName("genres") val genres: List<String>? = null,
)

@Keep
internal data class BackupHistory(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("filmId") val filmId: Int? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("progressSeconds") val progressSeconds: Long? = null,
    @SerializedName("totalDurationSeconds") val totalDurationSeconds: Long? = null,
    @SerializedName("lastWatchedAt") val lastWatchedAt: Long? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("genres") val genres: List<String>? = null,
)

@Keep
internal data class BackupSession(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("sessionId") val sessionId: String? = null,
    @SerializedName("startedAt") val startedAt: Long? = null,
    @SerializedName("endedAt") val endedAt: Long? = null,
    @SerializedName("durationSeconds") val durationSeconds: Long? = null,
)

@Keep
internal data class BackupEvent(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("eventId") val eventId: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("timestamp") val timestamp: Long? = null,
    @SerializedName("metadata") val metadata: Map<String, String>? = null,
)

@Keep
internal data class BackupSettings(
    @SerializedName("userId") val userId: String? = null,
    @SerializedName("theme") val theme: String? = null,
    @SerializedName("language") val language: String? = null,
    @SerializedName("autoDeleteHistoryDays") val autoDeleteHistoryDays: Int? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
)

@Keep
internal data class BackupResumePoint(
    @SerializedName("movieId") val movieId: String? = null,
    @SerializedName("title") val title: String? = null,
    @SerializedName("type") val type: String? = null,
    @SerializedName("posterUrl") val posterUrl: String? = null,
    @SerializedName("sourceId") val sourceId: String? = null,
    @SerializedName("sourceTitle") val sourceTitle: String? = null,
    @SerializedName("translation") val translation: String? = null,
    @SerializedName("translationIndex") val translationIndex: Int? = null,
    @SerializedName("seasonNumber") val seasonNumber: Int? = null,
    @SerializedName("episodeNumber") val episodeNumber: Int? = null,
    @SerializedName("seasonIndex") val seasonIndex: Int? = null,
    @SerializedName("episodeIndex") val episodeIndex: Int? = null,
    @SerializedName("positionMs") val positionMs: Long? = null,
    @SerializedName("durationMs") val durationMs: Long? = null,
    @SerializedName("subtitleKey") val subtitleKey: String? = null,
    @SerializedName("audioTrackIndex") val audioTrackIndex: Int? = null,
    @SerializedName("wasPlaying") val wasPlaying: Boolean? = null,
    @SerializedName("isFinished") val isFinished: Boolean? = null,
    @SerializedName("createdAt") val createdAt: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
)

@Keep
internal data class BackupSearchQuery(
    @SerializedName("query") val query: String? = null,
    @SerializedName("lastUsedAt") val lastUsedAt: Long? = null,
)

@Keep
internal data class BackupAppearance(
    @SerializedName("themeMode") val themeMode: String? = null,
    @SerializedName("primaryArgb") val primaryArgb: Long? = null,
    @SerializedName("secondaryArgb") val secondaryArgb: Long? = null,
    @SerializedName("backgroundArgb") val backgroundArgb: Long? = null,
    @SerializedName("navSameAsBackground") val navSameAsBackground: Boolean? = null,
    @SerializedName("playerControlStyle") val playerControlStyle: String? = null,
    @SerializedName("playerFocusArgb") val playerFocusArgb: Long? = null,
    @SerializedName("playerSelectedArgb") val playerSelectedArgb: Long? = null,
    @SerializedName("playerInactiveArgb") val playerInactiveArgb: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
)

@Keep
internal data class BackupOnboarding(
    @SerializedName("permissionsOnboardingShown") val permissionsOnboardingShown: Boolean? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
)

@Keep
internal data class BackupUpdatePreferences(
    @SerializedName("dismissedVersionCode") val dismissedVersionCode: Long? = null,
    @SerializedName("updatedAt") val updatedAt: Long? = null,
)
