package com.alaka_ala.flora.data.profile.local.progress

import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.WatchCompletion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Единая точка записи позиции просмотра. В базе хранится один актуальный снимок
 * на фильм/сериал: более новая точка просто заменяет предыдущую.
 */
class PlaybackProgressRepository(
    private val dao: PlaybackProgressDao,
    private val now: () -> Long = System::currentTimeMillis,
    /**
     * Необязательный приёмник сохранённой точки. Приложение передаёт сюда
     * HistoryRepository, чтобы история просмотров и плеер обновлялись вместе.
     */
    private val onSaved: suspend (PlaybackProgress) -> Unit = {},
) {
    fun observeRecent(limit: Int = 10): Flow<List<PlaybackProgress>> =
        dao.observeRecent(limit).map { items -> items.map { it.toDomain() } }

    /**
     * Все технические точки просмотра, включая завершённые. Нужны фоновой
     * синхронизации профиля, чтобы сервер видел то же состояние, что и локальная БД.
     */
    fun observeAll(): Flow<List<PlaybackProgress>> =
        dao.observeAll().map { items -> items.map { it.toDomain() } }

    suspend fun getAll(): List<PlaybackProgress> = dao.getAll().map { it.toDomain() }

    suspend fun get(movieId: String): PlaybackProgress? = dao.getById(movieId)?.toDomain()

    /** Позиция конкретного фильма или сериала; не зависит от того, последний ли он. */
    fun observe(movieId: String): Flow<PlaybackProgress?> =
        dao.observeById(movieId).map { it?.toDomain() }

    suspend fun save(progress: PlaybackProgress) {
        val timestamp = now()
        val current = dao.getById(progress.movieId)
        val saved = progress.copy(
            createdAt = current?.createdAt ?: timestamp,
            updatedAt = timestamp,
            isFinished = WatchCompletion.isCompleted(
                mediaType = progress.type,
                positionMs = progress.positionMs,
                durationMs = progress.durationMs,
                finishedByPlayer = progress.isFinished,
            ),
        )
        dao.upsert(saved.toEntity())
        onSaved(saved)
    }

    suspend fun delete(movieId: String) = dao.delete(movieId)
}

private fun PlaybackProgressEntity.toDomain(): PlaybackProgress = PlaybackProgress(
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

private fun PlaybackProgress.toEntity(): PlaybackProgressEntity = PlaybackProgressEntity(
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
