package com.alaka_ala.flora.di

import android.content.Context
import com.alaka_ala.flora.BuildConfig
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.profile.local.LocalDatabase
import com.alaka_ala.flora.data.profile.local.ActivityRepositoryImpl
import com.alaka_ala.flora.data.profile.local.AppearanceRepositoryImpl
import com.alaka_ala.flora.data.profile.local.AndroidProfileLog
import com.alaka_ala.flora.data.profile.local.FavoritesRepositoryImpl
import com.alaka_ala.flora.data.profile.local.HistoryRepositoryImpl
import com.alaka_ala.flora.data.profile.local.OnboardingRepositoryImpl
import com.alaka_ala.flora.data.profile.local.ProfileRepositoryImpl
import com.alaka_ala.flora.data.profile.local.RoomProfilePreferencesStore
import com.alaka_ala.flora.data.profile.local.RoomProfileStore
import com.alaka_ala.flora.data.profile.local.SearchHistoryRepositoryImpl
import com.alaka_ala.flora.data.profile.local.SettingsRepositoryImpl
import com.alaka_ala.flora.data.profile.local.UpdatePreferencesRepositoryImpl
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.profile.network.lan.AndroidBackupLanManager
import com.alaka_ala.flora.data.account.flora.FloraAccountManager
import com.alaka_ala.flora.domain.account.FloraAccountController
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.AppearanceRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import com.alaka_ala.flora.domain.profile.repository.HistoryRepository
import com.alaka_ala.flora.domain.profile.repository.OnboardingRepository
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import com.alaka_ala.flora.domain.profile.repository.SearchHistoryRepository
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
import com.alaka_ala.flora.domain.profile.repository.UpdatePreferencesRepository
import com.alaka_ala.flora.domain.profile.transfer.BackupLanManager
import java.io.File

/**
 * Ручной DI-контейнер приложения. UI и ViewModel зависят от интерфейсов, поэтому
 * локальные реализации можно заменить на remote + sync без переписывания экрана.
 */
class ProfileEnvironment(
    val profileRepository: ProfileRepository,
    val favoritesRepository: FavoritesRepository,
    val historyRepository: HistoryRepository,
    val activityRepository: ActivityRepository,
    val settingsRepository: SettingsRepository,
    val playbackProgressRepository: PlaybackProgressRepository,
    val searchHistoryRepository: SearchHistoryRepository,
    val appearanceRepository: AppearanceRepository,
    val onboardingRepository: OnboardingRepository,
    val updatePreferencesRepository: UpdatePreferencesRepository,
    val backupLanManager: BackupLanManager,
    /**
     * Необязательный аккаунт Flora. Контроллер создаёт соединение с сервером
     * только для фоновой синхронизации; ни один локальный репозиторий от него
     * не зависит, поэтому недоступность сервера не ломает приложение.
     */
    val accountController: FloraAccountController,
) {
    companion object {
        fun create(context: Context, database: LocalDatabase): ProfileEnvironment {
            val log = AndroidProfileLog
            val dbFile = context.getDatabasePath("flora.db")
            val files = listOf(
                dbFile,
                File(dbFile.path + "-wal"),
                File(dbFile.path + "-shm"),
            )
            val store = RoomProfileStore(database) { files }
            val preferencesStore = RoomProfilePreferencesStore(database)
            val profileRepository = ProfileRepositoryImpl(
                store = store,
                appVersion = BuildConfig.VERSION_NAME,
                log = log,
                preferencesStore = preferencesStore,
                defaultNickname = context.getString(R.string.profile_default_nickname),
            )
            val historyRepository = HistoryRepositoryImpl(store = store, log = log)
            val favoritesRepository = FavoritesRepositoryImpl(store = store, log = log)
            val activityRepository = ActivityRepositoryImpl(store = store, log = log)
            val settingsRepository = SettingsRepositoryImpl(store = store, log = log)
            val playbackProgressRepository = PlaybackProgressRepository(
                dao = database.playbackProgressDao(),
                onSaved = { progress -> historyRepository.recordPlayback(progress) },
            )
            val searchHistoryRepository = SearchHistoryRepositoryImpl(
                store = preferencesStore,
                log = log,
            )
            val appearanceRepository = AppearanceRepositoryImpl(
                store = preferencesStore,
                log = log,
            )
            val onboardingRepository = OnboardingRepositoryImpl(store = preferencesStore)
            val updatePreferencesRepository = UpdatePreferencesRepositoryImpl(
                store = preferencesStore,
            )
            val backupLanManager = AndroidBackupLanManager(context.applicationContext)
            val accountController = FloraAccountManager(
                context = context.applicationContext,
                favoritesRepository = favoritesRepository,
                historyRepository = historyRepository,
                activityRepository = activityRepository,
                playbackProgressRepository = playbackProgressRepository,
                settingsRepository = settingsRepository,
                appearanceRepository = appearanceRepository,
                profileRepository = profileRepository,
                log = log,
            )
            return ProfileEnvironment(
                profileRepository = profileRepository,
                favoritesRepository = favoritesRepository,
                historyRepository = historyRepository,
                activityRepository = activityRepository,
                settingsRepository = settingsRepository,
                playbackProgressRepository = playbackProgressRepository,
                searchHistoryRepository = searchHistoryRepository,
                appearanceRepository = appearanceRepository,
                onboardingRepository = onboardingRepository,
                updatePreferencesRepository = updatePreferencesRepository,
                backupLanManager = backupLanManager,
                accountController = accountController,
            )
        }
    }
}
