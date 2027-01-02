package com.alaka_ala.flora.data.network.cdn.collapse.common

import com.alaka_ala.flora.data.network.cdn.collapse.models.CollapseResultParsingHtml
import com.alaka_ala.flora.data.network.cdn.collapse.models.HtmlResponse
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.StringReader
import java.util.regex.Pattern


private fun downloadHtml(iframeUrl: String): HtmlResponse {
    val client = OkHttpClient()
    val request = Request.Builder()
        .url(iframeUrl)
        .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36")
        .addHeader("Referer", "https://api1625847679.tobaco.ws/")
        .addHeader("Origin", "https://api1625847679.tobaco.ws")
        .build()
    val response = client.newCall(request).execute()

    val resp = HtmlResponse(
        response.code,
        response.body?.string() ?: "",
        response.message,
        response.isSuccessful,
        response.request.url.toString()
    )

    return resp
}
private val gson = Gson()

private val streamTokenRegex = Regex("""var\s+lok\s*=\s*1\s*,\s*([A-Za-z0-9_]+)\s*=\s*"([^"]+)"""")


/**
 * JS-плеер добавляет к URL потоков случайный параметр страницы:
 * `var lok = 1, <name> = "<value>";`. Имя параметра генерируется заново
 * для каждой страницы, поэтому его нужно переносить из HTML, а не хардкодить.
 */
private fun extractStreamToken(html: String): Pair<String, String>? {
    val match = streamTokenRegex.find(html) ?: return null
    val name = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return null
    val value = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() } ?: return null
    return name to value
}


/**
 * Строгая проверка, что строка — валидный JSON (RFC 8259).
 * Ключевое: isLenient = false — иначе Gson пропустит некавычные ключи,
 * одинарные кавычки, NaN, undefined и т.п., и проверка станет бессмысленной.
 */
private fun isValidJson(json: String): Boolean {
    return try {
        val reader = JsonReader(StringReader(json))
        reader.isLenient = false
        JsonParser.parseReader(reader)
        if (reader.peek() != JsonToken.END_DOCUMENT) return false
        true
    } catch (e: Exception) {
        false
    }
}



/**
 * Вырезает литерал объекта `propName: { ... }` из JS-кода с учётом
 * вложенных скобок и строк. Возвращает подстроку "как есть" —
 * это JS-литерал, а не JSON (ключи могут быть без кавычек).
 */
private fun extractObject(text: String, propName: String): String? {
    val p = Pattern.compile("\\b" + Pattern.quote(propName) + "\\s*:\\s*\\{")
    val m = p.matcher(text)
    if (!m.find()) return null

    val start = text.indexOf('{', m.start())
    var depth = 0
    var inStr = false
    var esc = false
    var q = 0.toChar()

    for (i in start..<text.length) {
        val c = text.get(i)
        if (inStr) {
            if (esc) esc = false
            else if (c == '\\') esc = true
            else if (c == q) inStr = false
            continue
        }
        if (c == '"' || c == '\'') {
            inStr = true
            q = c
            continue
        }
        if (c == '{') depth++
        else if (c == '}') {
            if (--depth == 0) return text.substring(start, i + 1)
        }
    }
    return null
}



/**
 * Закавычивает ключи-идентификаторы вне строк: `dash:` -> `"dash":`.
 * Не трогает содержимое строк (URL, названия дорожек), числа,
 * true/false/null и уже закавыченные ключи.
 */
private fun quoteUnquotedKeys(jsObject: String): String {
    val sb = StringBuilder(jsObject.length + 64)
    var i = 0
    var inStr = false
    var esc = false
    var q = 0.toChar()

    while (i < jsObject.length) {
        val c = jsObject[i]

        if (inStr) {
            sb.append(c)
            if (esc) esc = false
            else if (c == '\\') esc = true
            else if (c == q) inStr = false
            i++
            continue
        }

        if (c == '"' || c == '\'') {
            inStr = true; q = c; sb.append(c); i++
            continue
        }

        if (Character.isLetter(c) || c == '_' || c == '$') {
            val idStart = i
            while (i < jsObject.length &&
                (Character.isLetterOrDigit(jsObject[i]) || jsObject[i] == '_' || jsObject[i] == '$')
            ) i++
            val ident = jsObject.substring(idStart, i)

            // смотрим вперёд: пропускаем пробелы, ожидаем ':'
            var j = i
            while (j < jsObject.length && jsObject[j].isWhitespace()) j++
            if (j < jsObject.length && jsObject[j] == ':') {
                sb.append('"').append(ident).append('"')
            } else {
                sb.append(ident)
            }
            continue
        }

        sb.append(c)
        i++
    }
    return sb.toString()
}



/**
 * Парсит JSON из JS-литерала и возвращает типизированный объект CollapseResultParsingHtml.
 * Для сериала (isSerial = true) берётся объект `playlist`, для фильма — `source`.
 *
 * Бросает [IllegalStateException], если объект не найден или не парсится.
 */
suspend fun parserJsonFromHtml(
    iframeUrl: String,
    isSerial: Boolean
): CollapseResultParsingHtml {
    val htmlResponse = downloadHtml(iframeUrl).html
    val propName = if (isSerial) "playlist" else "source"

    val rawSource = extractObject(htmlResponse, propName)
        ?: error("В HTML не найден объект '$propName' для $iframeUrl")

    val json = if (isValidJson(rawSource)) {
        JsonParser.parseString(rawSource).asJsonObject
    } else {
        val normalized = quoteUnquotedKeys(rawSource)
        try {
            JsonParser.parseString(normalized).asJsonObject
        } catch (e: Exception) {
            error("Не удалось распарсить JS-литерал '$propName' как JSON: ${e.message}")
        }
    }

    val token = extractStreamToken(htmlResponse)
    if (token != null) {
        // Gson создаёт объект в обход конструктора и не проверяет non-null
        // поля. Поэтому токен кладём в сам JSON, а не через copy().
        json.addProperty("tokenName", token.first)
        json.addProperty("tokenValue", token.second)
    }
    return gson.fromJson(json, CollapseResultParsingHtml::class.java)
}
