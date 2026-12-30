package com.alaka_ala.flora.data.network.update

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import com.alaka_ala.flora.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * Сетевой и файловый слой обновлений.
 *
 * Источник — output-metadata.json из релизной папки репозитория. Рядом с ним
 * лежит APK, имя которого указано в метаданных. APK скачивается во внутреннюю
 * память приложения с поддержкой докачки, после чего проверяется подпись,
 * имя пакета и версия. Только после этого файл можно отдать системному
 * установщику.
 */
class UpdateRepository(context: Context) {

    private val appContext = context.applicationContext

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .build()

    suspend fun installedVersion(): InstalledVersionInfo = withContext(Dispatchers.IO) {
        readInstalledVersion()
    }

    suspend fun checkForUpdates(): UpdateCheckResult = withContext(Dispatchers.IO) {
        val metadata = parseReleaseMetadata(fetchMetadata())
        val installed = readInstalledVersion()
        if (metadata.versionCode > installed.versionCode) {
            UpdateCheckResult.UpdateAvailable(
                UpdateInfo(
                    versionCode = metadata.versionCode,
                    versionName = metadata.versionName,
                    downloadUrl = RELEASES_BASE_URL + metadata.fileName,
                )
            )
        } else {
            UpdateCheckResult.UpToDate
        }
    }

