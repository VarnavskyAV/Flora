package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileRepositoriesTest {

    @Test
    fun favorites_softDeleteClearAndRestore_keepSingleSourceOfTruth() = runBlocking {
        val store = FakeProfileStore()
        val clock = MutableClock(10_000L)
        val repository = FavoritesRepositoryImpl(store, { clock.value }, SilentLog)

        repository.addFavorite(FavoriteItem(filmId = 1, title = "Фильм", addedAt = 2_000L))
        repository.addFavorite(
            FavoriteItem(filmId = 2, type = "TV_SERIES", title = "Сериал", addedAt = 10_000L)
        )
        assertTrue(repository.isFavorite(1))
        val active = repository.observeFavorites().first()
        assertEquals(listOf(2, 1), active.map { it.filmId })
        assertEquals(MediaTypes.SERIES, active.first().type)
        assertEquals(10_000L, active.first().addedAt)

        repository.removeFavorite(1)
        assertFalse(repository.isFavorite(1))
        assertEquals(listOf(2), repository.observeFavorites().first().map { it.filmId })
        val tombstone = store.favoriteItemDao.getAll(LOCAL_USER_ID).first { it.filmId == 1 }
        assertFalse(tombstone.isFavorite)
        assertEquals(10_000L, tombstone.addedAt)

        repository.addFavorite(FavoriteItem(filmId = 1, title = "Фильм", addedAt = 2_000L))
        assertTrue(repository.isFavorite(1))
        assertEquals(2_000L, store.favoriteItemDao.getByFilm(LOCAL_USER_ID, 1)?.addedAt)

        repository.clear()
        assertTrue(repository.observeFavorites().first().isEmpty())
        assertTrue(store.favoriteItemDao.getAll(LOCAL_USER_ID).all { !it.isFavorite })
        repository.removeFavorite(999)
        assertTrue(store.favoriteItemDao.getAll(LOCAL_USER_ID).size == 2)
    }

    @Test
    fun playbackProgress_updatesWatchHistory_andClearRemovesResumePoint() = runBlocking {
        val store = FakeProfileStore()
        val clock = MutableClock(50_000L)
        val history = HistoryRepositoryImpl(store, { clock.value }, SilentLog)
        val progress = PlaybackProgressRepository(
            dao = store.playbackProgressDao,
            now = { clock.value },
            onSaved = { history.recordPlayback(it) },
        )

        progress.save(
            PlaybackProgress(
                movieId = "42",
                title = "Сериал",
                type = "TV_SERIES",
                posterUrl = "https://example.test/42.jpg",
                positionMs = 125_900L,
                durationMs = 600_000L,
                isFinished = false,
            )
        )
        val started = history.get(42, MediaTypes.SERIES)
        assertNotNull(started)
        assertEquals(125L, started?.progressSeconds)
        assertEquals(600L, started?.totalDurationSeconds)
        assertEquals(WatchStatus.STARTED, started?.status)
        assertEquals("Сериал", started?.title)
        assertEquals("https://example.test/42.jpg", started?.posterUrl)

        clock.value += 10_000L
        progress.save(
            PlaybackProgress(
                movieId = "42",
                title = "Сериал",
                type = "TV_SERIES",
                positionMs = 600_000L,
                durationMs = 600_000L,
                isFinished = true,
            )
        )
        val completed = history.get(42, MediaTypes.SERIES)
        assertEquals(WatchStatus.COMPLETED, completed?.status)
        assertEquals(600L, completed?.progressSeconds)
        assertEquals(50_000L, store.playbackProgressDao.getById("42")?.createdAt)
        assertEquals(60_000L, store.playbackProgressDao.getById("42")?.updatedAt)

        history.clearFilm(42, MediaTypes.SERIES)
        assertNull(history.get(42, MediaTypes.SERIES))
        assertNull(store.playbackProgressDao.getById("42"))
        assertTrue(history.observeHistory().first().isEmpty())
    }

    @Test
    fun history_ignoresNonNumericPlayerIds() = runBlocking {
        val store = FakeProfileStore()
        val history = HistoryRepositoryImpl(store, { 50_000L }, SilentLog)
        history.recordPlayback(PlaybackProgress(movieId = "not-a-number", title = "X"))
        assertTrue(store.watchHistoryDao.getAll(LOCAL_USER_ID).isEmpty())
    }

    @Test
    fun activity_sessionsExcludeBackgroundGap_andRecordOpenAppEvent() = runBlocking {
        val store = FakeProfileStore()
        val clock = MutableClock(1_700_000_000_000L)
        val ids = ArrayDeque(listOf("session-a", "event-a", "session-b", "event-b", "event-c"))
        val repository = ActivityRepositoryImpl(
            store = store,
            now = { clock.value },
            newId = { ids.removeFirst() },
            zone = { ZoneOffset.UTC },
            log = SilentLog,
        )

        repository.startSession()
        clock.value += 60_000L
        repository.endSession()
        // Пауза в фоне: этот час не должен попасть во время в приложении.
        clock.value += 3_600_000L
        repository.startSession()
        clock.value += 30_000L
        repository.touchSession()
        repository.endSession()
        repository.recordEvent("view_film", mapOf("filmId" to "42"))

        val stats = repository.observeStatistics(StatsPeriod.ALL_TIME).first()
        assertEquals(90L, stats.totalSeconds)
        assertEquals(2, stats.sessionCount)
        assertEquals(45L, stats.averageSessionSeconds)
        val events = store.activityEventDao.getAll(LOCAL_USER_ID)
        assertEquals(3, events.size)
        assertEquals(2, events.count { it.type == "open_app" })
        assertEquals("view_film", events.last().type)
        assertEquals("42", ProfileJson.decodeMetadata(events.last().metadataJson)["filmId"])
        val sessions = store.appSessionDao.getAll(LOCAL_USER_ID)
        assertEquals(listOf(60L, 30L), sessions.map { it.durationSeconds })
        assertTrue(sessions.all { it.endedAt != null })
    }

    @Test
    fun settings_autoDelete_prunesOnlyExpiredHistoryAndItsResumePoints() = runBlocking {
        val store = FakeProfileStore()
        val clock = MutableClock(2_000_000_000_000L)
        val settings = SettingsRepositoryImpl(store, { clock.value }, SilentLog)
        val history = HistoryRepositoryImpl(store, { clock.value }, SilentLog)
        val day = 24L * 60L * 60L * 1_000L
        history.saveProgress(
            WatchHistory(
                filmId = 1,
                title = "Старый",
                progressSeconds = 100,
                totalDurationSeconds = 1000,
                lastWatchedAt = clock.value - 40L * day,
            )
        )
        history.saveProgress(
            WatchHistory(
                filmId = 2,
                title = "Свежий",
                progressSeconds = 100,
                totalDurationSeconds = 1000,
                lastWatchedAt = clock.value - 5L * day,
            )
        )
        store.playbackProgressDao.upsert(
            PlaybackProgress(movieId = "1").toEntityAt(clock.value - 40L * day)
        )
        store.playbackProgressDao.upsert(
            PlaybackProgress(movieId = "2").toEntityAt(clock.value - 5L * day)
        )

        settings.setAutoDeleteHistoryDays(30)
        val remaining = history.observeHistory().first().map { it.filmId }
        assertEquals(listOf(2), remaining)
        assertNull(store.playbackProgressDao.getById("1"))
        assertNotNull(store.playbackProgressDao.getById("2"))
        assertEquals(30, store.settingsDao.get(LOCAL_USER_ID)?.autoDeleteHistoryDays)
    }

    private fun PlaybackProgress.toEntityAt(timestamp: Long) = copy(
        title = "Точка",
        type = MediaTypes.MOVIE,
        sourceId = "collapse",
        sourceTitle = "Collapse",
        createdAt = timestamp,
        updatedAt = timestamp,
    ).toEntity()

    private class MutableClock(var value: Long)

    private object SilentLog : ProfileLog {
        override fun action(name: String, details: String?) = Unit
        override fun error(name: String, throwable: Throwable?) = Unit
    }
}
