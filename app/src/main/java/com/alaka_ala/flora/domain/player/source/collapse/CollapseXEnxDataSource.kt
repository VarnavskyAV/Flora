package com.alaka_ala.flora.domain.player.source.collapse

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.IOException
import java.util.Base64
import kotlin.math.roundToLong

/**
 * Штатный веб-плеер Collapse пропускает запросы манифестов и сегментов
 * через зашифрованный путь CDN `/x-en-x/<base64>`. Без этого CDN после
 * первых 10 медиазапросов сессии начинает отдавать короткие неполноценные
 * ответы (AV1-DASH вставал примерно на 50-й секунде).
 *
 * Здесь повторяется преобразование из `cdn.js`: в base64 от
 * `час/путь?параметры` подставляется перемешанный алфавит, а результат
 * добавляется к тому же хосту. Сеть и заголовки остаются прежними.
 */
@OptIn(UnstableApi::class)
class CollapseXEnxDataSourceFactory(
    private val upstream: DataSource.Factory,
) : DataSource.Factory {
    override fun createDataSource(): DataSource = CollapseXEnxDataSource(upstream.createDataSource())
}

@OptIn(UnstableApi::class)
private class CollapseXEnxDataSource(
    private val upstream: DataSource,
) : DataSource {
    private var originalPlaylistUri: Uri? = null

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        originalPlaylistUri = dataSpec.uri.takeIf { CollapseXEnxUrl.isPlaylist(it) }
        return upstream.open(dataSpec.withUri(CollapseXEnxUrl.rewrite(dataSpec.uri)))
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return upstream.read(buffer, offset, length)
    }

    /**
     * HLS-парсер разрешает относительные ссылки сегментов от URI плейлиста.
     * Если отдать ему зашифрованный `/x-en-x/...`, получится ссылка вида
     * `/x-en-x/seg-1-v1.ts` (CDN отвечает 507). Поэтому для манифестов
     * возвращаем исходный URL, как это делает JS-обёртка сайта.
     */
    override fun getUri(): Uri? = originalPlaylistUri ?: upstream.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    @Throws(IOException::class)
    override fun close() {
        upstream.close()
    }
}

internal object CollapseXEnxUrl {
    private const val PREFIX = "/x-en-x/"

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
    private const val SHUFFLED = "DlChEXitLONYRkFjAsnBbymWzSHMqKPgQZpvwerofJTVdIuUcxaG"

    private val MEDIA_PATH = Regex("\\.(ts|m3u8|webm|mpd)$", RegexOption.IGNORE_CASE)
    private val PLAYLIST_PATH = Regex("\\.(m3u8|mpd)$", RegexOption.IGNORE_CASE)

    fun isPlaylist(uri: Uri): Boolean =
        uri.encodedPath?.let(PLAYLIST_PATH::containsMatchIn) == true

    fun rewrite(uri: Uri, nowMs: Long = System.currentTimeMillis()): Uri {
        if (uri.scheme != "http" && uri.scheme != "https") return uri
        val path = uri.encodedPath ?: return uri
        if (path.startsWith(PREFIX) || !MEDIA_PATH.containsMatchIn(path)) return uri

        // В JS: Math.round((Date.now() + g) / 1000 / 60 / 60). Unix-время
        // положительное, поэтому roundToLong даёт то же значение.
        val hour = (nowMs / 3_600_000.0).roundToLong()
        val raw = buildString {
            append(hour)
            append('/')
            append(path)
            uri.encodedQuery?.let {
                append('?')
                append(it)
            }
        }
        val encoded = Base64.getEncoder()
            .encodeToString(raw.toByteArray(Charsets.UTF_8))
            .map { char ->
                val index = ALPHABET.indexOf(char)
                if (index >= 0) SHUFFLED[index] else char
            }
            .joinToString("")

        return uri.buildUpon()
            .encodedPath(PREFIX + encoded)
            .encodedQuery(null)
            .fragment(null)
            .build()
    }
}