    /**
     * Скачивает APK. Если рядом уже лежит корректный файл этой версии, он
     * возвращается сразу. Незавершённая загрузка продолжается с места
     * остановки (HTTP Range), если сервер это поддерживает.
     */
    suspend fun downloadUpdate(
        info: UpdateInfo,
        onProgress: (DownloadProgress) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        updatesDir().mkdirs()
        findReadyApk(info)?.let { return@withContext it }
        cleanupDownloads(keepVersionCode = info.versionCode)

        val target = apkFile(info.versionCode)
        val part = File(target.parentFile, target.name + PART_SUFFIX)
        var finished = false
        var attempt = 0

        while (!finished && attempt < MAX_DOWNLOAD_ATTEMPTS) {
            attempt++
            val existingBytes = if (part.isFile) part.length() else 0L

            val request = Request.Builder()
                .url(info.downloadUrl)
                .header("User-Agent", USER_AGENT)
                .apply {
                    if (existingBytes > 0L) header("Range", "bytes=$existingBytes-")
                }
                .build()
            val call = client.newCall(request)
            val job = currentCoroutineContext()[Job]
            val cancellationHandle = job?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }

            try {
                call.execute().use { response ->
                    // Range не подошёл (например, файл на сервере изменился) —
                    // начинаем загрузку с нуля.
                    if (response.code == HTTP_RANGE_NOT_SATISFIABLE && existingBytes > 0L) {
                        part.delete()
                        return@use
                    }
                    if (!response.isSuccessful && response.code != HTTP_PARTIAL_CONTENT) {
                        throw UpdateException(
                            "Сервер обновлений ответил ошибкой ${response.code}. Попробуйте позже."
                        )
                    }
                    val body = response.body
                        ?: throw UpdateException("Сервер не прислал файл обновления. Попробуйте позже.")

                    val appending = response.code == HTTP_PARTIAL_CONTENT && existingBytes > 0L
                    val responseLength = body.contentLength().takeIf { it >= 0L }
                    if (!appending) {
                        part.delete()
                    }
                    val startBytes = if (appending) existingBytes else 0L
                    val totalBytes = when {
                        responseLength == null -> null
                        appending -> existingBytes + responseLength
                        else -> responseLength
                    }

                    var downloadedBytes = startBytes
                    onProgress(DownloadProgress(downloadedBytes, totalBytes))
                    var lastProgressAt = SystemClock.elapsedRealtime()

                    FileOutputStream(part, appending).use { output ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                job?.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloadedBytes += read

                                val now = SystemClock.elapsedRealtime()
                                if (now - lastProgressAt >= PROGRESS_UPDATE_INTERVAL_MS) {
                                    lastProgressAt = now
                                    onProgress(DownloadProgress(downloadedBytes, totalBytes))
                                }
                            }
                        }
                        output.flush()
                    }

                    val received = downloadedBytes - startBytes
                    if (responseLength != null && received != responseLength) {
                        throw UpdateException(
                            "Загрузка прервалась. Проверьте интернет и попробуйте ещё раз."
                        )
                    }

                    onProgress(DownloadProgress(downloadedBytes, totalBytes))

                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                    finished = true
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                throw e
            } catch (e: IOException) {
                // Отмена корутины также приводит к IOException из-за call.cancel().
                job?.ensureActive()
                throw UpdateException(networkErrorMessage(e))
            } finally {
                cancellationHandle?.dispose()
            }
        }

        if (!finished) {
            throw UpdateException("Не удалось скачать обновление. Попробуйте позже.")
        }

        when (val validation = validateApk(target, minVersionCode = info.versionCode)) {
            is ApkValidation.Valid -> target
            is ApkValidation.Invalid -> {
                target.delete()
                throw UpdateException(validation.message)
            }
        }
    }

    /** Уже скачанный и проверенный APK для этой версии, если он есть. */
    fun findReadyApk(info: UpdateInfo): File? {
        val file = apkFile(info.versionCode)
        if (!file.isFile) return null
        return when (val validation = validateApk(file, minVersionCode = info.versionCode)) {
            is ApkValidation.Valid -> file
            is ApkValidation.Invalid -> {
                file.delete()
                null
            }
        }
    }

    /**
     * Проверяет, что файл является обновлением именно этого приложения:
     * совпадают package name, подпись и версия выше установленной.
     */
    fun validateApk(file: File, minVersionCode: Long? = null): ApkValidation {
        if (!file.isFile || file.length() <= 0L) {
            return ApkValidation.Invalid("Файл обновления не найден. Скачайте его заново.")
        }
        val packageManager = appContext.packageManager
        val archive = try {
            packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (e: Exception) {
            null
        } ?: return ApkValidation.Invalid("Не удалось проверить скачанный файл. Скачайте его заново.")

        if (archive.packageName != appContext.packageName) {
            return ApkValidation.Invalid("Скачанный файл принадлежит другому приложению.")
        }

        val archiveVersionCode = archive.longVersionCode
        val installedVersionCode = readInstalledVersion().versionCode
        if (archiveVersionCode <= installedVersionCode) {
            return ApkValidation.Invalid("Скачанный файл не содержит более новой версии.")
        }
        if (minVersionCode != null && archiveVersionCode < minVersionCode) {
            return ApkValidation.Invalid("Скачанный файл устарел. Скачайте обновление заново.")
        }

        val installedDigests = installedSignatureDigests(packageManager)
        val archiveDigests = archiveSignatureDigests(packageManager, file, archive)
        if (installedDigests.isEmpty() || archiveDigests.isEmpty() || installedDigests != archiveDigests) {
            return ApkValidation.Invalid(
                "Подпись скачанного файла не совпадает с установленным приложением. " +
                    "Скачайте обновление с официальной страницы проекта."
            )
        }

        return ApkValidation.Valid
    }

    /** Удаляет старые загрузки, оставляя при необходимости файлы одной версии. */
    suspend fun cleanupDownloads(keepVersionCode: Long? = null) = withContext(Dispatchers.IO) {
        val dir = updatesDir()
        if (!dir.isDirectory) return@withContext
        val keepName = keepVersionCode?.let { "flora-$it.apk" }
        dir.listFiles()?.forEach { file ->
            if (!file.isFile) return@forEach
            val keep = keepName != null &&
                (file.name == keepName || file.name == keepName + PART_SUFFIX)
            if (!keep) file.delete()
        }
    }

    fun apkFile(versionCode: Long): File = File(updatesDir(), "flora-$versionCode.apk")

    fun canInstallPackages(): Boolean = appContext.packageManager.canRequestPackageInstalls()

    /** Открывает системные настройки «Установка неизвестных приложений». */
    fun openInstallPermissionSettings(): Boolean {
        val direct = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { appContext.startActivity(direct) }.isSuccess) return true

        // На части ТВ-приставок экран для конкретного приложения отсутствует.
        val fallback = Intent(Settings.ACTION_SECURITY_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { appContext.startActivity(fallback) }.isSuccess
    }

    /** Передаёт проверенный APK системному установщику через FileProvider. */
    fun installApk(file: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME_TYPE)
            clipData = ClipData.newRawUri("Flora update", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        appContext.startActivity(intent)
    }

    private fun updatesDir(): File = File(appContext.filesDir, UPDATES_DIR_NAME)

    private fun readInstalledVersion(): InstalledVersionInfo {
        val packageManager = appContext.packageManager
        return try {
            val info = packageManager.getPackageInfo(appContext.packageName, 0)
            InstalledVersionInfo(
                versionCode = info.longVersionCode,
                versionName = info.versionName?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME,
            )
        } catch (e: PackageManager.NameNotFoundException) {
            InstalledVersionInfo(BuildConfig.VERSION_CODE.toLong(), BuildConfig.VERSION_NAME)
        }
    }

    private fun fetchMetadata(): JSONObject {
        val request = Request.Builder()
            .url(METADATA_URL)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw UpdateException(
                        "Не удалось проверить обновления: сервер ответил ошибкой ${response.code}."
                    )
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) {
                    throw UpdateException("Сервер обновлений не прислал данные. Попробуйте позже.")
                }
                return JSONObject(body)
            }
        } catch (e: JSONException) {
            throw UpdateException("Не удалось прочитать данные об обновлении. Попробуйте позже.")
        } catch (e: IOException) {
            throw UpdateException(networkErrorMessage(e))
        }
    }

    private fun parseReleaseMetadata(json: JSONObject): ParsedRelease {
        val applicationId = json.optString("applicationId").trim()
        if (applicationId.isNotEmpty() && applicationId != appContext.packageName) {
            throw UpdateException("Обновление предназначено для другого приложения.")
        }

        val artifactType = json.optJSONObject("artifactType")?.optString("type").orEmpty().trim()
        if (artifactType.isNotEmpty() && !artifactType.equals("APK", ignoreCase = true)) {
            throw UpdateException("В источнике обновлений нет APK-файла.")
        }

        val elements = json.optJSONArray("elements")
        if (elements != null) {
            for (index in 0 until elements.length()) {
                val element = elements.optJSONObject(index) ?: continue
                val versionCode = element.optLong("versionCode", 0L)
                if (versionCode <= 0L) continue
                val versionName = element.optString("versionName").trim()
                return ParsedRelease(
                    versionCode = versionCode,
                    versionName = versionName.ifEmpty { versionCode.toString() },
                    fileName = sanitizeApkFileName(element.optString("outputFile")),
                )
            }
        }

        throw UpdateException("В данных об обновлении не указана версия. Попробуйте позже.")
    }

    private fun sanitizeApkFileName(rawName: String): String {
        val name = rawName.trim()
        if (name.isEmpty()) return DEFAULT_APK_FILE_NAME
        // Имя подставляется в URL, поэтому допускаем только безопасные символы.
        if (!APK_FILE_NAME_REGEX.matches(name)) return DEFAULT_APK_FILE_NAME
        return name
    }

    private fun installedSignatureDigests(packageManager: PackageManager): Set<String> {
        val modernInfo = try {
            packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES
            )
        } catch (e: PackageManager.NameNotFoundException) {
            return emptySet()
        }
        modernSigningDigests(modernInfo)?.let { return it }

        // Запасной путь для старых прошивок, где signingInfo у архива не заполняется.
        @Suppress("DEPRECATION")
        val legacyInfo = try {
            packageManager.getPackageInfo(
                appContext.packageName,
                PackageManager.GET_SIGNATURES
            )
        } catch (e: PackageManager.NameNotFoundException) {
            return emptySet()
        }
        @Suppress("DEPRECATION")
        return legacyInfo.signatures
            ?.map { sha256(it.toByteArray()) }
            ?.toSet()
            .orEmpty()
    }

    private fun archiveSignatureDigests(
        packageManager: PackageManager,
        file: File,
        archive: PackageInfo,
    ): Set<String> {
        modernSigningDigests(archive)?.let { return it }

        @Suppress("DEPRECATION")
        val legacy = try {
            packageManager.getPackageArchiveInfo(file.absolutePath, PackageManager.GET_SIGNATURES)
        } catch (e: Exception) {
            null
        }
        @Suppress("DEPRECATION")
        return legacy?.signatures
            ?.map { sha256(it.toByteArray()) }
            ?.toSet()
            .orEmpty()
    }

    private fun modernSigningDigests(info: PackageInfo): Set<String>? {
        val signers = info.signingInfo?.apkContentsSigners ?: return null
        if (signers.isEmpty()) return null
        return signers.map { sha256(it.toByteArray()) }.toSet()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte -> "%02x".format(byte) }

    private fun networkErrorMessage(error: Throwable): String = when (error) {
        is UnknownHostException ->
            "Нет подключения к интернету. Проверьте сеть и попробуйте снова."
        is SocketTimeoutException ->
            "Сервер обновлений не отвечает. Попробуйте позже."
        else ->
            "Не удалось подключиться к серверу обновлений. Проверьте интернет и попробуйте снова."
    }

    private data class ParsedRelease(
        val versionCode: Long,
        val versionName: String,
        val fileName: String,
    )

    companion object {
        /** Папка релиза в репозитории. Метаданные и APK лежат рядом. */
        const val RELEASES_BASE_URL =
            "https://raw.githubusercontent.com/VarnavskyAV/Flora/refs/heads/master/app/release/"

        const val METADATA_URL = RELEASES_BASE_URL + "output-metadata.json"

        private const val DEFAULT_APK_FILE_NAME = "app-release.apk"
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        private const val USER_AGENT = "Flora-Android-Updater"
        private const val PART_SUFFIX = ".part"
        private const val BUFFER_SIZE = 64 * 1024
        private const val PROGRESS_UPDATE_INTERVAL_MS = 100L
        private const val MAX_DOWNLOAD_ATTEMPTS = 2
        private const val HTTP_RANGE_NOT_SATISFIABLE = 416
        private const val HTTP_PARTIAL_CONTENT = 206
        private val APK_FILE_NAME_REGEX = Regex("[A-Za-z0-9._-]+\\.apk", RegexOption.IGNORE_CASE)
    }
}
