package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.WatchCompletion
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.repository.HistoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepositoryImpl(
    private val store: ProfileStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: ProfileLog = AndroidProfileLog,
) : HistoryRepository {

    private val userId = LOCAL_USER_ID

    override fun observeHistory(): Flow<List<WatchHistory>> =
        store.watchHistoryDao.observeAll(userId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun get(filmId: Int, type: String): WatchHistory? =
        store.watchHistoryDao.get(userId, filmId, MediaTypes.normalize(type))?.toDomain()

    override suspend fun saveProgress(entry: WatchHistory) {
        require(entry.filmId > 0) { "filmId must be positive" }
        val normalized = entry.copy(
            userId = userId,
            type = MediaTypes.normalize(entry.type),
            title = entry.title.trim().take(500),
            posterUrl = entry.posterUrl?.trim()?.takeIf { it.isNotEmpty() },
            progressSeconds = entry.progressSeconds.coerceAtLeast(0L),
            totalDurationSeconds = entry.totalDurationSeconds.coerceAtLeast(0L),
            lastWatchedAt = if (entry.lastWatchedAt > 0L) entry.lastWatchedAt else now(),
            genres = entry.genres.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20),
        )
        store.watchHistoryDao.upsert(normalized.toEntity())
    }

    override suspend fun recordPlayback(progress: PlaybackProgress) {
        val filmId = progress.movieId.toIntOrNull()?.takeIf { it > 0 } ?: return
        val type = MediaTypes.normalize(progress.type)
        val existing = store.watchHistoryDao.get(userId, filmId, type)
        val entry = WatchHistory(
            userId = userId,
            filmId = filmId,
            type = type,
            title = progress.title.ifBlank { existing?.title.orEmpty() }.trim().take(500),
            posterUrl = progress.posterUrl?.takeIf { it.isNotBlank() } ?: existing?.posterUrl,
            progressSeconds = progress.positionMs.coerceAtLeast(0L) / 1_000L,
            totalDurationSeconds = progress.durationMs.coerceAtLeast(0L) / 1_000L,
            lastWatchedAt = now(),
            status = if (
                WatchCompletion.isCompleted(
                    mediaType = progress.type,
                    positionMs = progress.positionMs,
                    durationMs = progress.durationMs,
                    finishedByPlayer = progress.isFinished,
                )
            ) {
                WatchStatus.COMPLETED
            } else {
                WatchStatus.STARTED
            },
            genres = ProfileJson.decodeGenres(existing?.genresJson),
        )
        store.watchHistoryDao.upsert(entry.toEntity())
    }

    override suspend fun clearFilm(filmId: Int, type: String?) {
        if (type == null) {
            store.watchHistoryDao.deleteAllTypes(userId, filmId)
        } else {
            store.watchHistoryDao.delete(userId, filmId, MediaTypes.normalize(type))
        }
        store.playbackProgressDao.delete(filmId.toString())
        log.action("history_item_cleared")
    }

    override suspend fun clearAll() {
        store.watchHistoryDao.deleteAll(userId)
        store.playbackProgressDao.clearAll()
        log.action("history_cleared")
    }
}
