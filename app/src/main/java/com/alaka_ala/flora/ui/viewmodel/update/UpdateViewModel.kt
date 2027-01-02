package com.alaka_ala.flora.ui.viewmodel.update

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.BuildConfig
import com.alaka_ala.flora.FloraApplication
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.update.ApkValidation
import com.alaka_ala.flora.data.network.update.InstalledVersionInfo
import com.alaka_ala.flora.data.network.update.UpdateCheckResult
import com.alaka_ala.flora.data.network.update.UpdateException
import com.alaka_ala.flora.data.network.update.UpdateInfo
import com.alaka_ala.flora.data.network.update.UpdateRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class RetryAction { CHECK, DOWNLOAD, INSTALL }

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class UpToDate(val installed: InstalledVersionInfo) : UpdateUiState
    data class Available(val info: UpdateInfo) : UpdateUiState
    data class Downloading(
        val info: UpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long?,
    ) : UpdateUiState

    data class ReadyToInstall(
        val info: UpdateInfo,
        val apkFile: File,
    ) : UpdateUiState

    data class Failed(
        val info: UpdateInfo?,
        val message: String,
        val retryAction: RetryAction,
        val apkFile: File? = null,
    ) : UpdateUiState
}

/**
 * Общее состояние обновления для телефона и ТВ. ViewModel живёт на уровне
 * Activity, поэтому загрузка продолжается при переходах между экранами и
 * повороте устройства, а диалог и экран обновления видят один и тот же
 * прогресс.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = UpdateRepository(application)
    private val updatePreferences =
        (application as FloraApplication).profileEnvironment.updatePreferencesRepository

    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    /** Показывать ли автоматический диалог о доступном обновлении. */
    private val _showDialog = MutableStateFlow(false)
    val showDialog: StateFlow<Boolean> = _showDialog.asStateFlow()

    private val _installedVersion = MutableStateFlow(
        InstalledVersionInfo(BuildConfig.VERSION_CODE.toLong(), BuildConfig.VERSION_NAME)
    )
    val installedVersion: StateFlow<InstalledVersionInfo> = _installedVersion.asStateFlow()

    private val _canInstall = MutableStateFlow(false)
    val canInstall: StateFlow<Boolean> = _canInstall.asStateFlow()

    private var workJob: Job? = null
    private var lastAutoCheckAt = 0L

    /**
     * Вызывается при каждом возвращении приложения на передний план: обновляет
     * разрешение на установку и при необходимости запускает фоновую проверку.
     */
    fun onAppResumed() {
        _canInstall.value = repository.canInstallPackages()
        viewModelScope.launch {
            _installedVersion.value = repository.installedVersion()
        }

        val state = _state.value
        val canAutoCheck = !_showDialog.value &&
            (state is UpdateUiState.Idle ||
                state is UpdateUiState.UpToDate ||
                state is UpdateUiState.Available)
        val now = SystemClock.elapsedRealtime()
        if (canAutoCheck && (lastAutoCheckAt == 0L || now - lastAutoCheckAt >= AUTO_CHECK_INTERVAL_MS)) {
            lastAutoCheckAt = now
            checkForUpdates(userInitiated = false)
        }
    }

    /** Открыт экран «Обновления»: показываем свежие данные. */
    fun onUpdateScreenOpened() {
        _canInstall.value = repository.canInstallPackages()
        viewModelScope.launch {
            _installedVersion.value = repository.installedVersion()
        }
        val state = _state.value
        if (state is UpdateUiState.Idle ||
            state is UpdateUiState.UpToDate ||
            state is UpdateUiState.Available
        ) {
            checkForUpdates(userInitiated = true)
        }
    }

    fun checkForUpdates(userInitiated: Boolean) {
        if (_state.value is UpdateUiState.Downloading || _state.value is UpdateUiState.Checking) return
        workJob?.cancel()
        workJob = viewModelScope.launch {
            val previousState = _state.value
            _state.value = UpdateUiState.Checking
            try {
                when (val result = repository.checkForUpdates()) {
                    is UpdateCheckResult.UpToDate -> {
                        _installedVersion.value = repository.installedVersion()
                        _state.value = UpdateUiState.UpToDate(_installedVersion.value)
                        if (!userInitiated) _showDialog.value = false
                        repository.cleanupDownloads()
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        val info = result.info
                        repository.cleanupDownloads(keepVersionCode = info.versionCode)
                        val readyFile = withContext(Dispatchers.IO) { repository.findReadyApk(info) }
                        _state.value = if (readyFile != null) {
                            UpdateUiState.ReadyToInstall(info, readyFile)
                        } else {
                            UpdateUiState.Available(info)
                        }
                        if (!userInitiated) {
                            val dismissedVersion = updatePreferences.dismissedVersionCode.first()
                            _showDialog.value = info.versionCode > dismissedVersion
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: UpdateException) {
                _state.value = if (userInitiated) {
                    UpdateUiState.Failed(
                        null,
                        e.message ?: getApplication<Application>().getString(R.string.update_error_check),
                        RetryAction.CHECK,
                    )
                } else {
                    previousState
                }
            } catch (e: Exception) {
                _state.value = if (userInitiated) {
                    UpdateUiState.Failed(
                        null,
                        getApplication<Application>().getString(R.string.update_error_check),
                        RetryAction.CHECK,
                    )
                } else {
                    previousState
                }
            }
        }
    }

    fun startDownload() {
        if (_state.value is UpdateUiState.Downloading) return
        val info = when (val state = _state.value) {
            is UpdateUiState.Available -> state.info
            is UpdateUiState.Failed -> state.info
            else -> null
        } ?: return

        workJob?.cancel()
        workJob = viewModelScope.launch {
            _state.value = UpdateUiState.Downloading(info, 0L, null)
            try {
                val file = repository.downloadUpdate(info) { progress ->
                    val current = _state.value
                    if (current is UpdateUiState.Downloading &&
                        current.info.versionCode == info.versionCode
                    ) {
                        _state.value = current.copy(
                            downloadedBytes = progress.downloadedBytes,
                            totalBytes = progress.totalBytes,
                        )
                    }
                }
                val current = _state.value
                if (current is UpdateUiState.Downloading &&
                    current.info.versionCode == info.versionCode
                ) {
                    _state.value = UpdateUiState.ReadyToInstall(info, file)
                }
                _canInstall.value = repository.canInstallPackages()
                _showDialog.value = true
            } catch (e: CancellationException) {
                if (_state.value is UpdateUiState.Downloading) {
                    _state.value = UpdateUiState.Available(info)
                }
                throw e
            } catch (e: UpdateException) {
                _state.value = UpdateUiState.Failed(
                    info = info,
                    message = e.message ?: getApplication<Application>().getString(R.string.update_error_download),
                    retryAction = RetryAction.DOWNLOAD,
                )
            } catch (e: Exception) {
                _state.value = UpdateUiState.Failed(
                    info = info,
                    message = getApplication<Application>().getString(R.string.update_error_download),
                    retryAction = RetryAction.DOWNLOAD,
                )
            }
        }
    }

    fun cancelDownload() {
        val state = _state.value as? UpdateUiState.Downloading ?: return
        // Сначала возвращаем состояние, чтобы catch отменённой корутины его не перезаписал.
        _state.value = UpdateUiState.Available(state.info)
        workJob?.cancel()
        workJob = null
    }

    fun retry() {
        val failed = _state.value as? UpdateUiState.Failed ?: return
        when (failed.retryAction) {
            RetryAction.CHECK -> checkForUpdates(userInitiated = true)
            RetryAction.DOWNLOAD -> {
                if (failed.info != null) startDownload() else checkForUpdates(userInitiated = true)
            }
            RetryAction.INSTALL -> {
                val info = failed.info
                val file = failed.apkFile
                if (info != null && file != null && file.isFile) {
                    _state.value = UpdateUiState.ReadyToInstall(info, file)
                    installUpdate()
                } else if (info != null) {
                    startDownload()
                } else {
                    checkForUpdates(userInitiated = true)
                }
            }
        }
    }

    fun installUpdate() {
        val ready = _state.value as? UpdateUiState.ReadyToInstall ?: return
        if (!repository.canInstallPackages()) {
            val opened = repository.openInstallPermissionSettings()
            _canInstall.value = repository.canInstallPackages()
            if (!opened) {
                _state.value = UpdateUiState.Failed(
                    info = ready.info,
                    message = getApplication<Application>().getString(
                        R.string.update_error_open_permission
                    ),
                    retryAction = RetryAction.INSTALL,
                    apkFile = ready.apkFile,
                )
            }
            return
        }

        viewModelScope.launch {
            val validation = withContext(Dispatchers.IO) {
                repository.validateApk(ready.apkFile, ready.info.versionCode)
            }
            when (validation) {
                is ApkValidation.Invalid -> {
                    withContext(Dispatchers.IO) { ready.apkFile.delete() }
                    _state.value = UpdateUiState.Failed(
                        info = ready.info,
                        message = validation.message,
                        retryAction = RetryAction.DOWNLOAD,
                    )
                    return@launch
                }
                is ApkValidation.Valid -> Unit
            }

            repository.installApk(ready.apkFile).onFailure {
                _state.value = UpdateUiState.Failed(
                    info = ready.info,
                    message = getApplication<Application>().getString(
                        R.string.update_error_launch_installer
                    ),
                    retryAction = RetryAction.INSTALL,
                    apkFile = ready.apkFile,
                )
            }
        }
    }

    /** Закрыть автоматический диалог и не показывать его снова для этой версии. */
    fun dismissDialog() {
        _showDialog.value = false
        val info = when (val state = _state.value) {
            is UpdateUiState.Available -> state.info
            is UpdateUiState.Downloading -> state.info
            is UpdateUiState.ReadyToInstall -> state.info
            is UpdateUiState.Failed -> state.info
            else -> null
        } ?: return
        viewModelScope.launch {
            runCatching { updatePreferences.setDismissedVersionCode(info.versionCode) }
        }
    }

    private companion object {
        const val AUTO_CHECK_INTERVAL_MS = 30 * 60 * 1000L
    }
}
