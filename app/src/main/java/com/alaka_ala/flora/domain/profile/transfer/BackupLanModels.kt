package com.alaka_ala.flora.domain.profile.transfer

import com.alaka_ala.flora.domain.profile.model.ProfileExport
import kotlinx.coroutines.flow.StateFlow

/**
 * Ошибки локального обмена. Сетевой слой не знает о Room и профиле: он только
 * передаёт готовый JSON, поэтому те же состояния можно переиспользовать для
 * будущего удалённого транспорта.
 */
enum class BackupTransferFailure {
    NO_NETWORK,
    SERVER_FAILED,
    TIMEOUT,
    CONNECTION_FAILED,
    WRONG_CODE,
    TOO_MANY_ATTEMPTS,
    EXPIRED,
    BUSY,
    UNSUPPORTED_PROTOCOL,
    INVALID_RESPONSE,
    RESPONSE_TOO_LARGE,
    PERMISSION_DENIED,
    INVALID_CODE,
    INVALID_ADDRESS,
    CANCELLED,
    UNKNOWN,
}

data class BackupLanEndpoint(
    val host: String,
    val port: Int,
) {
    /** Адрес в виде, пригодном и для показа пользователю, и для ввода вручную. */
    val display: String
        get() = if (host.contains(':')) "[$host]:$port" else "$host:$port"
}

/** Устройство-отправитель, найденное в локальной сети. */
data class BackupLanSource(
    val id: String,
    val name: String,
    val endpoint: BackupLanEndpoint,
)

data class BackupLanOffer(
    val code: String,
    val addresses: List<BackupLanEndpoint>,
    val expiresAtEpochMs: Long,
    val discoverable: Boolean,
)

sealed interface BackupLanSendState {
    data object Idle : BackupLanSendState
    data object Preparing : BackupLanSendState
    data class Waiting(val offer: BackupLanOffer) : BackupLanSendState
    data object Sending : BackupLanSendState
    data object Delivered : BackupLanSendState
    data class Failed(val reason: BackupTransferFailure) : BackupLanSendState
}

data class BackupLanReceiveState(
    val active: Boolean = false,
    val isDiscovering: Boolean = false,
    val sources: List<BackupLanSource> = emptyList(),
    val receiving: BackupLanSource? = null,
    val failure: BackupTransferFailure? = null,
    val discoveryFailed: Boolean = false,
)

sealed interface BackupTransferResult<out T> {
    data class Success<T>(val value: T) : BackupTransferResult<T>
    data class Failure(val reason: BackupTransferFailure) : BackupTransferResult<Nothing>
}

/**
 * Абстракция локального обмена резервной копией. ViewModel работает только с
 * ней и с [ProfileExport], поэтому удалённый сервер сможет прийти на замену
 * LAN-реализации без переписывания экрана и импорта профиля.
 */
interface BackupLanManager {
    val sendState: StateFlow<BackupLanSendState>
    val receiveState: StateFlow<BackupLanReceiveState>

    fun startSending(export: ProfileExport)

    fun stopSending()

    fun startDiscovery()

    fun stopReceiving()

    /**
     * Скачивает копию, но не меняет базу. Расшифровка, проверка контрольной
     * суммы и импорт остаются в ProfileRepository.
     */
    suspend fun receive(source: BackupLanSource, code: String): BackupTransferResult<String>
}

/** Разбирает адрес, введённый вручную: `192.168.1.5:45678` или `[fe80::1]:45678`. */
fun parseBackupLanEndpoint(raw: String): BackupLanEndpoint? {
    val value = raw.trim()
    if (value.isEmpty() || value.length > 300) return null
    if (value.any(Char::isWhitespace) || value.any { it in "/\\@?#" }) return null

    val host: String
    val portText: String
    if (value.startsWith("[")) {
        val end = value.indexOf(']')
        if (end <= 1 || end + 1 >= value.length || value[end + 1] != ':') return null
        host = value.substring(1, end)
        portText = value.substring(end + 2)
        if (!host.all { it.isLetterOrDigit() || it in ":._-%" }) return null
    } else {
        val colon = value.lastIndexOf(':')
        if (colon <= 0 || value.indexOf(':') != colon) return null
        host = value.substring(0, colon)
        portText = value.substring(colon + 1)
        if (!host.all { it.isLetterOrDigit() || it in ".-" }) return null
    }
    val port = portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    return BackupLanEndpoint(host = host, port = port)
}
