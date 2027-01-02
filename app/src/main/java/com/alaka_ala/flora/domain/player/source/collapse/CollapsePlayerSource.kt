package com.alaka_ala.flora.domain.player.source.collapse

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.PlayerSource
import com.alaka_ala.flora.domain.player.PlayerSourceId

/**
 * Collapse: свои заголовки для запросов к CDN и штатный путь `/x-en-x/`
 * для манифестов и сегментов (без него CDN режет выдачу после 10 запросов).
 */
object CollapsePlayerSource : PlayerSource {
    override val id: PlayerSourceId = PlayerSourceId("collapse")

    override val title: String = "Collapse"

    override val supportsManualVideoQuality: Boolean = true

    override fun createDataProvider(context: Context): PlayerDataProvider =
        CollapsePlayerDataProvider(
            preferredStream = CollapsePlaybackPreferences(context).getPreferredStream(),
            originalAudioLabel = context.getString(R.string.player_audio_original),
        )

    @OptIn(UnstableApi::class)
    override fun createUpstreamFactory(context: Context): DataSource.Factory {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent(
                "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 " +
                        "(KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"
            )
            .setDefaultRequestProperties(
                mapOf(
                    "Referer" to "https://api1625847679.tobaco.ws/",
                    "Origin" to "https://api1625847679.tobaco.ws",
                    "Cookie" to "_uid=e1a13e52-7a50-4885-b94f-28886a3eba55",
                )
            )
            .setAllowCrossProtocolRedirects(true)
        return CollapseXEnxDataSourceFactory(DefaultDataSource.Factory(context, http))
    }
}
