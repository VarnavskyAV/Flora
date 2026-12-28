package com.alaka_ala.flora.domain.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import com.alaka_ala.flora.data.network.cdn.hdvb.RetrofitClientHdvb
import com.alaka_ala.flora.domain.player.source.hdvb.HdvbResolvingDataSource

/**
 * Сборка плеера под конкретный источник. Телефон и ТВ получают готовый [PlayerEngine]
 * одним вызовом и не знают про токены, заголовки и прочие особенности CDN.
 */
@OptIn(UnstableApi::class)
object PlayerEngineFactory {

    fun create(context: Context, source: PlayerSourceId): PlayerEngine =
        PlayerEngine(context, upstream(context, source))

    fun upstream(context: Context, source: PlayerSourceId): DataSource.Factory = when (source) {
        PlayerSourceId.COLLAPSE -> collapseUpstream(context)
        PlayerSourceId.HDVB -> HdvbResolvingDataSource.factory(
            PlayerEngine.defaultUpstream(context),
            RetrofitClientHdvb.parser,
        )
    }

    private fun collapseUpstream(context: Context): DataSource.Factory {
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
        return DefaultDataSource.Factory(context, http)
    }
}
