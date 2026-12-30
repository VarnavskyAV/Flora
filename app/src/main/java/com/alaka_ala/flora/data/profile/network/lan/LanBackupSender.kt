package com.alaka_ala.flora.data.profile.network.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.transfer.BackupLanEndpoint
import com.alaka_ala.flora.domain.profile.transfer.BackupLanOffer
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSendState
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferFailure
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Одноразовый получатель резервной копии на устройстве-отправителе.
 *
 * Сервер слушает эфемерный порт, анонсируется в mDNS и отдаёт снимок только
 * после предъявления одноразового кода. После первой успешной выдачи порт
 * закрывается. Если mDNS недоступен (гостевой Wi-Fi, изоляция клиентов),
 * сервер продолжает работать, а код и адрес можно ввести на получателе вручную.
 */
internal class LanBackupSender(
    context: Context,
    private val nsdManager: NsdManager,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val random = SecureRandom()
    private val advertisedName = buildAdvertisedName()
    private val multicastLock = LanBackupMulticastLock(appContext)

    private val _state = MutableStateFlow<BackupLanSendState>(BackupLanSendState.Idle)
    val state: StateFlow<BackupLanSendState> = _state.asStateFlow()

    @Volatile
    private var current: Session? = null
    private var nextId = 0L

    fun start(export: ProfileExport) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { start(export) }
            return
        }
        stopInternal(reset = false)

        val network = LanBackupNetwork(appContext)
        val hosts = network.localIpv4Hosts()
        if (!network.hasLanTransport() || hosts.isEmpty()) {
            _state.value = BackupLanSendState.Failed(BackupTransferFailure.NO_NETWORK)
            return
        }
        val payload = export.json.toByteArray(StandardCharsets.UTF_8)
        if (payload.size > LanBackupProtocol.MAX_RESPONSE_BYTES) {
            _state.value = BackupLanSendState.Failed(BackupTransferFailure.RESPONSE_TOO_LARGE)
            return
        }

        val nowEpoch = System.currentTimeMillis()
        val session = Session(
            id = ++nextId,
            code = generateCode(),
            payload = payload,
            hosts = hosts,
            expiresAtElapsedMs = clock() + LanBackupProtocol.CODE_TTL_MS,
            expiresAtEpochMs = nowEpoch + LanBackupProtocol.CODE_TTL_MS,
        )
        current = session
        _state.value = BackupLanSendState.Preparing
        session.watchdog = scope.launch {
            val remaining = session.expiresAtElapsedMs - clock()
            if (remaining > 0L) delay(remaining)
            mainHandler.post { fail(session, BackupTransferFailure.TIMEOUT) }
        }

        scope.launch {
            try {
                val socket = ServerSocket()
                try {
                    socket.reuseAddress = true
                    socket.bind(InetSocketAddress(0))
                } catch (t: Throwable) {
                    runCatching { socket.close() }
                    throw t
                }
                if (current !== session) {
                    runCatching { socket.close() }
                    return@launch
                }
                session.socket = socket
                session.port = socket.localPort
                mainHandler.post {
                    if (current !== session) {
                        runCatching { socket.close() }
                        return@post
                    }
                    registerNsd(session)
                    publishWaiting(session)
                }
                acceptLoop(session, socket)
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                mainHandler.post { fail(session, BackupTransferFailure.SERVER_FAILED) }
            }
        }
    }

    fun stop() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stop() }
            return
        }
        stopInternal(reset = true)
    }

    private fun stopInternal(reset: Boolean) {
        val session = current
        if (session != null) {
            session.finished.set(true)
            session.watchdog?.cancel()
            stopNsd(session)
            runCatching { session.socket?.close() }
            runCatching { session.activeClient?.close() }
        }
        current = null
        if (reset) _state.value = BackupLanSendState.Idle
    }

    private fun acceptLoop(session: Session, server: ServerSocket) {
        server.soTimeout = LanBackupProtocol.ACCEPT_POLL_MS
        while (current === session && !session.finished.get()) {
            if (clock() >= session.expiresAtElapsedMs) {
                mainHandler.post { fail(session, BackupTransferFailure.TIMEOUT) }
                return
            }
            val client = try {
                server.accept()
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: IOException) {
                return
            }
            if (current !== session || session.finished.get()) {
                runCatching { client.close() }
                return
            }
            session.activeClient = client
            try {
                handleClient(session, client)
            } finally {
                if (session.activeClient === client) session.activeClient = null
            }
        }
    }

    private fun handleClient(session: Session, clientSocket: java.net.Socket) {
        var announcedSending = false
        try {
            clientSocket.use { client ->
                client.soTimeout = CLIENT_READ_TIMEOUT_MS
                val output = client.getOutputStream()
                val request = try {
                    LanBackupProtocol.readRequest(client.getInputStream())
                } catch (bad: LanBackupProtocol.BadRequest) {
                    runCatching { writeResponse(output, errorResponse(bad.status)) }
                    return
                }
                if (clock() >= session.expiresAtElapsedMs) {
                    runCatching { writeResponse(output, errorResponse(410)) }
                    mainHandler.post { fail(session, BackupTransferFailure.TIMEOUT) }
                    return
                }
                if (request.method != "GET") {
                    runCatching { writeResponse(output, errorResponse(405)) }
                    return
                }
                if (request.path != LanBackupProtocol.BACKUP_PATH) {
                    runCatching { writeResponse(output, errorResponse(404)) }
                    return
                }

                val receivedCode = request.headers[CODE_HEADER_LOWER]
                if (!LanBackupProtocol.codeMatches(session.code, receivedCode)) {
                    val failures = session.authFailures.incrementAndGet()
                    if (failures >= LanBackupProtocol.MAX_AUTH_FAILURES) {
                        runCatching { writeResponse(output, errorResponse(429)) }
                        mainHandler.post { fail(session, BackupTransferFailure.TOO_MANY_ATTEMPTS) }
                    } else {
                        runCatching { writeResponse(output, errorResponse(401)) }
                    }
                    return
                }
                if (session.delivered.get()) {
                    runCatching { writeResponse(output, errorResponse(410)) }
                    return
                }

                announcedSending = true
                _state.value = BackupLanSendState.Sending
                writeResponse(
                    output,
                    LanBackupProtocol.response(
                        status = 200,
                        reason = "OK",
                        body = session.payload,
                        json = true,
                    ),
                )
                if (session.delivered.compareAndSet(false, true)) {
                    mainHandler.post {
                        if (current === session) {
                            session.finished.set(true)
                            session.watchdog?.cancel()
                            stopNsd(session)
                            runCatching { session.socket?.close() }
                            runCatching { session.activeClient?.close() }
                            _state.value = BackupLanSendState.Delivered
                        }
                    }
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            if (announcedSending && !session.delivered.get()) {
                mainHandler.post {
                    if (current === session && !session.finished.get()) {
                        _state.value = waitingState(session)
                    }
                }
            }
        }
    }

    private fun fail(session: Session, reason: BackupTransferFailure) {
        if (current !== session) return
        // Успешная выдача уже зафиксирована: cleanup выполнит обработчик
        // передачи, а сторожевой таймер не должен превратить её в ошибку.
        if (session.delivered.get()) return
        session.finished.set(true)
        session.watchdog?.cancel()
        stopNsd(session)
        runCatching { session.socket?.close() }
        runCatching { session.activeClient?.close() }
        if (_state.value !is BackupLanSendState.Delivered) {
            _state.value = BackupLanSendState.Failed(reason)
        }
    }

    private fun registerNsd(session: Session) {
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {
                mainHandler.post {
                    if (current !== session || !session.nsdRequested) {
                        // Регистрация завершилась уже после отмены/закрытия сессии.
                        runCatching { nsdManager.unregisterService(this) }
                        return@post
                    }
                    session.nsdRegistered = true
                    publishWaiting(session)
                }
            }

            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                mainHandler.post {
                    if (current === session) {
                        session.nsdRequested = false
                        session.nsdRegistered = false
                        multicastLock.release()
                    }
                }
            }

            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit

            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        session.listener = listener
        session.nsdRequested = true
        val info = NsdServiceInfo().apply {
            serviceName = advertisedName
            serviceType = LanBackupProtocol.SERVICE_TYPE
            port = session.port
        }
        try {
            multicastLock.acquire()
            nsdManager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        } catch (_: Throwable) {
            // Без mDNS обмен всё ещё возможен по адресу и коду.
            session.nsdRequested = false
            session.nsdRegistered = false
            multicastLock.release()
        }
    }

    private fun stopNsd(session: Session) {
        val listener = session.listener ?: return
        if (!session.nsdRequested) return
        session.nsdRequested = false
        session.nsdRegistered = false
        // Если регистрация ещё в процессе, колбэк onServiceRegistered сам
        // снимет объявление. Ошибку unregister намеренно игнорируем.
        runCatching { nsdManager.unregisterService(listener) }
        multicastLock.release()
    }

    private fun publishWaiting(session: Session) {
        if (current !== session || session.finished.get() || session.port == 0) return
        if (_state.value is BackupLanSendState.Sending ||
            _state.value is BackupLanSendState.Delivered ||
            _state.value is BackupLanSendState.Failed
        ) {
            return
        }
        _state.value = waitingState(session)
    }

    private fun waitingState(session: Session): BackupLanSendState.Waiting =
        BackupLanSendState.Waiting(
            BackupLanOffer(
                code = session.code,
                addresses = session.hosts.map { host ->
                    BackupLanEndpoint(host = host, port = session.port)
                },
                expiresAtEpochMs = session.expiresAtEpochMs,
                discoverable = session.nsdRegistered,
            )
        )

    private fun writeResponse(output: OutputStream, bytes: ByteArray) {
        output.write(bytes)
        output.flush()
    }

    private fun errorResponse(status: Int): ByteArray =
        LanBackupProtocol.response(status, reasonPhrase(status))

    private fun reasonPhrase(status: Int): String = when (status) {
        400 -> "Bad Request"
        401 -> "Unauthorized"
        404 -> "Not Found"
        405 -> "Method Not Allowed"
        410 -> "Gone"
        429 -> "Too Many Requests"
        431 -> "Request Header Fields Too Large"
        else -> "Error"
    }

    private fun generateCode(): String =
        String.format(Locale.US, "%06d", random.nextInt(1_000_000))

    private fun buildAdvertisedName(): String {
        val model = Build.MODEL.orEmpty()
            .filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in " ._-" }
            .trim()
            .take(30)
        return "Flora - " + model.ifEmpty { "Android" }
    }

    private class Session(
        val id: Long,
        val code: String,
        val payload: ByteArray,
        val hosts: List<String>,
        val expiresAtElapsedMs: Long,
        val expiresAtEpochMs: Long,
    ) {
        @Volatile
        var socket: ServerSocket? = null

        @Volatile
        var port: Int = 0

        @Volatile
        var activeClient: java.net.Socket? = null

        @Volatile
        var watchdog: Job? = null

        val finished = AtomicBoolean(false)
        val delivered = AtomicBoolean(false)
        val authFailures = AtomicInteger(0)
        var nsdRequested = false
        var nsdRegistered = false
        var listener: NsdManager.RegistrationListener? = null
    }

    private companion object {
        const val CLIENT_READ_TIMEOUT_MS = 5_000
        val CODE_HEADER_LOWER = LanBackupProtocol.HEADER_CODE.lowercase(Locale.US)
    }
}
