package com.alaka_ala.flora.ui.common

import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import java.util.Locale

/** Подпись точки просмотра для компактных кнопок «Продолжить». */
fun PlaybackProgress.episodeLabel(): String = buildList {
    seasonNumber?.let { add("Сезон $it") }
    episodeNumber?.let { add("серия $it") }
}.joinToString(" · ")

/** Время просмотра: «12:34» или «1:02:34» для длинных фильмов. */
fun formatPlaybackTime(positionMs: Long): String {
    val totalSeconds = positionMs.coerceAtLeast(0L) / 1_000L
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, seconds)
    }
}

/** Общая строка «сезон/серия · время» для карточек на главной. */
fun PlaybackProgress.resumeLabel(): String {
    val episode = episodeLabel()
    val time = formatPlaybackTime(positionMs)
    return if (episode.isBlank()) time else "$episode · $time"
}
