package com.alaka_ala.flora.data.network.cdn.hdvb.parser
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.EpisodeData
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.HDVBVideoInfo
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.HdvbResult
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.PlayerConfig
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.SeasonData
import com.alaka_ala.flora.data.network.cdn.hdvb.parser.models.TranslationData
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import org.json.JSONArray
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

class HdvbParser(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    // Внутреннее состояние для хранения токенов сессии
    private var csrfToken: String = ""
    private var currentIframe: String = ""
    private var fileParam: String = ""
    var hrefParam: String = ""
    private var cuidParam: String = ""

    suspend fun fetch(kinopoiskId: String): HdvbResult = withContext(Dispatchers.IO) {
        try {
            val url = "https://apivb.com/api/videos.json?id_kp=$kinopoiskId&token=$apiKey"
            val responseText = executeRequest(url, isPost = false)

            val type = object : TypeToken<List<HDVBVideoInfo>>() {}.type
            val videos: List<HDVBVideoInfo> = gson.fromJson(responseText, type) ?: emptyList()

            if (videos.isEmpty()) return@withContext HdvbResult.Error(R.string.player_error_film_not_found)

            val video = videos.first()
            currentIframe = video.iframeUrl
                ?: return@withContext HdvbResult.Error(R.string.player_error_no_player_link)

            // 1. Получаем конфиг плеера из HTML
            val config = parsePlayerConfig(currentIframe)
                ?: return@withContext HdvbResult.Error(R.string.player_error_player_config)

            updateSession(config)

            // 2. Обрабатываем в зависимости от типа
            when (video.type) {
                "movie" -> {
                    val playlistUrl = getFilmPlaylist()
                    HdvbResult.Film(playlistUrl, video)
                }
                "serial" -> {
                    val seasons = getSerialSeasons()
                    HdvbResult.Serial(seasons, video)
                }
                else -> {
                    HdvbResult.Error(R.string.player_error_unsupported_type)
                }
            }

        } catch (e: Exception) {
            HdvbResult.Error(R.string.player_error_unknown)
        }
    }

    // --- Вспомогательные методы ---

    private suspend fun parsePlayerConfig(iframeUrl: String): PlayerConfig? {
        val html = Jsoup.connect(iframeUrl).headers(getHeaders()).get().html()
        val json = extractJsonFromHtml(html)
        return if (json.isNotEmpty()) gson.fromJson(json, PlayerConfig::class.java) else null
    }

    private fun updateSession(config: PlayerConfig) {
        csrfToken = config.key.orEmpty()
        fileParam = config.file.orEmpty()
        hrefParam = config.href.orEmpty()
        cuidParam = config.cuid.orEmpty()
    }

    private suspend fun getFilmPlaylist(): String {
        val baseUrl = currentIframe.replace("/movie.+".toRegex(), "")
        val path = if (fileParam.startsWith("/playlist/")) fileParam else "/playlist/${fileParam.replace("~", "")}.txt"
        return executeRequest("$baseUrl$path", isPost = true)
    }

    private suspend fun getSerialSeasons(): List<SeasonData> {
        val baseUrl = currentIframe.replace(".com.+".toRegex(), ".com")
        val url = "$baseUrl$fileParam?key=$csrfToken&href=$hrefParam&cuid=$cuidParam"
        val json = executeRequest(url, isPost = false)

        // Парсим сезоны вручную, так как структура там сложная
        return parseSeasonsJson(json)
    }

    private fun parseSeasonsJson(json: String): List<SeasonData> {
        val seasons = mutableListOf<SeasonData>()
        // Обнаружил что на некоторые сериалы перед Json возвращается код ошибки. Необходимо очистить json от лишнего.
        val clearedJson = json.replace("error code: 521\n", "")
        try {
            val array = JSONArray(clearedJson)
            for (i in 0 until array.length()) {
                val sObj = array.getJSONObject(i)
                val episodes = mutableListOf<EpisodeData>()

                val folder = sObj.optJSONArray("folder")
                if (folder != null) {
                    for (j in 0 until folder.length()) {
                        val eObj = folder.getJSONObject(j)
                        val translations = mutableListOf<TranslationData>()

                        val tFolder = eObj.optJSONArray("folder")
                        if (tFolder != null) {
                            for (k in 0 until tFolder.length()) {
                                if (tFolder.get(k) is JSONArray) {
                                    continue
                                }
                                val tObj = tFolder.getJSONObject(k)
                                translations.add(
                                    TranslationData(
                                        title = tObj.optString("title"),
                                        fileToken = tObj.optString("file")
                                    )
                                )
                            }
                        }
                        episodes.add(EpisodeData(title = eObj.optString("title"), translations = translations))
                    }
                }
                seasons.add(SeasonData(title = sObj.optString("title"), episodes = episodes))
            }
        } catch (e: Exception) { e.printStackTrace() }
        return seasons
    }

    private suspend fun executeRequest(url: String, isPost: Boolean): String {
        val builder = Request.Builder().url(url).headers(getHeaders().toOkHttpHeaders())
        if (isPost) builder.post(RequestBody.create(null, byteArrayOf()))

        val call = client.newCall(builder.build())
        return call.execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            response.body?.string() ?: throw IOException("Empty body")
        }
    }

    private fun getHeaders(): Map<String, String> = mapOf(
        "User-Agent" to "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36",
        "Origin" to hrefParam,
        "Referer" to currentIframe,
        "x-csrf-token" to csrfToken,
        "Accept" to "*/*"
        // Остальные заголовки можно добавить по аналогии
    )

    private fun Map<String, String>.toOkHttpHeaders(): Headers {
        val b = Headers.Builder()
        forEach { (k, v) -> b.add(k, v) }
        return b.build()
    }

    private fun extractJsonFromHtml(html: String): String {
        val regex = Regex("""let p2aCon = (\{[\s\S]*?\});|playerConfigs = (.+);""")
        val match = regex.find(html) ?: return ""
        // Возвращаем первую непустую группу
        return match.groupValues[1].ifEmpty { match.groupValues[2] }.trim()
    }

    suspend fun getSerialFileUrl(episodeToken: String): String = withContext(Dispatchers.IO) {
        val url = executeRequest("https://${hrefParam}/playlist/" + episodeToken + ".txt", isPost = false)
        if (url.startsWith("Error:", ignoreCase = true) || url.isBlank()) {
            throw IOException("Не удалось получить ссылку для токена: $episodeToken")
        }
        // сервис отдаёт либо m3u8-ссылку, либо JSON — если JSON, распарсите и достаньте url
        url.trim()
    }


}
