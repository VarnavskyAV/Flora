package com.alaka_ala.flora.domain.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.alaka_ala.flora.domain.player.models.MediaStream
import com.alaka_ala.flora.domain.player.models.StreamKind
import com.alaka_ala.flora.domain.player.models.SubtitleTrack

@OptIn(UnstableApi::class)
object PlayerPlaylistBuilder {

    fun item(mediaId: String, stream: MediaStream): MediaItem {
        val mime = if (stream.kind == StreamKind.Hls) {
            MimeTypes.APPLICATION_M3U8
        } else {
            MimeTypes.APPLICATION_MPD
        }
        return MediaItem.Builder()
            .setUri(stream.uri)
            .setMimeType(mime)
            .setMediaId(mediaId)
            .setSubtitleConfigurations(buildSubtitleConfigs(stream.subtitles))
            .build()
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
