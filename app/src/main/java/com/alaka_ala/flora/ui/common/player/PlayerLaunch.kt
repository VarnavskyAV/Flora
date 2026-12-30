package com.alaka_ala.flora.ui.common.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.playback.PlaybackResume

/** Общие параметры запуска плеера: одни и те же extra для телефона и ТВ. */
object PlayerLaunch {
    const val EXTRA_MOVIE_ID = "movieId"
    const val EXTRA_TYPE = "type"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_START_TRANSLATION = "startTranslation"
    const val EXTRA_START_SEASON = "startSeason"
    const val EXTRA_START_EPISODE = "startEpisode"
    const val EXTRA_START_POSITION_MS = "startPositionMs"
    const val EXTRA_START_TRANSLATION_NAME = "startTranslationName"
    const val EXTRA_START_SEASON_NUMBER = "startSeasonNumber"
    const val EXTRA_START_EPISODE_NUMBER = "startEpisodeNumber"
    const val EXTRA_START_SUBTITLE = "startSubtitle"
    const val EXTRA_PLAY_WHEN_READY = "playWhenReady"
    const val EXTRA_HAS_RESUME = "hasResume"
    const val EXTRA_RESTORE_PROGRESS = "restoreProgress"
    const val EXTRA_TITLE = "contentTitle"
    const val EXTRA_POSTER_URL = "contentPosterUrl"

    fun intent(
        context: Context,
        target: Class<out Activity>,
        source: PlayerSourceId,
        movieId: String,
        type: String?,
        startTranslation: Int = 0,
        startSeason: Int = 0,
        startEpisode: Int = 0,
        resume: PlaybackResume? = null,
        restoreProgress: Boolean = true,
        title: String? = null,
        posterUrl: String? = null,
    ): Intent = Intent(context, target).apply {
        putExtra(EXTRA_MOVIE_ID, movieId)
        putExtra(EXTRA_TYPE, type)
        putExtra(EXTRA_SOURCE, source.value)
        putExtra(EXTRA_RESTORE_PROGRESS, restoreProgress)
        putExtra(EXTRA_TITLE, title)
        putExtra(EXTRA_POSTER_URL, posterUrl)
        if (resume != null) {
            putExtra(EXTRA_HAS_RESUME, true)
            putExtra(EXTRA_START_TRANSLATION, resume.translationIndex)
            putExtra(EXTRA_START_SEASON, resume.seasonIndex)
            putExtra(EXTRA_START_EPISODE, resume.episodeIndex)
            putExtra(EXTRA_START_POSITION_MS, resume.positionMs)
            putExtra(EXTRA_START_TRANSLATION_NAME, resume.translation)
            putExtra(EXTRA_START_SEASON_NUMBER, resume.seasonNumber)
            putExtra(EXTRA_START_EPISODE_NUMBER, resume.episodeNumber)
            putExtra(EXTRA_START_SUBTITLE, resume.subtitleKey)
            putExtra(EXTRA_PLAY_WHEN_READY, resume.playWhenReady)
        } else {
            putExtra(EXTRA_START_TRANSLATION, startTranslation)
            putExtra(EXTRA_START_SEASON, startSeason)
            putExtra(EXTRA_START_EPISODE, startEpisode)
        }
    }

    fun sourceOf(intent: Intent): PlayerSourceId =
        intent.getStringExtra(EXTRA_SOURCE)
            ?.let(::PlayerSourceId)
            ?.takeIf { PlayerSourceRegistry.find(it) != null }
            ?: PlayerSourceRegistry.default.id

    /**
     * Явно переданная точка продолжения. null означает, что плееру разрешено
     * самому посмотреть последний сохранённый снимок по id фильма/сериала.
     */
    fun resumeOf(intent: Intent): PlaybackResume? {
        if (!intent.getBooleanExtra(EXTRA_HAS_RESUME, false)) return null
        return PlaybackResume(
            positionMs = intent.getLongExtra(EXTRA_START_POSITION_MS, 0L),
            translation = intent.getStringExtra(EXTRA_START_TRANSLATION_NAME),
            translationIndex = intent.getIntExtra(EXTRA_START_TRANSLATION, 0),
            seasonNumber = intent.intOrNull(EXTRA_START_SEASON_NUMBER),
            episodeNumber = intent.intOrNull(EXTRA_START_EPISODE_NUMBER),
            seasonIndex = intent.getIntExtra(EXTRA_START_SEASON, 0),
            episodeIndex = intent.getIntExtra(EXTRA_START_EPISODE, 0),
            subtitleKey = intent.getStringExtra(EXTRA_START_SUBTITLE),
            playWhenReady = intent.getBooleanExtra(EXTRA_PLAY_WHEN_READY, true),
        )
    }

    fun shouldRestoreProgress(intent: Intent): Boolean =
        intent.getBooleanExtra(EXTRA_RESTORE_PROGRESS, true)

    private fun Intent.intOrNull(key: String): Int? =
        if (hasExtra(key)) getIntExtra(key, 0) else null
}
