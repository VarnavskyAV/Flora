package com.alaka_ala.flora.data.account.flora

import com.alaka_ala.flora.data.profile.local.ActivityRepositoryImpl
import com.alaka_ala.flora.data.profile.local.AppearanceRepositoryImpl
import com.alaka_ala.flora.data.profile.local.FakeProfileStore
import com.alaka_ala.flora.data.profile.local.FavoritesRepositoryImpl
import com.alaka_ala.flora.data.profile.local.HistoryRepositoryImpl
import com.alaka_ala.flora.data.profile.local.InMemoryProfilePreferencesStore
import com.alaka_ala.flora.data.profile.local.ProfileLog
import com.alaka_ala.flora.data.profile.local.ProfileRepositoryImpl
import com.alaka_ala.flora.data.profile.local.SettingsRepositoryImpl
import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupCodec
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.google.gson.JsonParser
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerProfileBackupMapperTest {

    private class Harness {
        var now = 1_900_000_000_000L
        val store = FakeProfileStore()
        val preferences = InMemoryProfilePreferencesStore()
        val log = object : ProfileLog {
            override fun action(name: String, details: String?) = Unit
            override fun error(name: String, throwable: Throwable?) = Unit
        }
        val profileRepository = ProfileRepositoryImpl(
            store = store,
            now = { now },
            appVersion = "test",
            log = log,
            preferencesStore = preferences,
        )
        val favoritesRepository = FavoritesRepositoryImpl(store, { now }, log)
        val historyRepository = HistoryRepositoryImpl(store, { now }, log)
        val settingsRepository = SettingsRepositoryImpl(store, { now }, log)
        val appearanceRepository = AppearanceRepositoryImpl(preferences, { now }, log)
        val progressRepository = PlaybackProgressRepository(
            dao = store.playbackProgressDao,
            now = { now },
            onSaved = { historyRepository.recordPlayback(it) },
        )
        private val eventIds = ArrayDeque(listOf("event-local-1", "event-shared"))
        val activityRepository = ActivityRepositoryImpl(
            store = store,
            now = { now },
            newId = { eventIds.removeFirst() },
            zone = { ZoneOffset.UTC },
            log = log,
        )
        val mapper = ServerProfileBackupMapper()

        suspend fun mergeFromServer(
            exportJson: String,
            settingsUpdatedAt: Long,
            appearanceUpdatedAt: Long,
        ) {
            val context = ServerMergeContext(
                localProfile = profileRepository.getProfile(),
                localFavorites = favoritesRepository.observeFavorites().first()
                    .associateBy { favoriteMergeKey(it.filmId, it.type) },
                localHistory = historyRepository.observeHistory().first()
                    .associateBy { historyMergeKey(it.filmId, it.type) },
                localResumes = progressRepository.getAll().associateBy { it.movieId },
                localSettings = settingsRepository.getSettings(),
                localAppearance = appearanceRepository.getAppearance(),
            )
            val snapshot = mapper.toBackupSnapshot(
                export = JsonParser.parseString(exportJson).asJsonObject,
                settingsUpdatedAt = settingsUpdatedAt,
                appearanceUpdatedAt = appearanceUpdatedAt,
                context = context,
                exportedAtFallback = now,
            )
            val encoded = ProfileBackupCodec().encode(snapshot, now, "test")
            val preview = profileRepository.previewImport(encoded.json)
            assertTrue("preview failed: $preview", preview is ProfileOutcome.Success)
            val imported = profileRepository.importProfile(encoded.json, ImportStrategy.MERGE)
            assertTrue("merge failed: $imported", imported is ProfileOutcome.Success)
        }
    }

    @Test
    fun serverExport_mergesNewerRemoteRecords_andKeepsLocalNewerOnes() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        h.profileRepository.updateNickname("Локальный")

        // Точка продолжения сохранена раньше серверной — серверная должна победить,
        // но локальные технические поля плеера при этом нужно сохранить.
        h.now = 1_750_000_000_000L
        h.progressRepository.save(
            PlaybackProgress(
                movieId = "1",
                title = "Локальная точка",
                type = "MOVIE",
                posterUrl = "https://local/1.jpg",
                sourceId = "collapse",
                sourceTitle = "Collapse",
                translationIndex = 2,
                seasonNumber = 1,
                episodeNumber = 2,
                positionMs = 100L,
                durationMs = 1_000L,
                subtitleKey = "sub",
                audioTrackIndex = 1,
            )
        )

        h.now = 1_900_000_000_000L
        h.historyRepository.saveProgress(
            WatchHistory(
                filmId = 1,
                title = "Локальная история",
                progressSeconds = 500L,
                totalDurationSeconds = 600L,
                lastWatchedAt = h.now,
                status = WatchStatus.STARTED,
                genres = listOf("Драма"),
            )
        )
        h.favoritesRepository.addFavorite(
            FavoriteItem(
                filmId = 1,
                title = "Локальный фильм",
                addedAt = h.now,
                genres = listOf("Драма"),
            )
        )
        h.settingsRepository.setAutoDeleteHistoryDays(90)
        h.appearanceRepository.updateAppearance(
            ProfileAppearance(
                themeMode = "DARK",
                primaryArgb = 0xFF8BAF28L,
                secondaryArgb = 0xFF8BAF28L,
                backgroundArgb = 0xFF191919L,
                playerSelectedArgb = 0xFFABCDEFL,
            )
        )
        h.activityRepository.recordEvent("view_film", mapOf("filmId" to "1"))
        h.activityRepository.recordEvent("add_favorite", mapOf("filmId" to "2"))
        h.preferences.addSearchQuery("локальный запрос", h.now)

        h.mergeFromServer(
            exportJson = SERVER_EXPORT,
            settingsUpdatedAt = 1_950_000_000_000L,
            appearanceUpdatedAt = 1_950_000_000_000L,
        )

        // Профиль остаётся локальным.
        assertEquals("Локальный", h.profileRepository.getProfile()?.nickname)

        // Локальное избранное и история новее серверных — не перезаписаны.
        val localFavorite = h.favoritesRepository.getByFilm(1)
        assertNotNull(localFavorite)
        assertEquals("Локальный фильм", localFavorite?.title)
        assertEquals(listOf("Драма"), localFavorite?.genres)

        val localHistory = h.historyRepository.get(1, "movie")
        assertNotNull(localHistory)
        assertEquals("Локальная история", localHistory?.title)
        assertEquals(500L, localHistory?.progressSeconds)

        // Серверные записи, которых не было локально, добавлены.
        val remoteFavorite = h.favoritesRepository.getByFilm(2)
        assertNotNull(remoteFavorite)
        assertEquals("Серверный новый", remoteFavorite?.title)
        assertEquals("series", remoteFavorite?.type)

        val remoteHistory = h.historyRepository.get(2, "series")
        assertNotNull(remoteHistory)
        assertEquals(WatchStatus.COMPLETED, remoteHistory?.status)

        // Точка продолжения: серверная позиция новее, технические поля локальные.
        val resume = h.progressRepository.get("1")
        assertNotNull(resume)
        assertEquals(1_200_000L, resume?.positionMs)
        assertEquals(3, resume?.seasonIndex)
        assertEquals(4, resume?.episodeIndex)
        assertEquals("Серверная точка", resume?.title)
        assertEquals("collapse", resume?.sourceId)
        assertEquals("sub", resume?.subtitleKey)
        assertEquals(1, resume?.audioTrackIndex)
        assertEquals(2, resume?.translationIndex)

        // Настройки: серверные тема/язык (новее) применяются, локальный срок
        // автоудаления не затирается.
        val settings = h.settingsRepository.getSettings()
        assertEquals("dark", settings.theme)
        assertEquals("en", settings.language)
        assertEquals(90, settings.autoDeleteHistoryDays)

        // Оформление: серверные цвета и тема, отсутствующий на сервере локальный
        // цвет плеера сохранён.
        val appearance = h.appearanceRepository.getAppearance()
        assertEquals("LIGHT", appearance.themeMode)
        assertEquals(0xFF112233L, appearance.primaryArgb)
        assertEquals(0xFF000000L, appearance.backgroundArgb)
        assertTrue(appearance.navSameAsBackground)
        assertEquals("SOLID", appearance.playerControlStyle)
        assertEquals(0xFFABCDEFL, appearance.playerSelectedArgb)

        // События: дубль по eventId не продублирован, серверное новое добавлено.
        val events = h.store.activityEventDao.getAll("local-default")
        assertEquals(3, events.size)
        assertTrue(events.any { it.eventId == "event-server" })
        assertEquals(
            setOf("event-local-1", "event-shared"),
            events.map { it.eventId }.filter { it != "event-server" }.toSet(),
        )

        // Сессия и поисковые запросы с сервера добавлены.
        assertTrue(h.store.appSessionDao.getAll("local-default").any { it.sessionId == "server-session" })
        val search = h.preferences.getSearchHistory().map { it.query }
        assertTrue("локальный запрос" in search)
        assertTrue("серверный запрос" in search)
        assertTrue("строчный запрос" in search)
        assertTrue("числовой запрос" in search)

        // Онбординг объединяется логическим ИЛИ, отложенная версия — максимумом.
        assertTrue(h.preferences.getOnboarding().permissionsOnboardingShown)
        assertEquals(12L, h.preferences.getUpdatePreferences().dismissedVersionCode)
    }

    @Test
    fun emptyServerAccount_doesNotEraseLocalData() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        h.favoritesRepository.addFavorite(
            FavoriteItem(filmId = 1, title = "Локальный фильм", addedAt = h.now),
        )
        h.historyRepository.saveProgress(
            WatchHistory(
                filmId = 1,
                title = "Локальная история",
                progressSeconds = 60L,
                totalDurationSeconds = 600L,
                lastWatchedAt = h.now,
            )
        )
        h.progressRepository.save(
            PlaybackProgress(movieId = "1", title = "Точка", positionMs = 60_000L, durationMs = 600_000L),
        )
        h.settingsRepository.setAutoDeleteHistoryDays(30)
        h.preferences.addSearchQuery("локальный запрос", h.now)

        h.mergeFromServer(
            exportJson = EMPTY_SERVER_EXPORT,
            settingsUpdatedAt = 0L,
            appearanceUpdatedAt = 0L,
        )

        assertFalse(h.favoritesRepository.observeFavorites().first().isEmpty())
        assertNotNull(h.historyRepository.get(1, "movie"))
        assertNotNull(h.progressRepository.get("1"))
        assertEquals(30, h.settingsRepository.getSettings().autoDeleteHistoryDays)
        assertTrue(h.preferences.getSearchHistory().any { it.query == "локальный запрос" })
    }

    @Test
    fun mapper_acceptsStringIdsAndParsesIsoDates() {
        val h = Harness()
        val export = JsonParser.parseString(
            """
            {
              "schema":"flora.profile","version":2,"exportedAt":"2027-01-02T10:00:00.000Z",
              "profile":null,
              "favorites":[
                {"filmId":"301","title":"Строковый ID","type":"FILM","addedAt":"2026-12-31T12:00:00.000Z","isFavorite":false}
              ],
              "watchHistory":[],"activityEvents":[],"sessions":[],
              "resumePoints":[
                {"movieId":"301","title":"","seasonIndex":0,"episodeIndex":0,"positionMs":0,"durationMs":0,"updatedAt":"2026-12-31T12:00:00.000Z"}
              ],
              "searchHistory":[],"settings":{"language":"ru","theme":"system"},
              "appearance":{"themeMode":"system","colors":{}},
              "onboarding":null,"updatePreferences":null
            }
            """.trimIndent()
        ).asJsonObject

        val snapshot = h.mapper.toBackupSnapshot(
            export = export,
            settingsUpdatedAt = 0L,
            appearanceUpdatedAt = 0L,
            context = ServerMergeContext(),
            exportedAtFallback = h.now,
        )

        assertEquals(301, snapshot.favorites.single().filmId)
        assertFalse(snapshot.favorites.single().isFavorite)
        assertEquals("movie", snapshot.favorites.single().type)
        assertEquals(1_798_718_400_000L, snapshot.favorites.single().addedAt)
        assertEquals("301", snapshot.resumePoints.single().movieId)
        assertEquals(1_798_718_400_000L, snapshot.resumePoints.single().updatedAt)
    }

    @Test
    fun serverExport_withDuplicateResumesLongIdsAndBadSettings_stillPassesLocalValidation() = runBlocking {
        val h = Harness()
        h.profileRepository.ensureProfile()
        val longId = "x".repeat(80)
        val export = """
        {
          "schema":"flora.profile","version":2,"exportedAt":"2027-01-02T10:00:00.000Z",
          "profile":{"id":"acc","nickname":"Серверный"},
          "activityEvents":[
            {"eventId":"$longId","type":"view_film","timestamp":"2027-01-02T09:00:00.000Z","metadata":{}}
          ],
          "sessions":[
            {"sessionId":"$longId","startedAt":"2027-01-02T09:00:00.000Z","endedAt":"2027-01-02T09:10:00.000Z","durationSeconds":600}
          ],
          "favorites":[],"watchHistory":[],
          "resumePoints":[
            {"movieId":777,"title":"Старый сезон","seasonIndex":1,"episodeIndex":0,"positionMs":100,"durationMs":1000,"isFinished":false,"wasPlaying":true,"updatedAt":"2027-01-01T10:00:00.000Z"},
            {"movieId":777,"title":"Новый сезон","seasonIndex":2,"episodeIndex":3,"positionMs":200,"durationMs":1000,"isFinished":false,"wasPlaying":true,"updatedAt":"2027-01-02T09:00:00.000Z"}
          ],
          "searchHistory":[],
          "settings":{"language":"x","theme":""},
          "appearance":{"themeMode":"system","colors":{}},
          "onboarding":null,"updatePreferences":null
        }
        """.trimIndent()

        // mergeFromServer падает, если previewImport отклонит снимок.
        h.mergeFromServer(
            exportJson = export,
            settingsUpdatedAt = 1_950_000_000_000L,
            appearanceUpdatedAt = 1_950_000_000_000L,
        )

        val resume = h.progressRepository.get("777")
        assertNotNull(resume)
        assertEquals(2, resume?.seasonIndex)
        assertEquals(3, resume?.episodeIndex)
        assertEquals("Новый сезон", resume?.title)
        assertEquals("collapse", resume?.sourceId)

        // Слишком длинные для локального формата ID не ломают импорт, а пропускаются.
        assertTrue(h.store.activityEventDao.getAll("local-default").isEmpty())
        assertTrue(h.store.appSessionDao.getAll("local-default").isEmpty())
        // Некорректный язык с сервера заменён локальным значением.
        assertEquals("ru", h.settingsRepository.getSettings().language)
    }

    private companion object {
        const val SERVER_EXPORT = """
        {
          "schema":"flora.profile","version":2,"exportedAt":"2027-01-02T10:00:00.000Z",
          "profile":{
            "id":"acc","nickname":"Серверный","avatarUri":null,
            "createdAt":"2026-12-01T10:00:00.000Z","lastLoginAt":"2027-01-02T09:00:00.000Z"
          },
          "activityEvents":[
            {"eventId":"event-shared","type":"view_film","timestamp":"2027-01-02T09:00:00.000Z","metadata":{"filmId":"1"},"userId":"acc"},
            {"eventId":"event-server","type":"open_app","timestamp":"2027-01-02T09:01:00.000Z","metadata":{"filmId":"2"},"userId":"acc"}
          ],
          "sessions":[
            {"sessionId":"server-session","startedAt":"2027-01-02T09:00:00.000Z","endedAt":"2027-01-02T09:10:00.000Z","durationSeconds":600}
          ],
          "favorites":[
            {"filmId":1,"title":"Серверный старый","posterUrl":null,"type":"movie","addedAt":"2027-01-01T00:00:00.000Z","isFavorite":true},
            {"filmId":2,"title":"Серверный новый","posterUrl":"https://example.test/2.jpg","type":"series","addedAt":"2027-01-02T09:00:00.000Z","isFavorite":true}
          ],
          "watchHistory":[
            {"filmId":1,"title":"Серверная старая","posterUrl":null,"progressSeconds":10,"totalDurationSeconds":600,"status":"watching","lastWatchedAt":"2027-01-01T00:00:00.000Z","type":"movie"},
            {"filmId":2,"title":"Серверная новая","posterUrl":null,"progressSeconds":600,"totalDurationSeconds":600,"status":"completed","lastWatchedAt":"2027-01-02T09:00:00.000Z","type":"series"}
          ],
          "resumePoints":[
            {"movieId":1,"title":"Серверная точка","seasonIndex":3,"episodeIndex":4,"positionMs":1200000,"durationMs":3600000,"translation":"Дубляж","isFinished":false,"wasPlaying":true,"updatedAt":"2027-01-02T09:00:00.000Z"}
          ],
          "searchHistory":[
            {"query":"серверный запрос","lastUsedAt":"2027-01-02T09:00:00.000Z"},
            {"query":"числовой запрос","lastUsedAt":1798718400000},
            "строчный запрос"
          ],
          "settings":{"language":"en","theme":"dark"},
          "appearance":{"themeMode":"light","colors":{"accent":"#112233","background":"#000000","navSameAsBackground":"true","playerControlStyle":"SOLID"}},
          "onboarding":{"permissionsOnboardingShown":true,"updatedAt":"2027-01-02T09:00:00.000Z"},
          "updatePreferences":{"dismissedVersionCode":12,"updatedAt":"2027-01-02T09:00:00.000Z"}
        }
        """

        const val EMPTY_SERVER_EXPORT = """
        {
          "schema":"flora.profile","version":2,"exportedAt":"2027-01-02T10:00:00.000Z",
          "profile":{"id":"acc","nickname":"Серверный","avatarUri":null},
          "activityEvents":[],"sessions":[],"favorites":[],"watchHistory":[],"resumePoints":[],
          "searchHistory":[],"settings":{"language":"ru","theme":"system"},
          "appearance":{"themeMode":"system","colors":{}},
          "onboarding":null,"updatePreferences":null
        }
        """
    }
}
