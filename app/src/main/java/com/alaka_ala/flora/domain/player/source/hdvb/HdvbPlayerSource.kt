package com.alaka_ala.flora.domain.player.source.hdvb

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.cdn.hdvb.RetrofitClientHdvb
import com.alaka_ala.flora.domain.player.PlayerDataProvider
import com.alaka_ala.flora.domain.player.PlayerEngine
import com.alaka_ala.flora.domain.player.PlayerSource
import com.alaka_ala.flora.domain.player.PlayerSourceId
import java.util.concurrent.ConcurrentHashMap

/** HDVB: ссылки серий приходят токенами, которые резолвятся перед загрузкой. */
object HdvbPlayerSource : PlayerSource {
    override val id: PlayerSourceId = PlayerSourceId("hdvb")

    override val title: String = "HDVB"

    private val tokenCache = ConcurrentHashMap<String, String>()

    override fun createDataProvider(context: Context): PlayerDataProvider =
        HdvbPlayerDataProvider(
            unknownAudioLabel = context.getString(R.string.player_audio_unknown),
        )

    @OptIn(UnstableApi::class)
    override fun createUpstreamFactory(context: Context): DataSource.Factory =
        HdvbResolvingDataSource.factory(
            upstreamFactory = PlayerEngine.defaultUpstream(context),
            parser = RetrofitClientHdvb.parser,
            cache = tokenCache,
        )
}
