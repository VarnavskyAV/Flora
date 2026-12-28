package com.alaka_ala.flora.ui.phone.screens.player.strategy.hdvb

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.HdvbParser
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

@UnstableApi
class HdvbResolvingDataSource(
    private val upstream: DataSource,
    private val parser: HdvbParser,
    private val cache: ConcurrentHashMap<String, String> = ConcurrentHashMap(),
) : DataSource {

    private var delegate: DataSource? = null

    override fun open(dataSpec: DataSpec): Long {
        val rawUri = dataSpec.uri.toString()
        val realUrl = if (rawUri.startsWith(TOKEN_SCHEME)) {
            resolveToken(rawUri)
        } else {
            rawUri // обычный http/https (например, для фильмов)
        }

        val newSpec = dataSpec.withUri(Uri.parse(realUrl))
        val ds = upstream
        delegate = ds
        return ds.open(newSpec)
    }

    private fun resolveToken(rawUri: String): String {
        val token = rawUri.removePrefix(TOKEN_SCHEME)
        cache[token]?.let { return it }

        // ExoPlayer вызывает open() на своём loader-потоке, не на main.
        // runBlocking тут допустим — это стандартная практика для resolving DataSource.
        val url = runBlocking {
            try {
                parser.getSerialFileUrl(token)
            } catch (e: Exception) {
                throw IOException("Resolve failed for token=$token", e)
            }
        }
        cache[token] = url
        return url
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        delegate?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT

    override fun getUri(): Uri? = delegate?.uri

    override fun close() {
        delegate?.close()
        delegate = null
    }

    override fun addTransferListener(transferListener: TransferListener) {
        // listener должен попасть в настоящий upstream DataSource.
        // Прокидываем в фабрику — см. ниже.
    }

    companion object {
        const val TOKEN_SCHEME = "hdvb-token://"

        fun factory(
            upstreamFactory: DataSource.Factory,
            parser: HdvbParser,
            cache: ConcurrentHashMap<String, String> = ConcurrentHashMap(),
        ): DataSource.Factory = DataSource.Factory {
            HdvbResolvingDataSource(upstreamFactory.createDataSource(), parser, cache)
        }
    }
}