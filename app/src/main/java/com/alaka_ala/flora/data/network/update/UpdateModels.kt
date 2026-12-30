package com.alaka_ala.flora.data.network.update

/** Данные о доступной версии приложения из output-metadata.json. */
data class UpdateInfo(
    val versionCode: Long,
    val versionName: String,
    val downloadUrl: String,
)

/** Версия, которая сейчас установлена на устройстве. */
data class InstalledVersionInfo(
    val versionCode: Long,
    val versionName: String,
)

data class DownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long?,
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: UpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
}

/** Результат проверки скачанного APK перед установкой. */
sealed interface ApkValidation {
    data object Valid : ApkValidation
    data class Invalid(val message: String) : ApkValidation
}

/** Ошибка обновления с текстом, который можно показать пользователю. */
class UpdateException(message: String) : Exception(message)
