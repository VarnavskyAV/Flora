package com.alaka_ala.flora.data.account.flora

import com.alaka_ala.flora.domain.account.AppearanceMirror
import com.alaka_ala.flora.domain.account.EventMirror
import com.alaka_ala.flora.domain.account.FavoriteMirror
import com.alaka_ala.flora.domain.account.FloraProfileRemote
import com.alaka_ala.flora.domain.account.HistoryMirror
import com.alaka_ala.flora.domain.account.ResumeMirror
import com.alaka_ala.flora.domain.account.SettingsMirror
import com.alaka_ala.flora.domain.account.SessionMirror
import com.alaka_ala.floralib.FloraApi
import com.alaka_ala.floralib.FloraActivityEvent
import com.alaka_ala.floralib.FloraSessionInput
import java.time.Instant

/**
 * Единственное место, где операции синхронизации превращаются в вызовы FloraLib.
 * Локальные статусы и значения адаптируются к контракту Flora API.
 */
class FloraApiProfileRemote(
    private val api: FloraApi,
) : FloraProfileRemote {

    override suspend fun ping() {
        api.auth.me()
    }

    override suspend fun clearFavorites() {
        api.favorites.list().forEach { favorite ->
            favorite.filmId?.toIntId()?.let { api.favorites.remove(it) }
        }
    }

    override suspend fun upsertFavorite(value: FavoriteMirror) {
        // На сервере create — это upsert по (userId, filmId), поэтому одна
        // операция одинаково хорошо создаёт и обновляет запись.
        api.favorites.create(
            filmId = value.filmId,
            title = value.title.take(500),
            posterUrl = value.posterUrl?.take(2048)?.takeIf { it.isNotBlank() },
            type = value.type,
            addedAt = iso(value.addedAt),
            isFavorite = true,
        )
    }

    override suspend fun removeFavorite(filmId: Int) {
        api.favorites.remove(filmId)
    }

    override suspend fun clearHistory() {
        api.watchHistory.list().forEach { item ->
            item.filmId?.toIntId()?.let { api.watchHistory.remove(it) }
        }
    }

    override suspend fun upsertHistory(value: HistoryMirror) {
        api.watchHistory.create(
            filmId = value.filmId,
            title = value.title.take(500),
            posterUrl = value.posterUrl?.take(2048)?.takeIf { it.isNotBlank() },
            progressSeconds = value.progressSeconds.clampInt(),
            totalDurationSeconds = value.totalDurationSeconds.clampInt(),
            status = remoteWatchStatus(value.status),
            type = value.type,
            lastWatchedAt = iso(value.lastWatchedAt),
        )
    }

    override suspend fun removeHistory(filmId: Int) {
        api.watchHistory.remove(filmId)
    }

    override suspend fun clearResumes() {
        api.resumePoints.list().forEach { point ->
            point.id?.let { api.resumePoints.remove(it) }
        }
    }

    override suspend fun upsertResume(value: ResumeMirror) {
        val seasonIndex = value.seasonIndex.coerceIn(0, 10_000)
        val episodeIndex = value.episodeIndex.coerceIn(0, 100_000)
        // create на сервере — upsert по (movieId, seasonIndex, episodeIndex).
        api.resumePoints.create(
            movieId = value.movieId,
            title = value.title.take(500),
            seasonIndex = seasonIndex,
            episodeIndex = episodeIndex,
            positionMs = value.positionMs.clampInt(),
            durationMs = value.durationMs.clampInt(),
            translation = value.translation?.take(128),
            isFinished = value.isFinished,
            wasPlaying = value.wasPlaying,
            updatedAt = iso(value.updatedAt),
        )
        // Локально хранится одна точка на фильм. Убираем с сервера прежние
        // серии/сезоны этого же фильма, чтобы сервер отражал локальное состояние.
        api.resumePoints.list().forEach { point ->
            val sameMovie = point.movieId == value.movieId.toLong()
            val sameEpisode = (point.seasonIndex ?: 0) == seasonIndex &&
                (point.episodeIndex ?: 0) == episodeIndex
            if (sameMovie && !sameEpisode) {
                point.id?.let { api.resumePoints.remove(it) }
            }
        }
    }

    override suspend fun removeResume(movieId: Int) {
        api.resumePoints.list().forEach { point ->
            if (point.movieId == movieId.toLong()) {
                point.id?.let { api.resumePoints.remove(it) }
            }
        }
    }

    override suspend fun updateSettings(value: SettingsMirror) {
        api.settings.patch(
            language = value.language,
            theme = value.theme,
        )
    }

    override suspend fun updateAppearance(value: AppearanceMirror) {
        api.appearance.put(
            themeMode = value.themeMode,
            colors = value.colors,
        )
    }

    override suspend fun sendEvents(events: List<EventMirror>) {
        if (events.isEmpty()) return
        api.events.batch(
            events = events.map { event ->
                FloraActivityEvent(
                    eventId = event.eventId.take(128),
                    type = event.type.trim().take(64).ifBlank { "event" },
                    timestamp = iso(event.timestamp),
                    metadata = event.metadata,
                )
            },
        )
    }

    override suspend fun sendSessions(sessions: List<SessionMirror>) {
        if (sessions.isEmpty()) return
        val payload = sessions.mapNotNull { session ->
            val startedAt = iso(session.startedAt) ?: return@mapNotNull null
            FloraSessionInput(
                sessionId = session.sessionId.take(128),
                startedAt = startedAt,
                endedAt = session.endedAt?.let(::iso),
                durationSeconds = session.durationSeconds
                    .coerceIn(0L, MAX_SESSION_DURATION_SECONDS)
                    .toInt(),
            )
        }
        if (payload.isNotEmpty()) api.sessions.upsert(payload)
    }

    private fun remoteWatchStatus(localStatus: String): String =
        if (localStatus.trim().lowercase() == "completed") "completed" else "watching"

    private fun Long.clampInt(): Int =
        coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    private fun Long.toIntId(): Int? =
        takeIf { it in 1L..Int.MAX_VALUE.toLong() }?.toInt()

    private fun iso(epochMillis: Long): String? =
        if (epochMillis > 0L) Instant.ofEpochMilli(epochMillis).toString() else null

    private companion object {
        const val MAX_SESSION_DURATION_SECONDS = 31L * 24L * 60L * 60L
    }
}
