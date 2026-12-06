package com.alaka_ala.flora.domain.model

data class StreamSource(
    val sourceId: String,      // "cdn_a", "cdn_b"
    val sourceName: String,    // "CDN Alpha"
    val quality: String?,      // "1080p"
    val streamUrl: String,     // прямой или для плеера
    val type: StreamType       // HLS, DASH, MP4
)
