package com.alaka_ala.flora.ui.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.alaka_ala.flora.domain.player.PlayerSourceId

/** Общие параметры запуска плеера: одни и те же extra для телефона и ТВ. */
object PlayerLaunch {
    const val EXTRA_MOVIE_ID = "movieId"
    const val EXTRA_TYPE = "type"
    const val EXTRA_SOURCE = "source"
    const val EXTRA_START_TRANSLATION = "startTranslation"
    const val EXTRA_START_SEASON = "startSeason"
    const val EXTRA_START_EPISODE = "startEpisode"

    fun intent(
        context: Context,
        target: Class<out Activity>,
        source: PlayerSourceId,
        movieId: String,
        type: String?,
        startTranslation: Int = 0,
        startSeason: Int = 0,
        startEpisode: Int = 0,
    ): Intent = Intent(context, target).apply {
        putExtra(EXTRA_MOVIE_ID, movieId)
        putExtra(EXTRA_TYPE, type)
        putExtra(EXTRA_SOURCE, source.name)
        putExtra(EXTRA_START_TRANSLATION, startTranslation)
        putExtra(EXTRA_START_SEASON, startSeason)
        putExtra(EXTRA_START_EPISODE, startEpisode)
    }

    fun sourceOf(intent: Intent): PlayerSourceId =
        intent.getStringExtra(EXTRA_SOURCE)
            ?.let { runCatching { PlayerSourceId.valueOf(it) }.getOrNull() }
            ?: PlayerSourceId.COLLAPSE
}
