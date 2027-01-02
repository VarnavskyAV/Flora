package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupCodec
import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupException
import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupSnapshot
import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.entity.SettingsEntity
import com.alaka_ala.flora.data.profile.local.entity.UserProfileEntity
import com.alaka_ala.flora.data.profile.local.entity.WatchHistoryEntity
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.ActivityAggregator
import com.alaka_ala.flora.domain.profile.WatchCompletion
import com.alaka_ala.flora.domain.profile.model.ExportSummary
import com.alaka_ala.flora.domain.profile.model.ImportPreview
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.ImportSummary
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.PROFILE_SCHEMA_VERSION
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOperationError
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.ProfileStorageInfo
import com.alaka_ala.flora.domain.profile.model.SearchHistoryEntry
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepositoryImpl(
    private val store: ProfileStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val appVersion: String = "unknown",
    private val log: ProfileLog = AndroidProfileLog,
    private val preferencesStore: ProfilePreferencesStore = InMemoryProfilePreferencesStore(),
    private val wipeAdditionalUserData: suspend () -> Unit = {},
    private val defaultNickname: String = ProfileRules.DEFAULT_NICKNAME,
) : ProfileRepository {

    private val userId = LOCAL_USER_ID
    private val codec = ProfileBackupCodec()

    override fun observeProfile(): Flow<UserProfile?> =
        store.userProfileDao.observe(userId).map { it?.toDomain() }

    override suspend fun ensureProfile(): UserProfile {
        val timestamp = now()
        val dao = store.userProfileDao
        if (dao.get(userId) == null) {
            dao.insertIgnore(defaultProfile(timestamp))
        }
        if (store.settingsDao.get(userId) == null) {
            store.settingsDao.upsert(defaultSettings(timestamp))
        }
        dao.touchLogin(userId, timestamp, PROFILE_SCHEMA_VERSION)
        log.action("profile_login")
        return checkNotNull(dao.get(userId)).toDomain()
    }

    override suspend fun getProfile(): UserProfile? =
        store.userProfileDao.get(userId)?.toDomain()

    override suspend fun updateNickname(nickname: String): ProfileOutcome<UserProfile> {
        val normalized = ProfileRules.normalizeNickname(nickname)
            ?: return failure(ProfileFailure.INVALID_NICKNAME)
        return ioOutcome {
            val updated = store.transaction {
                val existing = store.userProfileDao.get(userId)
                    ?: throw ProfileBackupException(ProfileFailure.NOT_FOUND, "profile")
                val timestamp = now()
                val entity = existing.copy(
                    nickname = normalized,
                    updatedAt = timestamp,
                    schemaVersion = PROFILE_SCHEMA_VERSION,
                )
                store.userProfileDao.update(entity)
                entity.toDomain()
            }
            log.action("profile_nickname_update")
            ProfileOutcome.Success(updated)
        }
    }

    override suspend fun updateAvatar(avatarUri: String?): ProfileOutcome<UserProfile> {
        val normalized = avatarUri?.trim()?.takeIf { it.isNotEmpty() }
        if (normalized != null && normalized.length > 2048) {
            return failure(ProfileFailure.VALIDATION_FAILED, "avatar")
        }
        return ioOutcome {
            val updated = store.transaction {
                val existing = store.userProfileDao.get(userId)
                    ?: throw ProfileBackupException(ProfileFailure.NOT_FOUND, "profile")
                val entity = existing.copy(
                    avatarUri = normalized,
                    updatedAt = now(),
                    schemaVersion = PROFILE_SCHEMA_VERSION,
                )
                store.userProfileDao.update(entity)
                entity.toDomain()
            }
            log.action("profile_avatar_update")
            ProfileOutcome.Success(updated)
        }
    }

    override suspend fun deleteAllData(confirmation: String): ProfileOutcome<Unit> {
        if (confirmation != ProfileRules.DELETE_CONFIRMATION) {
            return failure(ProfileFailure.CONFIRMATION_REQUIRED)
        }
        return ioOutcome {
            store.transaction {
                store.favoriteItemDao.deleteAll(userId)
                store.watchHistoryDao.deleteAll(userId)
                store.appSessionDao.deleteAll(userId)
                store.activityEventDao.deleteAll(userId)
                store.settingsDao.delete(userId)
                store.userProfileDao.delete(userId)
                store.playbackProgressDao.clearAll()
                preferencesStore.clearAllPreferences()
                store.clearLegacyBookmarks()
                val timestamp = now()
                store.userProfileDao.insertIgnore(defaultProfile(timestamp))
                store.settingsDao.upsert(defaultSettings(timestamp))
            }
            try {
                // Исторические данные вне основной БД (например, история поиска).
                wipeAdditionalUserData()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (t: Throwable) {
                // База уже очищена; ошибку дополнительного хранилища только логируем.
                log.error("profile_wipe_additional", t)
            }
            log.action("profile_wipe_complete")
            ProfileOutcome.Success(Unit)
        }
    }

    override suspend fun exportProfile(): ProfileOutcome<ProfileExport> = ioOutcome {
        val exportedAt = now()
        val snapshot = store.transaction { readSnapshot(exportedAt) }
        val encoded = codec.encode(snapshot, exportedAt, appVersion)
        val summary = ExportSummary(
            favoritesCount = snapshot.favorites.size,
            historyCount = snapshot.watchHistory.size,
            sessionsCount = snapshot.sessions.size,
            eventsCount = snapshot.events.size,
            resumePointsCount = snapshot.resumePoints.size,
        )
        val fileName = "flora-profile-" + FILE_TIME_FORMAT.format(Instant.ofEpochMilli(exportedAt)) + ".json"
        log.action(
            "profile_export",
            "favorites=${summary.favoritesCount} history=${summary.historyCount} " +
                "sessions=${summary.sessionsCount} events=${summary.eventsCount} " +
                "search=${snapshot.searchHistory.size}",
        )
        ProfileOutcome.Success(
            ProfileExport(
                fileName = fileName,
                json = encoded.json,
                exportedAt = exportedAt,
                summary = summary,
            )
        )
    }

    override suspend fun previewImport(json: String): ProfileOutcome<ImportPreview> =
        decodeOutcome {
            val decoded = codec.decode(json)
            val preview = store.transaction {
                val snapshot = decoded.snapshot
                val includesPreferences = decoded.schemaVersion >= 2
                val localFavorites = store.favoriteItemDao.getAll(userId).associateBy { it.key() }
                val localHistory = store.watchHistoryDao.getAll(userId).associateBy { it.key() }
                val localSessions = store.appSessionDao.getAll(userId).associateBy { it.key() }
                val localEvents = store.activityEventDao.getAll(userId).map { it.eventId }.toSet()
                val localSearch = preferencesStore.getSearchHistory()
                val localSearchKeys = localSearch.map {
                    SearchHistoryRules.key(it.query)
                }.toSet()

                var favoritesToAdd = 0
                var favoritesToUpdate = 0
                snapshot.favorites.forEach { item ->
                    val incoming = item.copy(userId = userId).toEntity()
                    val existing = localFavorites[incoming.key()]
                    if (existing == null) favoritesToAdd++
                    else if (incoming.addedAt > existing.addedAt) favoritesToUpdate++
                }
                var historyToAdd = 0
                var historyToUpdate = 0
                snapshot.watchHistory.forEach { item ->
                    val incoming = item.copy(userId = userId).toEntity()
                    val existing = localHistory[incoming.key()]
                    if (existing == null) historyToAdd++
                    else if (incoming.lastWatchedAt > existing.lastWatchedAt) historyToUpdate++
                }
                val sessionsToAdd = snapshot.sessions.count {
                    it.copy(userId = userId).toEntity().key() !in localSessions
                }
                val eventsToAdd = snapshot.events.count { it.eventId !in localEvents }

                ImportPreview(
                    profileNickname = snapshot.profile.nickname,
                    profileCreatedAt = snapshot.profile.createdAt,
                    exportedAt = decoded.exportedAt,
                    sourceAppVersion = decoded.sourceAppVersion,
                    schemaVersion = decoded.schemaVersion,
                    checksumVerified = true,
                    favoriteRowsCount = snapshot.favorites.size,
                    activeFavoritesCount = snapshot.favorites.count { it.isFavorite },
                    historyCount = snapshot.watchHistory.size,
                    sessionsCount = snapshot.sessions.size,
                    eventsCount = snapshot.events.size,
                    resumePointsCount = snapshot.resumePoints.size,
                    favoritesToAdd = favoritesToAdd,
                    favoritesToUpdate = favoritesToUpdate,
                    historyToAdd = historyToAdd,
                    historyToUpdate = historyToUpdate,
                    sessionsToAdd = sessionsToAdd,
                    eventsToAdd = eventsToAdd,
                    searchQueriesCount = if (includesPreferences) snapshot.searchHistory.size else 0,
                    searchQueriesToAdd = if (includesPreferences) {
                        snapshot.searchHistory.count {
                            SearchHistoryRules.key(it.query) !in localSearchKeys
                        }
                    } else {
                        0
                    },
                    appearanceIncluded = includesPreferences,
                    onboardingIncluded = includesPreferences,
                    updatePreferencesIncluded = includesPreferences,
                )
            }
            ProfileOutcome.Success(preview)
        }

    override suspend fun importProfile(
        json: String,
        strategy: ImportStrategy,
    ): ProfileOutcome<ImportSummary> = decodeOutcome {
        val decoded = codec.decode(json)
        val includesPreferences = decoded.schemaVersion >= 2
        val snapshot = decoded.snapshot
            .closedOpenSessions(decoded.exportedAt)
            .applyCompletionRule()
        val summary = store.transaction {
            val timestamp = now()
            if (store.userProfileDao.get(userId) == null) {
                store.userProfileDao.insertIgnore(defaultProfile(timestamp))
            }
            val result = when (strategy) {
                ImportStrategy.REPLACE -> replaceWith(
                    snapshot = snapshot,
                    timestamp = timestamp,
                    includesPreferences = includesPreferences,
                )

                ImportStrategy.MERGE -> mergeInto(
                    snapshot = snapshot,
                    timestamp = timestamp,
                    mergePreferences = includesPreferences,
                )
            }
            store.clearLegacyBookmarks()
            result
        }
        log.action(
            "profile_import",
            "strategy=${strategy.name} favorites=${summary.favoritesApplied} " +
                "history=${summary.historyApplied} sessions=${summary.sessionsApplied} " +
                "events=${summary.eventsApplied} search=${summary.searchQueriesApplied} " +
                "preferences=${summary.preferencesApplied}",
        )
        ProfileOutcome.Success(summary)
    }

    override suspend fun storageInfo(): ProfileStorageInfo =
        ProfileStorageInfo(bytes = runCatching { store.databaseSizeBytes() }.getOrDefault(0L))

    private suspend fun replaceWith(
        snapshot: ProfileBackupSnapshot,
        timestamp: Long,
        includesPreferences: Boolean,
    ): ImportSummary {
        store.favoriteItemDao.deleteAll(userId)
        store.watchHistoryDao.deleteAll(userId)
        store.appSessionDao.deleteAll(userId)
        store.activityEventDao.deleteAll(userId)
        store.settingsDao.delete(userId)
        store.playbackProgressDao.clearAll()
        if (includesPreferences) {
            preferencesStore.clearAllPreferences()
            preferencesStore.replaceSearchHistory(snapshot.searchHistory)
            preferencesStore.saveAppearance(snapshot.appearance)
            preferencesStore.saveOnboarding(snapshot.onboarding)
            preferencesStore.saveUpdatePreferences(snapshot.updatePreferences)
        }

        val profile = snapshot.profile.copy(
            id = userId,
            schemaVersion = PROFILE_SCHEMA_VERSION,
        ).toEntity()
        store.userProfileDao.insertIgnore(profile)
        // insertIgnore не обновит запись, если профиль успел появиться между проверкой и вставкой.
        store.userProfileDao.update(profile)

        val favorites = snapshot.favorites.map { it.copy(userId = userId).toEntity() }
        val history = snapshot.watchHistory.map { it.copy(userId = userId).toEntity() }
        val sessions = snapshot.sessions.map { it.copy(userId = userId).toEntity() }
        val events = snapshot.events.map { it.copy(userId = userId).toEntity() }
        val resume = snapshot.resumePoints.map { it.toEntity() }

        store.favoriteItemDao.upsertAll(favorites)
        store.watchHistoryDao.upsertAll(history)
        store.appSessionDao.insertAll(sessions)
        store.activityEventDao.insertAll(events)
        store.playbackProgressDao.upsertAll(resume)
        store.settingsDao.upsertAll(listOf(snapshot.settings.copy(userId = userId).toEntity()))
        return ImportSummary(
            strategy = ImportStrategy.REPLACE,
            favoritesApplied = favorites.size,
            historyApplied = history.size,
            sessionsApplied = sessions.size,
            eventsApplied = events.size,
            resumePointsApplied = resume.size,
            searchQueriesApplied = if (includesPreferences) snapshot.searchHistory.size else 0,
            preferencesApplied = if (includesPreferences) 3 else 0,
        )
    }

    private suspend fun mergeInto(
        snapshot: ProfileBackupSnapshot,
        timestamp: Long,
        mergePreferences: Boolean,
    ): ImportSummary {
        val localProfile = store.userProfileDao.get(userId)
        val incomingProfile = snapshot.profile
        if (localProfile == null || incomingProfile.updatedAt > localProfile.updatedAt) {
            val merged = incomingProfile.copy(
                id = userId,
                lastLoginAt = maxOf(incomingProfile.lastLoginAt, localProfile?.lastLoginAt ?: 0L),
                schemaVersion = PROFILE_SCHEMA_VERSION,
            ).toEntity()
            if (localProfile == null) store.userProfileDao.insertIgnore(merged)
            store.userProfileDao.update(merged)
        } else if (incomingProfile.lastLoginAt > localProfile.lastLoginAt) {
            // Вход не меняет поля профиля, но более поздний lastLoginAt полезен
            // для синхронизации и не должен зависеть от свежести никнейма.
            store.userProfileDao.update(
                localProfile.copy(lastLoginAt = incomingProfile.lastLoginAt)
            )
        }

        var favoritesApplied = 0
        val localFavorites = store.favoriteItemDao.getAll(userId).associateBy { it.key() }.toMutableMap()
        snapshot.favorites.forEach { item ->
            val incoming = item.copy(userId = userId).toEntity()
            val existing = localFavorites[incoming.key()]
            if (existing == null || incoming.addedAt > existing.addedAt) {
                store.favoriteItemDao.upsert(incoming)
                localFavorites[incoming.key()] = incoming
                favoritesApplied++
            }
        }

        var historyApplied = 0
        val localHistory = store.watchHistoryDao.getAll(userId).associateBy { it.key() }.toMutableMap()
        snapshot.watchHistory.forEach { item ->
            val incoming = item.copy(userId = userId).toEntity()
            val existing = localHistory[incoming.key()]
            if (existing == null || incoming.lastWatchedAt > existing.lastWatchedAt) {
                store.watchHistoryDao.upsert(incoming)
                localHistory[incoming.key()] = incoming
                historyApplied++
            }
        }

        var sessionsApplied = 0
        val localSessions = store.appSessionDao.getAll(userId).associateBy { it.key() }.toMutableMap()
        snapshot.sessions.forEach { item ->
            val incoming = item.copy(userId = userId).toEntity()
            val existing = localSessions[incoming.key()]
            if (existing == null || incoming.isNewerThan(existing)) {
                store.appSessionDao.insert(incoming)
                localSessions[incoming.key()] = incoming
                sessionsApplied++
            }
        }

        val localEvents = store.activityEventDao.getAll(userId).map { it.eventId }.toMutableSet()
        var eventsApplied = 0
        snapshot.events.forEach { item ->
            if (localEvents.add(item.eventId)) {
                store.activityEventDao.insert(item.copy(userId = userId).toEntity())
                eventsApplied++
            }
        }

        val localSettings = store.settingsDao.get(userId)
        val incomingSettings = snapshot.settings
        if (localSettings == null || incomingSettings.updatedAt > localSettings.updatedAt) {
            store.settingsDao.upsert(incomingSettings.copy(userId = userId).toEntity())
        }

        var resumeApplied = 0
        val localResume = store.playbackProgressDao.getAll().associateBy { it.movieId }.toMutableMap()
        snapshot.resumePoints.forEach { item ->
            val incoming = item.toEntity()
            val existing = localResume[incoming.movieId]
            if (existing == null || incoming.updatedAt > existing.updatedAt) {
                store.playbackProgressDao.upsert(incoming)
                localResume[incoming.movieId] = incoming
                resumeApplied++
            }
        }

        var searchApplied = 0
        var preferencesApplied = 0
        if (mergePreferences) {
            val searchResult = mergeSearchHistory(
                local = preferencesStore.getSearchHistory(),
                incoming = snapshot.searchHistory,
            )
            if (searchResult.changed) {
                preferencesStore.replaceSearchHistory(searchResult.entries)
                searchApplied = searchResult.applied
            }

            val localAppearance = preferencesStore.getAppearance()
            if (snapshot.appearance.updatedAt > localAppearance.updatedAt) {
                preferencesStore.saveAppearance(snapshot.appearance)
                preferencesApplied++
            }

            val localOnboarding = preferencesStore.getOnboarding()
            val mergedOnboarding = localOnboarding.copy(
                permissionsOnboardingShown = localOnboarding.permissionsOnboardingShown ||
                    snapshot.onboarding.permissionsOnboardingShown,
                updatedAt = maxOf(localOnboarding.updatedAt, snapshot.onboarding.updatedAt),
            )
            if (mergedOnboarding != localOnboarding) {
                preferencesStore.saveOnboarding(mergedOnboarding)
                preferencesApplied++
            }

            val localUpdates = preferencesStore.getUpdatePreferences()
            val mergedUpdates = localUpdates.copy(
                dismissedVersionCode = maxOf(
                    localUpdates.dismissedVersionCode,
                    snapshot.updatePreferences.dismissedVersionCode,
                ),
                updatedAt = maxOf(localUpdates.updatedAt, snapshot.updatePreferences.updatedAt),
            )
            if (mergedUpdates != localUpdates) {
                preferencesStore.saveUpdatePreferences(mergedUpdates)
                preferencesApplied++
            }
        }

        return ImportSummary(
            strategy = ImportStrategy.MERGE,
            favoritesApplied = favoritesApplied,
            historyApplied = historyApplied,
            sessionsApplied = sessionsApplied,
            eventsApplied = eventsApplied,
            resumePointsApplied = resumeApplied,
            searchQueriesApplied = searchApplied,
            preferencesApplied = preferencesApplied,
        )
    }

    private data class SearchMergeResult(
        val entries: List<SearchHistoryEntry>,
        val applied: Int,
        val changed: Boolean,
    )

    /**
     * Объединяет поисковые запросы по нормализованному тексту, сохраняя более
     * свежее время использования. Итоговый список снова ограничен десятью
     * последними запросами.
     */
    private fun mergeSearchHistory(
        local: List<SearchHistoryEntry>,
        incoming: List<SearchHistoryEntry>,
    ): SearchMergeResult {
        val merged = LinkedHashMap<String, SearchHistoryEntry>()
        local.forEach { entry ->
            merged[SearchHistoryRules.key(entry.query)] = entry
        }
        var applied = 0
        var changed = false
        incoming.forEach { entry ->
            val key = SearchHistoryRules.key(entry.query)
            val existing = merged[key]
            if (existing == null || entry.lastUsedAt > existing.lastUsedAt) {
                if (existing != entry) changed = true
                merged[key] = entry
                applied++
            }
        }
        val ordered = merged.values
            .sortedWith(
                compareByDescending<SearchHistoryEntry> { it.lastUsedAt }
                    .thenBy { SearchHistoryRules.key(it.query) }
            )
            .take(SearchHistoryRules.MAX_ITEMS)
        if (ordered != local) changed = true
        return SearchMergeResult(entries = ordered, applied = applied, changed = changed)
    }

    /**
     * Открытая foreground-сессия попадает в файл уже завершённой на момент
     * экспорта. Иначе после импорта она продолжала бы «идти» в статистике.
     */
    private fun ProfileBackupSnapshot.closedOpenSessions(timestamp: Long): ProfileBackupSnapshot =
        copy(
            sessions = sessions.map { session ->
                if (session.endedAt != null) {
                    session
                } else {
                    val duration = ActivityAggregator.effectiveDurationSeconds(session, timestamp)
                    session.copy(
                        endedAt = session.startedAt + duration * 1_000L,
                        durationSeconds = duration,
                    )
                }
            }
        )

    /**
     * Старые резервные копии могли хранить фильм с прогрессом >95% как started.
     * Приводим историю и техническую точку к действующему правилу просмотра.
     */
    private fun ProfileBackupSnapshot.applyCompletionRule(): ProfileBackupSnapshot = copy(
        watchHistory = watchHistory.map { entry ->
            val completed = WatchCompletion.isCompleted(
                mediaType = entry.type,
                positionMs = entry.progressSeconds * 1_000L,
                durationMs = entry.totalDurationSeconds * 1_000L,
                finishedByPlayer = entry.status == WatchStatus.COMPLETED,
            )
            if (completed) entry.copy(status = WatchStatus.COMPLETED) else entry
        },
        resumePoints = resumePoints.map { point ->
            val completed = WatchCompletion.isCompleted(
                mediaType = point.type,
                positionMs = point.positionMs,
                durationMs = point.durationMs,
                finishedByPlayer = point.isFinished,
            )
            if (point.isFinished == completed) point else point.copy(isFinished = completed)
        },
    )

    private suspend fun readSnapshot(timestamp: Long): ProfileBackupSnapshot {
        val profile = store.userProfileDao.get(userId)
            ?: throw ProfileBackupException(ProfileFailure.NOT_FOUND, "profile")
        return ProfileBackupSnapshot(
            profile = profile.toDomain(),
            favorites = store.favoriteItemDao.getAll(userId).map { it.toDomain() },
            watchHistory = store.watchHistoryDao.getAll(userId).map { it.toDomain() },
            sessions = store.appSessionDao.getAll(userId).map { it.toDomain() },
            events = store.activityEventDao.getAll(userId).map { it.toDomain() },
            settings = store.settingsDao.get(userId)?.toDomain()
                ?: defaultSettings(timestamp).toDomain(),
            resumePoints = store.playbackProgressDao.getAll().map { it.toDomain() },
            searchHistory = preferencesStore.getSearchHistory(),
            appearance = preferencesStore.getAppearance(),
            onboarding = preferencesStore.getOnboarding(),
            updatePreferences = preferencesStore.getUpdatePreferences(),
        ).closedOpenSessions(timestamp).applyCompletionRule()
    }

    private fun defaultProfile(timestamp: Long): UserProfileEntity = UserProfileEntity(
        id = userId,
        nickname = defaultNickname,
        avatarUri = null,
        createdAt = timestamp,
        lastLoginAt = timestamp,
        updatedAt = timestamp,
        schemaVersion = PROFILE_SCHEMA_VERSION,
    )

    private fun defaultSettings(timestamp: Long): SettingsEntity = SettingsEntity(
        userId = userId,
        theme = ProfileRules.DEFAULT_THEME,
        language = ProfileRules.DEFAULT_LANGUAGE,
        autoDeleteHistoryDays = 0,
        updatedAt = timestamp,
    )

    private fun failure(reason: ProfileFailure, details: String? = null): ProfileOutcome.Failure =
        ProfileOutcome.Failure(ProfileOperationError(reason, details))

    private suspend fun <T> ioOutcome(block: suspend () -> ProfileOutcome<T>): ProfileOutcome<T> {
        return try {
            block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("profile_storage", t)
            failure(ProfileFailure.IO_ERROR)
        }
    }

    private suspend fun <T> decodeOutcome(block: suspend () -> ProfileOutcome<T>): ProfileOutcome<T> {
        return try {
            block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (e: ProfileBackupException) {
            log.action("profile_backup_rejected", e.failure.name)
            failure(e.failure, e.details)
        } catch (t: Throwable) {
            log.error("profile_backup", t)
            failure(ProfileFailure.IO_ERROR)
        }
    }

    private fun FavoriteItemEntity.key(): String = "$filmId|$type"
    private fun WatchHistoryEntity.key(): String = "$filmId|$type"
    private fun AppSessionEntity.key(): String = "$userId|$sessionId"

    private fun AppSessionEntity.isNewerThan(other: AppSessionEntity): Boolean {
        val thisRank = endedAt ?: startedAt + durationSeconds * 1_000L
        val otherRank = other.endedAt ?: other.startedAt + other.durationSeconds * 1_000L
        return thisRank > otherRank || (thisRank == otherRank && durationSeconds > other.durationSeconds)
    }

    private companion object {
        val FILE_TIME_FORMAT: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneId.systemDefault())
    }
}
