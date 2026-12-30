package com.alaka_ala.flora.di

import android.content.Context
import com.alaka_ala.flora.BuildConfig
import com.alaka_ala.flora.data.local.LocalDatabase
import com.alaka_ala.flora.data.local.profile.ActivityRepositoryImpl
import com.alaka_ala.flora.data.local.profile.AndroidProfileLog
import com.alaka_ala.flora.data.local.profile.FavoritesRepositoryImpl
import com.alaka_ala.flora.data.local.profile.HistoryRepositoryImpl
import com.alaka_ala.flora.data.local.profile.ProfileRepositoryImpl
import com.alaka_ala.flora.data.local.profile.RoomProfileStore
import com.alaka_ala.flora.data.local.profile.SettingsRepositoryImpl
import com.alaka_ala.flora.data.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.data.local.preferences.SearchHistoryPrefs
import com.alaka_ala.flora.data.network.backup.lan.AndroidBackupLanManager
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import com.alaka_ala.flora.domain.profile.repository.HistoryRepository
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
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
    val backupLanManager: BackupLanManager,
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
            val profileRepository = ProfileRepositoryImpl(
                store = store,
                appVersion = BuildConfig.VERSION_NAME,
                log = log,
                wipeAdditionalUserData = {
                    SearchHistoryPrefs(context.applicationContext).clear()
                },
            )
            val historyRepository = HistoryRepositoryImpl(store = store, log = log)
            val favoritesRepository = FavoritesRepositoryImpl(store = store, log = log)
            val activityRepository = ActivityRepositoryImpl(store = store, log = log)
            val settingsRepository = SettingsRepositoryImpl(store = store, log = log)
            val playbackProgressRepository = PlaybackProgressRepository(
                dao = database.playbackProgressDao(),
                onSaved = { progress -> historyRepository.recordPlayback(progress) },
            )
            val backupLanManager = AndroidBackupLanManager(context.applicationContext)
            return ProfileEnvironment(
                profileRepository = profileRepository,
                favoritesRepository = favoritesRepository,
                historyRepository = historyRepository,
                activityRepository = activityRepository,
                settingsRepository = settingsRepository,
                playbackProgressRepository = playbackProgressRepository,
                backupLanManager = backupLanManager,
            )
        }
    }
}
