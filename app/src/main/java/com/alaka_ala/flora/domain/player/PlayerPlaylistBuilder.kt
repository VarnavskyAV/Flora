package com.alaka_ala.flora.domain.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.alaka_ala.flora.domain.player.models.*

@OptIn(UnstableApi::class)
object PlayerPlaylistBuilder {

    fun buildFilm(film: PlayerContent.Film): List<MediaItem> = listOf(
        MediaItem.Builder()
            .setUri(film.hls ?: film.dash ?: film.dasha ?: "")
            .setMimeType(if (film.hls != null) MimeTypes.APPLICATION_M3U8 else MimeTypes.APPLICATION_MPD)
            .setMediaId("movie")
            .setSubtitleConfigurations(buildSubtitleConfigs(film.subtitles))
            .build()
    )

    fun buildSerial(serial: PlayerContent.Serial): List<MediaItem> = buildList {
        serial.seasons.forEach { season ->
            if (season.blocked) return@forEach
            season.episodes.forEach { ep ->
                val uri = ep.hls ?: ep.dash ?: ep.dasha ?: return@forEach
                val mime = if (ep.hls != null) MimeTypes.APPLICATION_M3U8 else MimeTypes.APPLICATION_MPD
                add(
                    MediaItem.Builder()
                        .setUri(uri)
                        .setMimeType(mime)
                        .setMediaId("s${season.number}_e${ep.number}")
                        .setSubtitleConfigurations(buildSubtitleConfigs(ep.subtitles))
                        .build()
                )
            }
        }
    }

    private fun buildSubtitleConfigs(subs: List<SubtitleTrack>): List<MediaItem.SubtitleConfiguration> =
        subs.map { sub ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(sub.url))
                .setMimeType(sub.mimeType)
                .setLanguage("und")
                .setLabel(sub.name)
                .build()
        }
}