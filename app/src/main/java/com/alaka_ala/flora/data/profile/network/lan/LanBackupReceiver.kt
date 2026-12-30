package com.alaka_ala.flora.data.profile.network.lan

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.transfer.BackupLanEndpoint
import com.alaka_ala.flora.domain.profile.transfer.BackupLanReceiveState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSource
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferFailure
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferResult
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Поиск отправителей через mDNS и загрузка JSON по HTTP.
 *
 * NsdManager требует вызовов с main-thread, поэтому весь жизненный цикл
 * обнаружения сериализован через [mainHandler]. Сетевой запрос выполняется в
 * OkHttp на Dispatchers.IO и может быть отменён вместе с корутиной.
 */
internal class LanBackupReceiver(
    context: Context,
    private val nsdManager: NsdManager,
    private val httpClient: OkHttpClient = createHttpClient(),
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val multicastLock = LanBackupMulticastLock(appContext)

    private val _state = MutableStateFlow(BackupLanReceiveState())
    val state: StateFlow<BackupLanReceiveState> = _state.asStateFlow()

    private var generation = 0L
    private var receiveGeneration = 0L
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var discoveryRequested = false
    private val discoveredNames = LinkedHashSet<String>()
    private val resolved = LinkedHashMap<String, BackupLanSource>()
    private val resolveQueue = ArrayDeque<NsdServiceInfo>()
    private var resolvingName: String? = null

    @Volatile
    private var activeCall: Call? = null

    fun startDiscovery() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { startDiscovery() }
            return
        }
        stopDiscoveryInternal()
        discoveredNames.clear()
        resolved.clear()
        resolveQueue.clear()
        resolvingName = null

        val token = ++generation
        _state.value = BackupLanReceiveState(active = true, isDiscovering = true)
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                mainHandler.post {
                    if (token == generation && discoveryRequested) {
                        _state.value = _state.value.copy(
                            active = true,
                            isDiscovering = true,
                            discoveryFailed = false,
                        )
                    }
                }
            }

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                mainHandler.post {
                    if (token != generation || !discoveryRequested) return@post
                    val name = serviceInfo.serviceName ?: return@post
                    if (!discoveredNames.add(name)) return@post
                    resolveQueue.removeAll { it.serviceName == name }
                    resolveQueue.addLast(serviceInfo)
                    resolveNext(token)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                mainHandler.post {
                    if (token != generation || !discoveryRequested) return@post
                    val name = serviceInfo.serviceName ?: return@post
                    discoveredNames.remove(name)
                    resolved.remove(name)
                    resolveQueue.removeAll { it.serviceName == name }
                    publishSources()
                }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                mainHandler.post {
                    if (token == generation && !discoveryRequested) {
                        _state.value = _state.value.copy(isDiscovering = false)
                    }
                }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                mainHandler.post {
                    if (token != generation) return@post
                    discoveryRequested = false
                    discoveryListener = null
                    resolveQueue.clear()
                    resolvingName = null
                    generation++
                    multicastLock.release()
                    _state.value = _state.value.copy(
                        active = true,
                        isDiscovering = false,
                        sources = emptyList(),
                        discoveryFailed = true,
                    )
                }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                mainHandler.post {
                    if (token == generation) {
                        _state.value = _state.value.copy(isDiscovering = false)
                    }
                }
            }
        }
        discoveryListener = listener
        discoveryRequested = true
        try {
            multicastLock.acquire()
            nsdManager.discoverServices(
                LanBackupProtocol.SERVICE_TYPE,
                NsdManager.PROTOCOL_DNS_SD,
                listener,
            )
        } catch (_: Throwable) {
            discoveryRequested = false
            discoveryListener = null
            multicastLock.release()
            _state.value = _state.value.copy(
                active = true,
                isDiscovering = false,
                discoveryFailed = true,
            )
        }
    }

    fun stopReceiving() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { stopReceiving() }
            return
        }
        receiveGeneration++
        activeCall?.cancel()
        activeCall = null
        stopDiscoveryInternal()
        discoveryRequested = false
        discoveryListener = null
        discoveredNames.clear()
        resolved.clear()
        resolveQueue.clear()
        resolvingName = null
        _state.value = BackupLanReceiveState()
    }

    suspend fun receive(source: BackupLanSource, code: String): BackupTransferResult<String> {
        val normalizedCode = code.trim()
        if (!LanBackupProtocol.isValidCode(normalizedCode)) {
            return BackupTransferResult.Failure(BackupTransferFailure.INVALID_CODE)
        }
        if (!_state.value.active) {
            return BackupTransferResult.Failure(BackupTransferFailure.CANCELLED)
        }

        // На время загрузки поиск не нужен; диалог и активная сессия остаются.
        receiveGeneration++
        val token = receiveGeneration
        activeCall?.cancel()
        activeCall = null
        stopDiscoveryInternal()
        _state.value = _state.value.copy(
            isDiscovering = false,
            receiving = source,
            failure = null,
        )

        val url = "http://${source.endpoint.display}${LanBackupProtocol.BACKUP_PATH}"
            .toHttpUrlOrNull()
            ?: return finishReceive(
                token = token,
                source = source,
                result = BackupTransferResult.Failure(BackupTransferFailure.INVALID_ADDRESS),
            )
        val request = Request.Builder()
            .url(url)
            .get()
            .header(LanBackupProtocol.HEADER_CODE, normalizedCode)
            .header(LanBackupProtocol.HEADER_PROTOCOL, LanBackupProtocol.PROTOCOL_VERSION)
            .header("Accept", "application/json")
            .header("Connection", "close")
            .build()
        val call = httpClient.newCall(request)
        activeCall = call
        val job = currentCoroutineContext().job
        val cancellationHandle = job.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        val result = try {
            withContext(Dispatchers.IO) { executeAndRead(call) }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            BackupTransferResult.Failure(BackupTransferFailure.UNKNOWN)
        } finally {
            cancellationHandle.dispose()
            if (activeCall === call) activeCall = null
        }
        return finishReceive(token, source, result)
    }

    private fun finishReceive(
        token: Long,
        source: BackupLanSource,
        result: BackupTransferResult<String>,
    ): BackupTransferResult<String> {
        if (token != receiveGeneration || !_state.value.active) {
            return BackupTransferResult.Failure(BackupTransferFailure.CANCELLED)
        }
        _state.value = when (result) {
            is BackupTransferResult.Success -> _state.value.copy(
                receiving = null,
                failure = null,
            )

            is BackupTransferResult.Failure -> _state.value.copy(
                receiving = null,
                failure = result.reason,
            )
        }
        return result
    }

    // resolveService и InetAddress из NsdServiceInfo доступны на всех API от 28;
    // более новые callback-API (34+) не заменяют эту ветку для старых устройств.
    @Suppress("DEPRECATION")
    private fun resolveNext(token: Long) {
        if (token != generation || !discoveryRequested) return
        if (resolvingName != null || resolveQueue.isEmpty()) return
        val info = resolveQueue.removeFirst()
        val name = info.serviceName ?: run {
            resolveNext(token)
            return
        }
        resolvingName = name
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                mainHandler.post {
                    if (token != generation) return@post
                    if (resolvingName == name) resolvingName = null
                    resolveNext(token)
                }
            }

            @Suppress("DEPRECATION")
            override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                mainHandler.post {
                    if (token != generation) return@post
                    if (resolvingName == name) resolvingName = null
                    val host = runCatching { serviceInfo.host?.hostAddress }.getOrNull()
                    val port = serviceInfo.port
                    if (
                        !host.isNullOrBlank() &&
                        port in 1..65535 &&
                        name in discoveredNames
                    ) {
                        resolved[name] = BackupLanSource(
                            id = name,
                            name = name,
                            endpoint = BackupLanEndpoint(host = host, port = port),
                        )
                        publishSources()
                    }
                    resolveNext(token)
                }
            }
        }
        try {
            nsdManager.resolveService(info, listener)
        } catch (_: Throwable) {
            resolvingName = null
            resolveNext(token)
        }
    }

    private fun publishSources() {
        _state.value = _state.value.copy(
            sources = resolved.values.sortedBy { it.name.lowercase(Locale.getDefault()) },
        )
    }

    private fun stopDiscoveryInternal() {
        generation++
        val listener = discoveryListener
        discoveryRequested = false
        discoveryListener = null
        resolveQueue.clear()
        resolvingName = null
        if (listener != null) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
        multicastLock.release()
    }

    private fun executeAndRead(call: Call): BackupTransferResult<String> {
        return try {
            call.execute().use { response ->
                readResponse(response)
            }
        } catch (_: SocketTimeoutException) {
            BackupTransferResult.Failure(BackupTransferFailure.TIMEOUT)
        } catch (_: SecurityException) {
            BackupTransferResult.Failure(BackupTransferFailure.PERMISSION_DENIED)
        } catch (_: IllegalArgumentException) {
            BackupTransferResult.Failure(BackupTransferFailure.INVALID_ADDRESS)
        } catch (_: IOException) {
            BackupTransferResult.Failure(BackupTransferFailure.CONNECTION_FAILED)
        } catch (_: Throwable) {
            BackupTransferResult.Failure(BackupTransferFailure.UNKNOWN)
        }
    }

    private fun readResponse(response: Response): BackupTransferResult<String> {
        if (!response.isSuccessful) {
            val failure = when (response.code) {
                401 -> BackupTransferFailure.WRONG_CODE
                410 -> BackupTransferFailure.EXPIRED
                429 -> BackupTransferFailure.TOO_MANY_ATTEMPTS
                503 -> BackupTransferFailure.BUSY
                505 -> BackupTransferFailure.UNSUPPORTED_PROTOCOL
                else -> BackupTransferFailure.UNKNOWN
            }
            return BackupTransferResult.Failure(failure)
        }
        if (response.header(LanBackupProtocol.HEADER_PROTOCOL) != LanBackupProtocol.PROTOCOL_VERSION) {
            return BackupTransferResult.Failure(BackupTransferFailure.UNSUPPORTED_PROTOCOL)
        }
        val contentType = response.header("Content-Type").orEmpty()
        if (!contentType.startsWith("application/json", ignoreCase = true)) {
            return BackupTransferResult.Failure(BackupTransferFailure.INVALID_RESPONSE)
        }
        val body = response.body ?: return BackupTransferResult.Failure(
            BackupTransferFailure.INVALID_RESPONSE
        )
        if (body.contentLength() > LanBackupProtocol.MAX_RESPONSE_BYTES) {
            return BackupTransferResult.Failure(BackupTransferFailure.RESPONSE_TOO_LARGE)
        }
        val bytes = try {
            body.byteStream().use { input ->
                readLimited(input, LanBackupProtocol.MAX_RESPONSE_BYTES.toLong())
            }
        } catch (_: IOException) {
            return BackupTransferResult.Failure(BackupTransferFailure.CONNECTION_FAILED)
        } ?: return BackupTransferResult.Failure(BackupTransferFailure.RESPONSE_TOO_LARGE)
        if (bytes.isEmpty()) {
            return BackupTransferResult.Failure(BackupTransferFailure.INVALID_RESPONSE)
        }
        val json = String(bytes, StandardCharsets.UTF_8)
        if (json.length > ProfileRules.MAX_BACKUP_CHARS) {
            return BackupTransferResult.Failure(BackupTransferFailure.RESPONSE_TOO_LARGE)
        }
        return BackupTransferResult.Success(json)
    }

    private fun readLimited(input: InputStream, limit: Long): ByteArray? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > limit) return null
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private companion object {
        fun createHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(5, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(false)
            .followRedirects(false)
            .followSslRedirects(false)
            .cache(null)
            .build()
    }
}
