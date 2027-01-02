package com.alaka_ala.flora.ui.viewmodel.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.account.FloraAccountController
import com.alaka_ala.flora.domain.account.FloraAccountResult
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FilmSubmissionCreateResult
import com.alaka_ala.flora.domain.account.FilmSubmissionsResult
import com.alaka_ala.flora.domain.account.FloraLinkPollResult
import com.alaka_ala.flora.domain.account.FloraRestoreResult
import com.alaka_ala.flora.domain.account.FloraTvLinkRequestResult
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ActivityStatistics
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.ImportPreview
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.ImportSummary
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatistics
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import com.alaka_ala.flora.domain.profile.repository.HistoryRepository
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
import com.alaka_ala.flora.domain.profile.transfer.BackupLanManager
import com.alaka_ala.flora.domain.profile.transfer.BackupLanReceiveState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSendState
import com.alaka_ala.flora.domain.profile.transfer.BackupLanSource
import com.alaka_ala.flora.domain.profile.transfer.BackupTransferResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val isLoading: Boolean = true,
    val profile: UserProfile? = null,
    val favorites: List<FavoriteItem> = emptyList(),
    val started: List<WatchHistory> = emptyList(),
    val completed: List<WatchHistory> = emptyList(),
    val watchStats: WatchStatistics = WatchStatistics(),
    val statsPeriod: StatsPeriod = StatsPeriod.ALL_TIME,
    val activity: ActivityStatistics? = null,
    val chartPeriod: ChartPeriod = ChartPeriod.WEEK,
    val chart: ActivityChart? = null,
    val streakDays: Int = 0,
    val settings: UserSettings = UserSettings(updatedAt = 0L),
    val storageBytes: Long = 0L,
    val isBusy: Boolean = false,
    val importPreview: ImportPreview? = null,
    val importStrategy: ImportStrategy = ImportStrategy.MERGE,
)

enum class ProfileMessage {
    NICKNAME_SAVED,
    NICKNAME_INVALID,
    NICKNAME_FAILED,
    FAVORITE_REMOVED,
    FAVORITE_RESTORED,
    FAVORITE_ACTION_FAILED,
    HISTORY_ITEM_CLEARED,
    HISTORY_CLEARED,
    HISTORY_ACTION_FAILED,
    AUTO_DELETE_SAVED,
    SETTINGS_UPDATE_FAILED,
    EXPORT_FAILED,
    IMPORT_INVALID,
    IMPORT_FAILED,
    IMPORT_FILE_TOO_LARGE,
    LAN_PERMISSION_DENIED,
    WIPE_SUCCEEDED,
    WIPE_FAILED,
}

