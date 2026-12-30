package com.alaka_ala.flora.data.profile.local.progress

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "playback_progress")
data class PlaybackProgressEntity(
    @PrimaryKey
    val movieId: String,
    val title: String,
    val type: String,
    val posterUrl: String?,
    val sourceId: String,
    val sourceTitle: String,
    val translation: String?,
    val translationIndex: Int,
    val seasonNumber: Int?,
    val episodeNumber: Int?,
    val seasonIndex: Int,
    val episodeIndex: Int,
    val positionMs: Long,
    val durationMs: Long,
    val subtitleKey: String?,
    val audioTrackIndex: Int?,
    val wasPlaying: Boolean,
    val isFinished: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)
