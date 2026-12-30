package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOperationError
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepositoryImpl(
    private val store: ProfileStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: ProfileLog = AndroidProfileLog,
) : SettingsRepository {

    private val userId = LOCAL_USER_ID

    override fun observeSettings(): Flow<UserSettings> =
        store.settingsDao.observe(userId).map { it?.toDomain() ?: defaultSettings() }

    override suspend fun getSettings(): UserSettings =
        store.settingsDao.get(userId)?.toDomain() ?: defaultSettings()

    override suspend fun setTheme(theme: String): ProfileOutcome<UserSettings> {
        val normalized = theme.trim().lowercase()
        if (normalized.isBlank() || normalized.length > 32) {
            return failure(ProfileFailure.VALIDATION_FAILED, "theme")
        }
        return update { it.copy(theme = normalized) }
    }

    override suspend fun setLanguage(language: String): ProfileOutcome<UserSettings> {
        val normalized = language.trim().lowercase()
        if (normalized.length !in 2..16) {
            return failure(ProfileFailure.VALIDATION_FAILED, "language")
        }
        return update { it.copy(language = normalized) }
    }

    override suspend fun setAutoDeleteHistoryDays(days: Int): ProfileOutcome<UserSettings> {
        if (days !in ProfileRules.autoDeleteOptions) {
            return failure(ProfileFailure.VALIDATION_FAILED, "autoDeleteHistoryDays")
        }
        val outcome = update { it.copy(autoDeleteHistoryDays = days) }
        if (outcome is ProfileOutcome.Success) {
            val removed = pruneExpiredHistory()
            log.action("auto_delete_set", "days=$days removed=$removed")
        }
        return outcome
    }

    override suspend fun pruneExpiredHistory(): Int {
        val settings = getSettings()
        val days = settings.autoDeleteHistoryDays
        if (days <= 0) return 0
        val threshold = now() - days.toLong() * 24L * 60L * 60L * 1_000L
        return try {
            store.transaction {
                val stale = store.watchHistoryDao.getOlderThan(userId, threshold)
                stale.forEach { row ->
                    store.watchHistoryDao.delete(userId, row.filmId, row.type)
                    store.playbackProgressDao.delete(row.filmId.toString())
                }
                stale.size
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("history_prune", t)
            0
        }
    }

    private suspend fun update(transform: (UserSettings) -> UserSettings): ProfileOutcome<UserSettings> {
        return try {
            val updated = store.transaction {
                val current = store.settingsDao.get(userId)?.toDomain() ?: defaultSettings()
                val entity = transform(current).copy(
                    userId = userId,
                    updatedAt = now(),
                ).toEntity()
                store.settingsDao.upsert(entity)
                entity.toDomain()
            }
            log.action("settings_update")
            ProfileOutcome.Success(updated)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("settings_update", t)
            failure(ProfileFailure.IO_ERROR)
        }
    }

    private fun defaultSettings(): UserSettings = UserSettings(
        userId = userId,
        theme = ProfileRules.DEFAULT_THEME,
        language = ProfileRules.DEFAULT_LANGUAGE,
        autoDeleteHistoryDays = 0,
        updatedAt = 0L,
    )

    private fun failure(reason: ProfileFailure, details: String? = null): ProfileOutcome.Failure =
        ProfileOutcome.Failure(ProfileOperationError(reason, details))
}