sealed interface ProfileEvent {
    data class SaveExport(val export: ProfileExport) : ProfileEvent
    data class ImportFinished(val summary: ImportSummary) : ProfileEvent
    data class Message(
        val kind: ProfileMessage,
        val title: String? = null,
        val count: Int? = null,
        val failure: ProfileFailure? = null,
        val favorite: FavoriteItem? = null,
    ) : ProfileEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val activityRepository: ActivityRepository,
    private val settingsRepository: SettingsRepository,
    private val playbackProgressRepository: PlaybackProgressRepository,
    private val backupLanManager: BackupLanManager,
    private val accountController: FloraAccountController,
) : ViewModel() {

    private val statsPeriod = MutableStateFlow(StatsPeriod.ALL_TIME)
    private val chartPeriod = MutableStateFlow(ChartPeriod.WEEK)
    private val storageBytes = MutableStateFlow(0L)
    private val busy = MutableStateFlow(false)
    private val importPreview = MutableStateFlow<ImportPreview?>(null)
    private val importStrategy = MutableStateFlow(ImportStrategy.MERGE)
    private var pendingImportJson: String? = null
    private var lanReceiveJob: Job? = null

    private val events = Channel<ProfileEvent>(Channel.BUFFERED)
    val eventStream: Flow<ProfileEvent> = events.receiveAsFlow()

    val lanSendState: StateFlow<BackupLanSendState> = backupLanManager.sendState
    val lanReceiveState: StateFlow<BackupLanReceiveState> = backupLanManager.receiveState

    /**
     * Состояние необязательного аккаунта Flora. Локальный профиль от него не
     * зависит: при [com.alaka_ala.flora.domain.account.FloraAccountStatus.LOCAL_ONLY]
     * или недоступном сервере экран работает с теми же Room-данными.
     */
    val accountState: StateFlow<FloraAccountState> = accountController.state

    private val statisticsFlow = statsPeriod.flatMapLatest(activityRepository::observeStatistics)
    private val chartFlow = chartPeriod.flatMapLatest(activityRepository::observeChart)
    private val allTimeStatisticsFlow = activityRepository.observeStatistics(StatsPeriod.ALL_TIME)

    private data class BaseState(
        val profile: UserProfile?,
        val favorites: List<FavoriteItem>,
        val history: List<WatchHistory>,
        val activity: ActivityStatistics,
        val chart: ActivityChart,
        val period: StatsPeriod,
        val chartPeriod: ChartPeriod,
    )

    private data class ReadyState(
        val base: BaseState,
        val streakDays: Int,
        val settings: UserSettings,
    )

    private val baseFlow = combine(
        profileRepository.observeProfile(),
        favoritesRepository.observeFavorites(),
        historyRepository.observeHistory(),
        statisticsFlow,
        chartFlow,
    ) { profile, favorites, history, activity, chart ->
        BaseState(
            profile = profile,
            favorites = favorites,
            history = history,
            activity = activity,
            chart = chart,
            period = activity.period,
            chartPeriod = chart.period,
        )
    }

    private val readyFlow = combine(
        baseFlow,
        allTimeStatisticsFlow,
        settingsRepository.observeSettings(),
    ) { base, allTime, settings ->
        ReadyState(base = base, streakDays = allTime.streakDays, settings = settings)
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        readyFlow,
        storageBytes,
        busy,
        importPreview,
        importStrategy,
    ) { ready, bytes, isBusy, preview, strategy ->
        val history = ready.base.history
        ProfileUiState(
            isLoading = false,
            profile = ready.base.profile,
            favorites = ready.base.favorites,
            started = history.filter { it.status == WatchStatus.STARTED },
            completed = history.filter { it.status == WatchStatus.COMPLETED },
            watchStats = buildWatchStats(history),
            statsPeriod = ready.base.period,
            activity = ready.base.activity,
            chartPeriod = ready.base.chartPeriod,
            chart = ready.base.chart,
            streakDays = ready.streakDays,
            settings = ready.settings,
            storageBytes = bytes,
            isBusy = isBusy,
            importPreview = preview,
            importStrategy = strategy,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProfileUiState(),
    )

    fun selectStatsPeriod(period: StatsPeriod) {
        statsPeriod.value = period
    }

    fun selectChartPeriod(period: ChartPeriod) {
        chartPeriod.value = period
    }

    suspend fun accountLogin(email: String, password: String): FloraAccountResult =
        accountController.login(email, password)

    suspend fun accountRegister(
        email: String,
        password: String,
        nickname: String?,
    ): FloraAccountResult = accountController.register(email, password, nickname)

    suspend fun accountLogout(): FloraAccountResult = accountController.logout()

    fun accountSyncNow() {
        accountController.syncNow()
    }

    suspend fun accountRestore(): FloraRestoreResult = accountController.restoreFromServer()

    suspend fun requestTvLink(): FloraTvLinkRequestResult = accountController.requestTvLink()

    suspend fun pollTvLink(code: String): FloraLinkPollResult = accountController.pollTvLink(code)

    suspend fun confirmTvLink(code: String): FloraAccountResult = accountController.confirmTvLink(code)

    suspend fun loadFilmSubmissions(page: Int, limit: Int): FilmSubmissionsResult =
        accountController.loadMyFilmSubmissions(page, limit)

    suspend fun submitFilm(kinopoiskId: Int, note: String?): FilmSubmissionCreateResult =
        accountController.submitFilm(kinopoiskId, note)

    suspend fun updateNickname(raw: String): Boolean {
        return when (val outcome = profileRepository.updateNickname(raw)) {
            is ProfileOutcome.Success -> {
                send(ProfileEvent.Message(ProfileMessage.NICKNAME_SAVED))
                true
            }

            is ProfileOutcome.Failure -> {
                send(
                    ProfileEvent.Message(
                        kind = if (outcome.error.reason == ProfileFailure.IO_ERROR) {
                            ProfileMessage.NICKNAME_FAILED
                        } else {
                            ProfileMessage.NICKNAME_INVALID
                        },
                        failure = outcome.error.reason,
                    )
                )
                false
            }
        }
    }

    fun removeFavorite(item: FavoriteItem) {
        viewModelScope.launch {
            try {
                favoritesRepository.removeFavorite(item.filmId, item.type)
                send(
                    ProfileEvent.Message(
                        ProfileMessage.FAVORITE_REMOVED,
                        title = item.title,
                        favorite = item,
                    )
                )
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.FAVORITE_ACTION_FAILED))
            }
        }
    }

    fun restoreFavorite(item: FavoriteItem) {
        viewModelScope.launch {
            try {
                favoritesRepository.addFavorite(item.copy(addedAt = item.addedAt))
                send(ProfileEvent.Message(ProfileMessage.FAVORITE_RESTORED, title = item.title))
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.FAVORITE_ACTION_FAILED))
            }
        }
    }

    fun clearHistoryItem(item: WatchHistory) {
        viewModelScope.launch {
            try {
                historyRepository.clearFilm(item.filmId, item.type)
                send(ProfileEvent.Message(ProfileMessage.HISTORY_ITEM_CLEARED, title = item.title))
                refreshStorageInfo()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.HISTORY_ACTION_FAILED))
            }
        }
    }

    fun clearAllHistory() {
        val count = (uiState.value.started.size + uiState.value.completed.size)
        viewModelScope.launch {
            try {
                historyRepository.clearAll()
                send(ProfileEvent.Message(ProfileMessage.HISTORY_CLEARED, count = count))
                refreshStorageInfo()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.HISTORY_ACTION_FAILED))
            }
        }
    }

    fun requestExport() {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                when (val outcome = profileRepository.exportProfile()) {
                    is ProfileOutcome.Success -> events.send(ProfileEvent.SaveExport(outcome.value))
                    is ProfileOutcome.Failure -> send(
                        ProfileEvent.Message(
                            ProfileMessage.EXPORT_FAILED,
                            failure = outcome.error.reason,
                        )
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.EXPORT_FAILED))
            } finally {
                busy.value = false
                refreshStorageInfo()
            }
        }
    }

    fun prepareImport(json: String) {
        if (json.isBlank()) {
            send(ProfileEvent.Message(ProfileMessage.IMPORT_INVALID, failure = ProfileFailure.INVALID_JSON))
            return
        }
        viewModelScope.launch {
            busy.value = true
            try {
                when (val outcome = profileRepository.previewImport(json)) {
                    is ProfileOutcome.Success -> {
                        pendingImportJson = json
                        importStrategy.value = ImportStrategy.MERGE
                        importPreview.value = outcome.value
                    }

                    is ProfileOutcome.Failure -> {
                        send(
                            ProfileEvent.Message(
                                ProfileMessage.IMPORT_INVALID,
                                failure = outcome.error.reason,
                            )
                        )
                    }
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.IMPORT_INVALID, failure = ProfileFailure.IO_ERROR))
            } finally {
                busy.value = false
            }
        }
    }

    fun reportImportFileTooLarge() {
        send(ProfileEvent.Message(ProfileMessage.IMPORT_FILE_TOO_LARGE, failure = ProfileFailure.INVALID_FORMAT))
    }

    /**
     * Готовит тот же снимок, что и экспорт в файл, и отдаёт его LAN-серверу.
     * Если пользователь не разрешил доступ к локальной сети, экран вызовет
     * [reportLanPermissionDenied], а сервер не запускается.
     */
    fun requestLanSend() {
        if (busy.value) return
        if (backupLanManager.receiveState.value.active) return
        if (backupLanManager.sendState.value != BackupLanSendState.Idle) return
        viewModelScope.launch {
            busy.value = true
            try {
                when (val outcome = profileRepository.exportProfile()) {
                    is ProfileOutcome.Success -> backupLanManager.startSending(outcome.value)
                    is ProfileOutcome.Failure -> send(
                        ProfileEvent.Message(
                            ProfileMessage.EXPORT_FAILED,
                            failure = outcome.error.reason,
                        )
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.EXPORT_FAILED))
            } finally {
                busy.value = false
                refreshStorageInfo()
            }
        }
    }

    fun stopLanSend() {
        backupLanManager.stopSending()
    }

    fun startLanReceive() {
        if (busy.value) return
        if (backupLanManager.sendState.value != BackupLanSendState.Idle) return
        if (backupLanManager.receiveState.value.active) return
        backupLanManager.startDiscovery()
    }

    fun refreshLanDiscovery() {
        if (busy.value) return
        if (backupLanManager.sendState.value != BackupLanSendState.Idle) return
        if (backupLanManager.receiveState.value.receiving != null) return
        backupLanManager.startDiscovery()
    }

    fun stopLanReceive() {
        lanReceiveJob?.cancel()
        lanReceiveJob = null
        backupLanManager.stopReceiving()
    }

    /**
     * Скачанная копия проходит штатный previewImport: контрольная сумма,
     * версия схемы и выбор MERGE/REPLACE. До подтверждения база не меняется.
     */
    fun receiveLanBackup(source: BackupLanSource, code: String) {
        if (busy.value) return
        if (backupLanManager.receiveState.value.receiving != null) return
        lanReceiveJob?.cancel()
        lanReceiveJob = viewModelScope.launch {
            busy.value = true
            var receivedJson: String? = null
            try {
                when (val result = backupLanManager.receive(source, code)) {
                    is BackupTransferResult.Success -> {
                        receivedJson = result.value
                        backupLanManager.stopReceiving()
                    }

                    is BackupTransferResult.Failure -> Unit
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                // Сетевой слой уже вернул типизированную ошибку в состояние;
                // неожиданный сбой не должен менять данные профиля.
            } finally {
                busy.value = false
            }
            val json = receivedJson ?: return@launch
            prepareImport(json)
        }
    }

    fun reportLanPermissionDenied() {
        send(ProfileEvent.Message(ProfileMessage.LAN_PERMISSION_DENIED))
    }

    fun selectImportStrategy(strategy: ImportStrategy) {
        importStrategy.value = strategy
    }

    fun cancelImport() {
        importPreview.value = null
        pendingImportJson = null
        importStrategy.value = ImportStrategy.MERGE
    }

    fun confirmImport() {
        val json = pendingImportJson ?: return
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                when (val outcome = profileRepository.importProfile(json, importStrategy.value)) {
                    is ProfileOutcome.Success -> {
                        importPreview.value = null
                        pendingImportJson = null
                        importStrategy.value = ImportStrategy.MERGE
                        // События из импортированной копии тоже должны попасть на сервер.
                        accountController.onLocalProfileImported()
                        events.send(ProfileEvent.ImportFinished(outcome.value))
                    }

                    is ProfileOutcome.Failure -> send(
                        ProfileEvent.Message(
                            ProfileMessage.IMPORT_FAILED,
                            failure = outcome.error.reason,
                        )
                    )
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Throwable) {
                send(ProfileEvent.Message(ProfileMessage.IMPORT_FAILED, failure = ProfileFailure.IO_ERROR))
            } finally {
                busy.value = false
                refreshStorageInfo()
            }
        }
    }

    fun setAutoDeleteHistoryDays(days: Int) {
        viewModelScope.launch {
            when (val outcome = settingsRepository.setAutoDeleteHistoryDays(days)) {
                is ProfileOutcome.Success -> send(
                    ProfileEvent.Message(ProfileMessage.AUTO_DELETE_SAVED, count = days)
                )

                is ProfileOutcome.Failure -> send(
                    ProfileEvent.Message(
                        ProfileMessage.SETTINGS_UPDATE_FAILED,
                        failure = outcome.error.reason,
                    )
                )
            }
            refreshStorageInfo()
        }
    }

    suspend fun wipeAllData(confirmation: String): Boolean {
        return try {
            when (val outcome = profileRepository.deleteAllData(confirmation)) {
                is ProfileOutcome.Success -> {
                    importPreview.value = null
                    pendingImportJson = null
                    // Локальный wipe не должен удалять серверную копию: аккаунт
                    // отключается локально, а сохранённые на сервере данные остаются.
                    accountController.onLocalProfileWiped()
                    send(ProfileEvent.Message(ProfileMessage.WIPE_SUCCEEDED))
                    refreshStorageInfo()
                    true
                }

                is ProfileOutcome.Failure -> {
                    send(
                        ProfileEvent.Message(
                            ProfileMessage.WIPE_FAILED,
                            failure = outcome.error.reason,
                        )
                    )
                    false
                }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Throwable) {
            send(ProfileEvent.Message(ProfileMessage.WIPE_FAILED, failure = ProfileFailure.IO_ERROR))
            false
        }
    }

    fun refreshStorageInfo() {
        viewModelScope.launch {
            storageBytes.value = try {
                profileRepository.storageInfo().bytes
            } catch (_: Throwable) {
                0L
            }
        }
    }

    /**
     * Точка для кнопки «Продолжить» в профиле. Если технический снимок плеера
     * уже очищен, используется сохранённая позиция из WatchHistory.
     */
    suspend fun resumePoint(item: WatchHistory): PlaybackProgress {
        val stored = try {
            playbackProgressRepository.get(item.filmId.toString())
        } catch (_: Throwable) {
            null
        }
        if (stored != null && !stored.isFinished) return stored
        val source = PlayerSourceRegistry.default
        return PlaybackProgress(
            movieId = item.filmId.toString(),
            title = item.title,
            type = MediaTypes.playerType(item.type),
            posterUrl = item.posterUrl,
            sourceId = source.id.value,
            sourceTitle = source.title,
            positionMs = item.progressSeconds * 1_000L,
            durationMs = item.totalDurationSeconds * 1_000L,
            wasPlaying = true,
            isFinished = false,
        )
    }

    private fun buildWatchStats(history: List<WatchHistory>): WatchStatistics {
        return WatchStatistics(
            completedCount = history.count { it.status == WatchStatus.COMPLETED },
            startedCount = history.count { it.status == WatchStatus.STARTED },
            totalWatchSeconds = history.sumOf { it.progressSeconds.coerceAtLeast(0L) },
        )
    }

    private fun send(event: ProfileEvent) {
        events.trySend(event)
    }

    override fun onCleared() {
        lanReceiveJob?.cancel()
        lanReceiveJob = null
        backupLanManager.stopReceiving()
        backupLanManager.stopSending()
        super.onCleared()
    }
}

class ProfileViewModelFactory(
    private val profileRepository: ProfileRepository,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val activityRepository: ActivityRepository,
    private val settingsRepository: SettingsRepository,
    private val playbackProgressRepository: PlaybackProgressRepository,
    private val backupLanManager: BackupLanManager,
    private val accountController: FloraAccountController,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ProfileViewModel::class.java)) {
            return ProfileViewModel(
                profileRepository,
                favoritesRepository,
                historyRepository,
                activityRepository,
                settingsRepository,
                playbackProgressRepository,
                backupLanManager,
                accountController,
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
