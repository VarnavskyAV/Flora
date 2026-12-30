package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.entity.SettingsEntity
import com.alaka_ala.flora.data.profile.local.entity.UserProfileEntity
import com.alaka_ala.flora.data.profile.local.entity.WatchHistoryEntity
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressEntity
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus

internal fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    id = id,
    nickname = nickname,
    avatarUri = avatarUri,
    createdAt = createdAt,
    lastLoginAt = lastLoginAt,
    updatedAt = updatedAt,
    schemaVersion = schemaVersion,
)

internal fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = id,
    nickname = nickname,
    avatarUri = avatarUri,
    createdAt = createdAt,
    lastLoginAt = lastLoginAt,
    updatedAt = updatedAt,
    schemaVersion = schemaVersion,
)

internal fun FavoriteItemEntity.toDomain(): FavoriteItem = FavoriteItem(
    userId = userId,
    filmId = filmId,
    type = type,
    title = title,
    posterUrl = posterUrl,
    addedAt = addedAt,
    isFavorite = isFavorite,
    genres = ProfileJson.decodeGenres(genresJson),
)

internal fun FavoriteItem.toEntity(): FavoriteItemEntity = FavoriteItemEntity(
    userId = userId,
    filmId = filmId,
    type = MediaTypes.normalize(type),
    title = title,
    posterUrl = posterUrl,
    addedAt = addedAt,
    isFavorite = isFavorite,
    genresJson = ProfileJson.encodeGenres(genres),
)

internal fun WatchHistoryEntity.toDomain(): WatchHistory = WatchHistory(
    userId = userId,
    filmId = filmId,
    type = type,
    title = title,
    posterUrl = posterUrl,
    progressSeconds = progressSeconds,
    totalDurationSeconds = totalDurationSeconds,
    lastWatchedAt = lastWatchedAt,
    status = WatchStatus.fromValue(status),
    genres = ProfileJson.decodeGenres(genresJson),
)

internal fun WatchHistory.toEntity(): WatchHistoryEntity = WatchHistoryEntity(
    userId = userId,
    filmId = filmId,
    type = MediaTypes.normalize(type),
    title = title,
    posterUrl = posterUrl,
    progressSeconds = progressSeconds.coerceAtLeast(0L),
    totalDurationSeconds = totalDurationSeconds.coerceAtLeast(0L),
    lastWatchedAt = lastWatchedAt,
    status = status.value,
    genresJson = ProfileJson.encodeGenres(genres),
)

internal fun AppSessionEntity.toDomain(): AppSession = AppSession(
    userId = userId,
    sessionId = sessionId,
    startedAt = startedAt,
    endedAt = endedAt,
    durationSeconds = durationSeconds,
)

internal fun AppSession.toEntity(): AppSessionEntity = AppSessionEntity(
    userId = userId,
    sessionId = sessionId,
    startedAt = startedAt,
    endedAt = endedAt,
    durationSeconds = durationSeconds.coerceAtLeast(0L),
)

internal fun ActivityEventEntity.toDomain(): ActivityEvent = ActivityEvent(
    userId = userId,
    eventId = eventId,
    type = type,
    timestamp = timestamp,
    metadata = ProfileJson.decodeMetadata(metadataJson),
)

internal fun ActivityEvent.toEntity(): ActivityEventEntity = ActivityEventEntity(
    eventId = eventId,
    userId = userId,
    type = type,
    timestamp = timestamp,
    metadataJson = ProfileJson.encodeMetadata(metadata),
)

internal fun SettingsEntity.toDomain(): UserSettings = UserSettings(
    userId = userId,
    theme = theme,
    language = language,
    autoDeleteHistoryDays = autoDeleteHistoryDays,
    updatedAt = updatedAt,
)

internal fun UserSettings.toEntity(): SettingsEntity = SettingsEntity(
    userId = userId,
    theme = theme,
    language = language,
    autoDeleteHistoryDays = autoDeleteHistoryDays,
    updatedAt = updatedAt,
)

internal fun PlaybackProgressEntity.toDomain(): PlaybackProgress = PlaybackProgress(
    movieId = movieId,
    title = title,
    type = type,
    posterUrl = posterUrl,
    sourceId = sourceId,
    sourceTitle = sourceTitle,
    translation = translation,
    translationIndex = translationIndex,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    seasonIndex = seasonIndex,
    episodeIndex = episodeIndex,
    positionMs = positionMs,
    durationMs = durationMs,
    subtitleKey = subtitleKey,
    audioTrackIndex = audioTrackIndex,
    wasPlaying = wasPlaying,
    isFinished = isFinished,
    createdAt = createdAt,
    updatedAt = updatedAt,
)

internal fun PlaybackProgress.toEntity(): PlaybackProgressEntity = PlaybackProgressEntity(
    movieId = movieId,
    title = title,
    type = type,
    posterUrl = posterUrl,
    sourceId = sourceId,
    sourceTitle = sourceTitle,
    translation = translation,
    translationIndex = translationIndex,
    seasonNumber = seasonNumber,
    episodeNumber = episodeNumber,
    seasonIndex = seasonIndex,
    episodeIndex = episodeIndex,
    positionMs = positionMs,
    durationMs = durationMs,
    subtitleKey = subtitleKey,
    audioTrackIndex = audioTrackIndex,
    wasPlaying = wasPlaying,
    isFinished = isFinished,
    createdAt = createdAt,
    updatedAt = updatedAt,
)
