package com.alaka_ala.flora.data.profile.network.lan

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * Минимальный HTTP/1.1-конверт для одноразовой передачи JSON внутри домашней
 * сети. Он намеренно не обрабатывает тела запросов, chunked-кодирование и
 * keep-alive: и отправитель, и получатель — Flora, соединение всегда одно.
 * После стабилизации формата удалённый сервер сможет принять тот же payload.
 */
internal object LanBackupProtocol {
    const val SERVICE_TYPE = "_flora-backup._tcp."
    const val BACKUP_PATH = "/v1/backup"
    const val PROTOCOL_VERSION = "1"
    const val HEADER_CODE = "X-Flora-Code"
    const val HEADER_PROTOCOL = "X-Flora-Protocol"
    const val CODE_LENGTH = 6
    const val CODE_TTL_MS = 5 * 60 * 1000L
    const val MAX_HEADER_BYTES = 8 * 1024
    const val MAX_AUTH_FAILURES = 5
    const val MAX_RESPONSE_BYTES = 20_000_000
    const val ACCEPT_POLL_MS = 750
    private const val MAX_URL_LENGTH = 1024
    private const val MAX_HEADER_COUNT = 32

    class BadRequest(val status: Int) : Exception()

    data class Request(
        val method: String,
        val path: String,
        val headers: Map<String, String>,
    )

    fun readRequest(input: InputStream): Request {
        val head = ByteArrayOutputStream()
        while (true) {
            val byte = input.read()
            if (byte == -1) throw BadRequest(400)
            head.write(byte)
            if (head.size() > MAX_HEADER_BYTES) throw BadRequest(431)
            if (endsWithHeaderTerminator(head)) break
        }
        val lines = head.toByteArray().toString(StandardCharsets.ISO_8859_1).split("\r\n")
        val requestLine = lines.firstOrNull()?.split(' ') ?: throw BadRequest(400)
        if (requestLine.size != 3) throw BadRequest(400)
        val method = requestLine[0]
        val path = requestLine[1]
        val version = requestLine[2]
        if (method.isEmpty() || method.length > 16 || method.any { !it.isTokenChar() }) {
            throw BadRequest(400)
        }
        if (path.length > MAX_URL_LENGTH || !path.startsWith('/') || path.contains(' ')) {
            throw BadRequest(400)
        }
        if (version != "HTTP/1.1" && version != "HTTP/1.0") throw BadRequest(400)

        val headers = LinkedHashMap<String, String>()
        for (line in lines.drop(1)) {
            if (line.isEmpty()) break
            if (headers.size >= MAX_HEADER_COUNT) throw BadRequest(431)
            val colon = line.indexOf(':')
            if (colon <= 0) throw BadRequest(400)
            val name = line.substring(0, colon).trim().lowercase()
            if (name.isEmpty() || name.any { !it.isTokenChar() }) throw BadRequest(400)
            val value = line.substring(colon + 1).trim()
            if (value.length > 1024) throw BadRequest(431)
            if (headers.put(name, value) != null) throw BadRequest(400)
        }
        return Request(method = method, path = path, headers = headers)
    }

    fun response(
        status: Int,
        reason: String,
        body: ByteArray? = null,
        json: Boolean = false,
    ): ByteArray {
        val head = buildString {
            append("HTTP/1.1 ")
            append(status)
            append(' ')
            append(reason)
            append("\r\n")
            append("Connection: close\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append(HEADER_PROTOCOL)
            append(": ")
            append(PROTOCOL_VERSION)
            append("\r\n")
            if (json) append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ")
            append(body?.size ?: 0)
            append("\r\n\r\n")
        }
        val output = ByteArrayOutputStream(head.length + (body?.size ?: 0))
        output.write(head.toByteArray(StandardCharsets.ISO_8859_1))
        if (body != null) output.write(body)
        return output.toByteArray()
    }

    fun codeMatches(expected: String, received: String?): Boolean {
        val left = expected.toByteArray(StandardCharsets.UTF_8)
        val right = (received ?: "").toByteArray(StandardCharsets.UTF_8)
        return MessageDigest.isEqual(left, right)
    }

    fun isValidCode(code: String): Boolean =
        code.length == CODE_LENGTH && code.all { it in '0'..'9' }

    private fun endsWithHeaderTerminator(bytes: ByteArrayOutputStream): Boolean {
        if (bytes.size() < 4) return false
        val data = bytes.toByteArray()
        val last = data.size - 4
        return data[last] == '\r'.code.toByte() &&
            data[last + 1] == '\n'.code.toByte() &&
            data[last + 2] == '\r'.code.toByte() &&
            data[last + 3] == '\n'.code.toByte()
    }

    private fun Char.isTokenChar(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9' ||
            this in "!#$%&'*+-.^_`|~"
}
