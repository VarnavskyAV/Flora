package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.model.ExportSummary
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRepositoryImplTest {

    @Test
    fun exportReplaceImport_roundTripsIdenticalState() = runBlocking {
        val h = Harness()
        val start = h.clock.value
        h.profileRepository.ensureProfile()
        h.profileRepository.updateNickname("Аня")
        h.favoritesRepository.addFavorite(
            FavoriteItem(
                filmId = 1,
                type = MediaTypes.MOVIE,
                title = "Интерстеллар",
                posterUrl = "https://example.test/poster/1.jpg",
                addedAt = start + 1_000L,
                genres = listOf("Фантастика", "Драма"),
            )
        )
        h.historyRepository.saveProgress(
            WatchHistory(
                filmId = 6,
                type = MediaTypes.MOVIE,
                title = "Солярис",
                posterUrl = "https://example.test/poster/6.jpg",
                progressSeconds = 5_400L,
                totalDurationSeconds = 5_400L,
                lastWatchedAt = start + 2_000L,
                status = WatchStatus.COMPLETED,
                genres = listOf("Драма"),
            )
        )
        h.progressRepository.save(
            PlaybackProgress(
                movieId = "5",
                title = "Дюна",
                type = "SERIES",
                posterUrl = "https://example.test/poster/5.jpg",
                sourceId = "collapse",
                sourceTitle = "Collapse",
                translation = "Дубляж",
                seasonNumber = 1,
                episodeNumber = 2,
                positionMs = 30_500L,
                durationMs = 900_000L,
                subtitleKey = null,
                audioTrackIndex = 0,
                wasPlaying = false,
                isFinished = false,
            )
        )
        h.settingsRepository.setTheme("dark")
        h.settingsRepository.setLanguage("ru")
        h.settingsRepository.setAutoDeleteHistoryDays(90)

        val activity = h.activityRepository("session-1", "event-open", "event-view")
        h.clock.value = start + 60_000L
        activity.startSession()
        h.clock.value = start + 185_000L
        activity.touchSession()
        h.clock.value = start + 190_000L
        activity.endSession()
        activity.recordEvent("view_film", mapOf("filmId" to "1"))

        h.clock.value = start + 1_000_000L
        val first = h.profileRepository.exportProfile().requireSuccess()
        assertEquals(
            ExportSummary(
                favoritesCount = 1,
                historyCount = 2,
                sessionsCount = 1,
                eventsCount = 2,
                resumePointsCount = 1,
            ),
            first.summary,
        )

        // Меняем состояние, чтобы replace действительно что-то заменял.
        h.profileRepository.updateNickname("Временный")
        h.favoritesRepository.addFavorite(
            FavoriteItem(
                filmId = 7,
                title = "Лишний фильм",
                addedAt = h.clock.value,
            )
        )
        h.historyRepository.saveProgress(
            WatchHistory(
                filmId = 8,
                title = "Лишняя история",
                progressSeconds = 10,
                totalDurationSeconds = 100,
                lastWatchedAt = h.clock.value,
            )
        )
        h.store.legacyBookmarkRows = 5

        val imported = h.profileRepository.importProfile(first.json, ImportStrategy.REPLACE)
            .requireSuccess()
        assertEquals(ImportStrategy.REPLACE, imported.strategy)
        assertEquals(0, h.store.legacyBookmarkRows)

        val second = h.profileRepository.exportProfile().requireSuccess()
        assertEquals(first.json, second.json)
        assertEquals(first.summary, second.summary)
        assertNotNull(h.store.playbackProgressDao.getById("5"))
        assertEquals("Аня", h.profileRepository.getProfile()?.nickname)
    }

    @Test
    fun wipe_requiresExactConfirmation_andClearsEverything() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        h.profileRepository.updateNickname("Аня")
        h.favoritesRepository.addFavorite(FavoriteItem(filmId = 10, title = "Фильм", addedAt = 1000L))
        h.historyRepository.saveProgress(
            WatchHistory(
                filmId = 10,
                title = "Фильм",
                progressSeconds = 100,
                totalDurationSeconds = 1000,
                lastWatchedAt = 1000L,
                genres = listOf("Драма"),
            )
        )
        h.progressRepository.save(PlaybackProgress(movieId = "10", title = "Фильм", positionMs = 100_000L))
        h.activityRepository("session-wipe", "event-wipe").startSession()
        h.settingsRepository.setTheme("dark")
        h.store.legacyBookmarkRows = 3

        val refused = h.profileRepository.deleteAllData("удалить")
        assertTrue(refused is ProfileOutcome.Failure)
        assertEquals(
            ProfileFailure.CONFIRMATION_REQUIRED,
            (refused as ProfileOutcome.Failure).error.reason,
        )
        assertFalse(h.store.favoriteItemDao.getAll(LOCAL_USER_ID).isEmpty())
        assertEquals(3, h.store.legacyBookmarkRows)

        h.clock.value += 50_000L
        h.profileRepository.deleteAllData("УДАЛИТЬ").requireSuccess()

        val profile = h.profileRepository.getProfile()!!
        assertEquals("Зритель", profile.nickname)
        assertEquals(h.clock.value, profile.createdAt)
        assertEquals(h.clock.value, profile.lastLoginAt)
        assertNull(profile.avatarUri)
        assertTrue(h.store.favoriteItemDao.getAll(LOCAL_USER_ID).isEmpty())
        assertTrue(h.store.watchHistoryDao.getAll(LOCAL_USER_ID).isEmpty())
        assertTrue(h.store.appSessionDao.getAll(LOCAL_USER_ID).isEmpty())
        assertTrue(h.store.activityEventDao.getAll(LOCAL_USER_ID).isEmpty())
        assertTrue(h.store.playbackProgressDao.getAll().isEmpty())
        assertEquals(0, h.store.legacyBookmarkRows)
        val settings = h.store.settingsDao.get(LOCAL_USER_ID)
        assertNotNull(settings)
        assertEquals("system", settings?.theme)
        assertEquals(0, settings?.autoDeleteHistoryDays)
    }

    @Test
    fun merge_keepsFresherLocalRows_andAddsRemoteOnes() = runBlocking {
        val local = Harness(clockValue = 10_000L)
        local.profileRepository.ensureProfile()
        local.clock.value = 20_000L
        local.profileRepository.updateNickname("Локальный")
        local.favoritesRepository.addFavorite(
            FavoriteItem(
                filmId = 1,
                title = "Фильм A",
                addedAt = 15_000L,
                genres = listOf("Драма"),
            )
        )
        local.favoritesRepository.addFavorite(
            FavoriteItem(filmId = 2, title = "Фильм B", addedAt = 20_000L)
        )
        local.historyRepository.saveProgress(
            WatchHistory(
                filmId = 1,
                title = "Фильм A",
                progressSeconds = 5_000L,
                totalDurationSeconds = 10_000L,
                lastWatchedAt = 20_000L,
                status = WatchStatus.STARTED,
            )
        )
        local.settingsRepository.setTheme("dark")
        local.activityRepository("local-event").recordEvent("open_profile")

        val remote = Harness(clockValue = 1_500L)
        remote.profileRepository.ensureProfile()
        remote.favoritesRepository.addFavorite(
            FavoriteItem(filmId = 1, title = "Фильм A (старый)", addedAt = 1_000L)
        )
        remote.favoritesRepository.addFavorite(
            FavoriteItem(filmId = 3, title = "Фильм C", addedAt = 2_500L, genres = listOf("Триллер"))
        )
        // Мягко удалённое избранное должно перенестись как tombstone.
        remote.store.favoriteItemDao.upsert(
            FavoriteItemEntity(
                userId = LOCAL_USER_ID,
                filmId = 4,
                type = MediaTypes.MOVIE,
                title = "Фильм D",
                posterUrl = null,
                addedAt = 2_600L,
                isFavorite = false,
                genresJson = null,
            )
        )
        remote.historyRepository.saveProgress(
            WatchHistory(
                filmId = 1,
                title = "Фильм A (старый)",
                progressSeconds = 100L,
                totalDurationSeconds = 10_000L,
                lastWatchedAt = 1_000L,
                status = WatchStatus.STARTED,
            )
        )
        remote.historyRepository.saveProgress(
            WatchHistory(
                filmId = 4,
                title = "Фильм D",
                progressSeconds = 800L,
                totalDurationSeconds = 800L,
                lastWatchedAt = 3_000L,
                status = WatchStatus.COMPLETED,
                genres = listOf("Драма"),
            )
        )
        remote.settingsRepository.setTheme("light")
        remote.clock.value = 1_800L
        remote.activityRepository("remote-event").recordEvent("view_film")
        remote.clock.value = 4_000L
        val remoteBackup = remote.profileRepository.exportProfile().requireSuccess()

        local.clock.value = 30_000L
        val preview = local.profileRepository.previewImport(remoteBackup.json).requireSuccess()
        assertTrue(preview.checksumVerified)
        assertEquals(2, preview.favoritesToAdd)
        assertEquals(0, preview.favoritesToUpdate)
        assertEquals(1, preview.historyToAdd)
        assertEquals(0, preview.historyToUpdate)
        assertEquals(1, preview.eventsToAdd)
        assertEquals(0, preview.sessionsToAdd)

        val summary = local.profileRepository.importProfile(
            remoteBackup.json,
            ImportStrategy.MERGE,
        ).requireSuccess()
        assertEquals(ImportStrategy.MERGE, summary.strategy)
        assertEquals(2, summary.favoritesApplied)
        assertEquals(1, summary.historyApplied)
        assertEquals(0, summary.sessionsApplied)
        assertEquals(1, summary.eventsApplied)

        assertEquals("Локальный", local.profileRepository.getProfile()?.nickname)
        val allFavorites = local.store.favoriteItemDao.getAll(LOCAL_USER_ID).associateBy { it.filmId }
        assertEquals(15_000L, allFavorites.getValue(1).addedAt)
        assertEquals(20_000L, allFavorites.getValue(2).addedAt)
        assertEquals(2_500L, allFavorites.getValue(3).addedAt)
        assertFalse(allFavorites.getValue(4).isFavorite)

        val allHistory = local.store.watchHistoryDao.getAll(LOCAL_USER_ID).associateBy { it.filmId }
        assertEquals(5_000L, allHistory.getValue(1).progressSeconds)
        assertEquals(800L, allHistory.getValue(4).progressSeconds)
        assertEquals("completed", allHistory.getValue(4).status)

        val localEvents = local.store.activityEventDao.getAll(LOCAL_USER_ID).map { it.eventId }
        assertEquals(2, localEvents.size)
        assertTrue(localEvents.contains("local-event"))
        assertTrue(localEvents.contains("remote-event"))
        assertEquals("dark", local.store.settingsDao.get(LOCAL_USER_ID)?.theme)
    }

    @Test
    fun import_rejectsChecksumTamperingFutureSchemaAndBrokenJson() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        h.profileRepository.updateNickname("Аня")
        val backup = h.profileRepository.exportProfile().requireSuccess()
        val gson = Gson()
        val root = JsonParser.parseString(backup.json).asJsonObject
        val data = root.getAsJsonObject("data")
        val profile = data.getAsJsonObject("profile")

        profile.addProperty("nickname", "Взлом")
        val tampered = h.profileRepository.previewImport(gson.toJson(root))
        assertEquals(
            ProfileFailure.CHECKSUM_MISMATCH,
            (tampered as ProfileOutcome.Failure).error.reason,
        )

        val futureRoot = JsonParser.parseString(backup.json).asJsonObject
        futureRoot.addProperty("schemaVersion", 999)
        val future = h.profileRepository.previewImport(gson.toJson(futureRoot))
        assertEquals(
            ProfileFailure.UNSUPPORTED_SCHEMA_VERSION,
            (future as ProfileOutcome.Failure).error.reason,
        )

        val broken = h.profileRepository.previewImport("{not-json")
        assertEquals(
            ProfileFailure.INVALID_JSON,
            (broken as ProfileOutcome.Failure).error.reason,
        )

        val wrongFormatRoot = JsonParser.parseString(backup.json).asJsonObject
        wrongFormatRoot.addProperty("format", "other.app")
        val wrongFormat = h.profileRepository.previewImport(gson.toJson(wrongFormatRoot))
        assertEquals(
            ProfileFailure.INVALID_FORMAT,
            (wrongFormat as ProfileOutcome.Failure).error.reason,
        )
    }

    @Test
    fun export_closesActiveSessionSnapshot_andReplaceImportRoundTrips() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        val activity = h.activityRepository("active-session", "open-event")
        activity.startSession()
        h.clock.value += 125_000L

        val first = h.profileRepository.exportProfile().requireSuccess()
        val root = JsonParser.parseString(first.json).asJsonObject
        val session = root.getAsJsonObject("data")
            .getAsJsonArray("sessions")
            .single()
            .asJsonObject
        assertFalse(session.get("endedAt").isJsonNull)
        assertEquals(125L, session.get("durationSeconds").asLong)

        h.profileRepository.importProfile(first.json, ImportStrategy.REPLACE).requireSuccess()
        val importedSession = h.store.appSessionDao.getAll(LOCAL_USER_ID).single()
        assertEquals(125L, importedSession.durationSeconds)
        assertNotNull(importedSession.endedAt)

        val second = h.profileRepository.exportProfile().requireSuccess()
        assertEquals(first.json, second.json)
    }

    @Test
    fun ownBackupWithClockSkewBetweenCreatedAtAndLastLogin_isImportable() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        val original = h.store.userProfileDao.get(LOCAL_USER_ID)!!
        h.store.userProfileDao.update(
            original.copy(
                createdAt = original.createdAt + 5_000L,
                lastLoginAt = original.createdAt,
                updatedAt = original.createdAt,
            )
        )
        val backup = h.profileRepository.exportProfile().requireSuccess()
        val preview = h.profileRepository.previewImport(backup.json)
        assertTrue(preview is ProfileOutcome.Success)
        h.profileRepository.importProfile(backup.json, ImportStrategy.REPLACE).requireSuccess()
        assertEquals(original.createdAt + 5_000L, h.profileRepository.getProfile()?.createdAt)
    }

    @Test
    fun nickname_isValidated() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        assertEquals(
            ProfileFailure.INVALID_NICKNAME,
            (h.profileRepository.updateNickname(" я ") as ProfileOutcome.Failure).error.reason,
        )
        assertEquals("Зритель", h.profileRepository.getProfile()?.nickname)
        h.profileRepository.updateNickname("  Аня   Мария ").requireSuccess()
        assertEquals("Аня Мария", h.profileRepository.getProfile()?.nickname)
    }

    @Test
    fun wipe_alsoClearsRegisteredAdditionalUserData() = runBlocking {
        val store = FakeProfileStore()
        var additionalWipes = 0
        val repository = ProfileRepositoryImpl(
            store = store,
            now = { 1_700_000_000_000L },
            appVersion = "1.3-test",
            log = SilentLog,
            wipeAdditionalUserData = { additionalWipes++ },
        )
        repository.ensureProfile()
        repository.deleteAllData("УДАЛИТЬ").requireSuccess()
        assertEquals(1, additionalWipes)
    }

    private class Harness(clockValue: Long = 1_700_000_000_000L) {
        val store = FakeProfileStore()
        val clock = MutableClock(clockValue)
        val profileRepository = ProfileRepositoryImpl(
            store = store,
            now = { clock.value },
            appVersion = "1.3-test",
            log = SilentLog,
        )
        val favoritesRepository = FavoritesRepositoryImpl(store, { clock.value }, SilentLog)
        val historyRepository = HistoryRepositoryImpl(store, { clock.value }, SilentLog)
        val settingsRepository = SettingsRepositoryImpl(store, { clock.value }, SilentLog)
        val progressRepository = PlaybackProgressRepository(
            dao = store.playbackProgressDao,
            now = { clock.value },
            onSaved = { historyRepository.recordPlayback(it) },
        )

        fun activityRepository(vararg ids: String): ActivityRepositoryImpl {
            val queue = ArrayDeque(ids.toList())
            return ActivityRepositoryImpl(
                store = store,
                now = { clock.value },
                newId = { queue.removeFirst() },
                zone = { ZoneOffset.UTC },
                log = SilentLog,
            )
        }
    }

    private class MutableClock(var value: Long)

    private object SilentLog : ProfileLog {
        override fun action(name: String, details: String?) = Unit
        override fun error(name: String, throwable: Throwable?) = Unit
    }

    private fun <T> ProfileOutcome<T>.requireSuccess(): T {
        assertTrue("Ожидался Success, получено $this", this is ProfileOutcome.Success)
        return (this as ProfileOutcome.Success).value
    }
}
