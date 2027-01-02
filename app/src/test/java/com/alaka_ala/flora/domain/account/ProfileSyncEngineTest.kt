package com.alaka_ala.flora.domain.account

import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSyncEngineTest {

    private class InMemoryPersistence : SyncStatePersistence {
        var stored: PersistedSyncState? = null
        override fun load(): PersistedSyncState? = stored
        override fun save(state: PersistedSyncState) {
            stored = state
        }
    }

    private val now = 1_770_000_000_000L

    private fun newEngine(persistence: SyncStatePersistence) =
        ProfileSyncEngine(persistence, clock = { now })

    private fun favorite(
        filmId: Int,
        title: String = "Фильм $filmId",
        type: String = MediaTypes.MOVIE,
        addedAt: Long = 1_000L,
    ) = FavoriteItem(
        filmId = filmId,
        type = type,
        title = title,
        addedAt = addedAt,
        isFavorite = true,
    )

    private fun history(
        filmId: Int,
        type: String = MediaTypes.MOVIE,
        progressSeconds: Long = 60L,
        status: WatchStatus = WatchStatus.STARTED,
    ) = WatchHistory(
        filmId = filmId,
        type = type,
        title = "Фильм $filmId",
        progressSeconds = progressSeconds,
        totalDurationSeconds = 600L,
        lastWatchedAt = 5_000L,
        status = status,
    )

    private fun resume(
        movieId: String,
        positionMs: Long = 120_000L,
        seasonIndex: Int = 0,
        episodeIndex: Int = 0,
    ) = PlaybackProgress(
        movieId = movieId,
        title = "Фильм $movieId",
        positionMs = positionMs,
        durationMs = 600_000L,
        seasonIndex = seasonIndex,
        episodeIndex = episodeIndex,
        wasPlaying = true,
    )

    private fun settings(theme: String = "system", language: String = "ru") =
        UserSettings(theme = theme, language = language, updatedAt = 1L)

    private fun appearance(themeMode: String = "DARK") =
        ProfileAppearance(themeMode = themeMode, primaryArgb = 0xFF112233L)

    private fun event(
        index: Int,
        timestamp: Long = 10_000L + index,
        eventId: String = "event-" + index.toString().padStart(5, '0'),
        type: String = "view_film",
        metadata: Map<String, String> = mapOf("filmId" to "666"),
    ) = ActivityEvent(
        eventId = eventId,
        type = type,
        timestamp = timestamp,
        metadata = metadata,
    )

    private fun session(
        sessionId: String,
        startedAt: Long = 1_000L,
        endedAt: Long? = null,
        durationSeconds: Long = 0L,
    ) = AppSession(
        sessionId = sessionId,
        startedAt = startedAt,
        endedAt = endedAt,
        durationSeconds = durationSeconds,
    )

    private suspend fun ProfileSyncEngine.flushAll(limit: Int = 200) {
        var executed = 0
        while (true) {
            val operation = nextOperation() ?: break
            complete(operation, SyncOperationOutcome.COMPLETED)
            executed++
            check(executed <= limit) { "Очередь не опустела за $limit операций" }
        }
    }

    @Test
    fun initialSnapshot_uploadsExistingLocalData_andMarksSynced() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")

        engine.onLocalSnapshot(
            LocalProfileSnapshot(
                favorites = listOf(favorite(666)),
                history = listOf(history(666, status = WatchStatus.COMPLETED)),
                resumes = listOf(resume("666")),
                settings = settings(),
                appearance = appearance(),
            )
        )
        assertEquals(5, engine.pendingCount())

        engine.flushAll()

        assertEquals(0, engine.pendingCount())
        assertEquals(now, engine.lastSyncedAt())
        val saved = persistence.stored!!
        assertEquals("acc-1", saved.accountId)
        assertEquals("666:movie", saved.shadow.favorites.keys.single())
        assertEquals("completed", saved.shadow.history.getValue("666:movie").status)
        assertEquals("666", saved.shadow.resumes.keys.single())
        assertEquals(SettingsMirror("system", "ru"), saved.shadow.settings)
        assertEquals("dark", saved.shadow.appearance?.themeMode)
        assertEquals("#112233", saved.shadow.appearance?.colors?.get("accent"))
    }

    @Test
    fun identicalSnapshot_afterSync_enqueuesNothing() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val snapshot = LocalProfileSnapshot(
            favorites = listOf(favorite(1), favorite(2)),
            history = listOf(history(1)),
            resumes = listOf(resume("1")),
            settings = settings(),
            appearance = appearance(),
        )
        engine.onLocalSnapshot(snapshot)
        engine.flushAll()

        engine.onLocalSnapshot(snapshot)

        assertEquals(0, engine.pendingCount())
        assertNull(engine.nextOperation())
    }

    @Test
    fun changedFavoriteTitle_coalescesIntoLatestUpsertOnly() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(7, title = "A"))))
        engine.flushAll()

        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(7, title = "B"))))
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(7, title = "C"))))

        assertEquals(1, engine.pendingCount())
        val operation = engine.nextOperation()
        assertTrue(operation is PendingOperation.UpsertFavorite)
        assertEquals("C", (operation as PendingOperation.UpsertFavorite).value.title)

        engine.flushAll()
        assertEquals("C", persistence.stored!!.shadow.favorites.getValue("7:movie").title)
    }

    @Test
    fun removedFavorite_afterSync_enqueuesRemoval() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(favorites = listOf(favorite(1), favorite(2))),
        )
        engine.flushAll()

        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))

        assertEquals(PendingOperation.RemoveFavorite(2), engine.nextOperation())
        engine.flushAll()
        assertEquals(setOf("1:movie"), persistence.stored!!.shadow.favorites.keys)
    }

    @Test
    fun undoBeforeFlush_cancelsPendingRemoval() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(favorites = listOf(favorite(1), favorite(2))),
        )
        engine.flushAll()

        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))
        assertEquals(1, engine.pendingCount())

        // Пользователь вернул избранное из snackbar до отправки на сервер.
        engine.onLocalSnapshot(
            LocalProfileSnapshot(favorites = listOf(favorite(1), favorite(2))),
        )

        assertEquals(0, engine.pendingCount())
        assertNull(engine.nextOperation())
        engine.flushAll()
        assertEquals(
            setOf("1:movie", "2:movie"),
            persistence.stored!!.shadow.favorites.keys,
        )
    }

    @Test
    fun clearAllFavorites_thenRestoreOneBeforeFlush_keepsRestoredItem() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(favorites = listOf(favorite(1), favorite(2))),
        )
        engine.flushAll()

        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = emptyList()))
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))

        // «Очистить всё» ещё не ушло на сервер, поэтому отменяем его и удаляем
        // только реально отсутствующий элемент.
        assertFalse(persistence.stored!!.outbox.favoritesClear)
        assertEquals(PendingOperation.RemoveFavorite(2), engine.nextOperation())

        engine.flushAll()
        assertEquals(setOf("1:movie"), persistence.stored!!.shadow.favorites.keys)
    }

    @Test
    fun clearAllHistory_afterSync_usesSingleClearOperation() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(history = listOf(history(1), history(2), history(3))),
        )
        engine.flushAll()

        engine.onLocalSnapshot(LocalProfileSnapshot(history = emptyList()))

        assertEquals(PendingOperation.ClearHistory, engine.nextOperation())
        engine.flushAll()
        assertTrue(persistence.stored!!.shadow.history.isEmpty())
        assertEquals(now, persistence.stored!!.lastSyncedAt)
    }

    @Test
    fun historyDiff_enqueuesChangedUpsertAndRemoval() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(history = listOf(history(1, progressSeconds = 10L), history(2, progressSeconds = 20L))),
        )
        engine.flushAll()

        engine.onLocalSnapshot(
            LocalProfileSnapshot(history = listOf(history(2, progressSeconds = 99L))),
        )

        val operations = mutableListOf<PendingOperation>()
        while (true) {
            val operation = engine.nextOperation() ?: break
            operations += operation
            engine.complete(operation, SyncOperationOutcome.COMPLETED)
        }

        assertTrue(
            operations.any {
                it is PendingOperation.UpsertHistory &&
                    it.value.filmId == 2 &&
                    it.value.progressSeconds == 99L
            }
        )
        assertTrue(operations.any { it is PendingOperation.RemoveHistory && it.filmId == 1 })
        assertEquals(setOf("2:movie"), persistence.stored!!.shadow.history.keys)
    }

    @Test
    fun resumeWithNonNumericMovieId_isNotSent() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")

        engine.onLocalSnapshot(
            LocalProfileSnapshot(resumes = listOf(resume("not-a-number"), resume("42"))),
        )

        assertEquals(1, engine.pendingCount())
        val operation = engine.nextOperation()
        assertTrue(operation is PendingOperation.UpsertResume)
        assertEquals(42, (operation as PendingOperation.UpsertResume).value.movieId)
    }

    @Test
    fun accountSwitch_resetsShadowAndPendingOperations() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))
        engine.flushAll()
        assertNotNull(engine.lastSyncedAt())

        engine.prepareAccount("acc-2")

        assertEquals("acc-2", persistence.stored!!.accountId)
        assertEquals(0, engine.pendingCount())
        assertNull(engine.lastSyncedAt())
        assertTrue(persistence.stored!!.shadow.favorites.isEmpty())

        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))
        assertEquals(1, engine.pendingCount())
        assertTrue(engine.nextOperation() is PendingOperation.UpsertFavorite)
    }

    @Test
    fun logoutClearsOutboxButKeepsShadow_forSameAccountRelogin() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(favorites = listOf(favorite(1), favorite(2))),
        )
        engine.flushAll()

        engine.clearOutbox()
        assertEquals(0, engine.pendingCount())
        assertEquals(setOf("1:movie", "2:movie"), persistence.stored!!.shadow.favorites.keys)

        // Пока пользователь был вне аккаунта, локальное избранное изменилось.
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(1))))

        assertEquals(PendingOperation.RemoveFavorite(2), engine.nextOperation())
        engine.flushAll()
        assertEquals(setOf("1:movie"), persistence.stored!!.shadow.favorites.keys)
    }

    @Test
    fun pendingOperations_surviveEngineRestart() = runBlocking {
        val persistence = InMemoryPersistence()
        val first = newEngine(persistence)
        first.prepareAccount("acc-1")
        first.onLocalSnapshot(
            LocalProfileSnapshot(
                favorites = listOf(favorite(1)),
                settings = settings(theme = "dark"),
            ),
        )
        assertEquals(2, first.pendingCount())

        val second = newEngine(persistence)
        second.prepareAccount("acc-1")
        assertEquals(2, second.pendingCount())
        second.onLocalSnapshot(
            LocalProfileSnapshot(
                favorites = listOf(favorite(1)),
                settings = settings(theme = "dark"),
            ),
        )
        assertEquals(2, second.pendingCount())
        second.flushAll()

        val third = newEngine(persistence)
        third.prepareAccount("acc-1")
        assertEquals(0, third.pendingCount())
        assertEquals("dark", persistence.stored!!.shadow.settings?.theme)
    }

    @Test
    fun droppedOperation_doesNotAdvanceShadow_andIsRequeuedOnNextSnapshot() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val snapshot = LocalProfileSnapshot(favorites = listOf(favorite(1)))
        engine.onLocalSnapshot(snapshot)

        val operation = engine.nextOperation()!!
        engine.complete(operation, SyncOperationOutcome.DROPPED)

        assertEquals(0, engine.pendingCount())
        assertTrue(persistence.stored!!.shadow.favorites.isEmpty())
        assertNull(engine.lastSyncedAt())

        engine.onLocalSnapshot(snapshot)
        assertEquals(1, engine.pendingCount())
    }

    @Test
    fun completionOfSupersededOperation_doesNotOverwriteNewerPendingValue() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(7, title = "A"))))
        val oldOperation = engine.nextOperation()!!
        assertTrue(oldOperation is PendingOperation.UpsertFavorite)

        // Пока старая операция «в полёте», локально уже новое значение.
        engine.onLocalSnapshot(LocalProfileSnapshot(favorites = listOf(favorite(7, title = "B"))))
        engine.complete(oldOperation, SyncOperationOutcome.COMPLETED)

        assertTrue(persistence.stored!!.shadow.favorites.isEmpty())
        val next = engine.nextOperation()
        assertTrue(next is PendingOperation.UpsertFavorite)
        assertEquals("B", (next as PendingOperation.UpsertFavorite).value.title)

        engine.flushAll()
        assertEquals("B", persistence.stored!!.shadow.favorites.getValue("7:movie").title)
    }

    @Test
    fun settingsAndAppearance_sendOnlyWhenChanged() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(
            LocalProfileSnapshot(settings = settings(), appearance = appearance("DARK")),
        )
        assertEquals(2, engine.pendingCount())
        engine.flushAll()

        engine.onLocalSnapshot(
            LocalProfileSnapshot(settings = settings(), appearance = appearance("DARK")),
        )
        assertEquals(0, engine.pendingCount())

        engine.onLocalSnapshot(
            LocalProfileSnapshot(settings = settings(theme = "dark"), appearance = appearance("DARK")),
        )
        val operation = engine.nextOperation()
        assertEquals(
            PendingOperation.UpdateSettings(SettingsMirror(theme = "dark", language = "ru")),
            operation,
        )
    }

    @Test
    fun appearanceMirror_mapsThemeAndColors() {
        val mirror = AppearanceMirror.of(
            ProfileAppearance(
                themeMode = "LIGHT",
                primaryArgb = 0xFF112233L,
                secondaryArgb = 0xFF445566L,
                backgroundArgb = 0xFF000000L,
                navSameAsBackground = true,
                playerControlStyle = "SOLID",
                playerFocusArgb = 0xFFAABBCCL,
            )
        )

        assertEquals("light", mirror.themeMode)
        assertEquals("#112233", mirror.colors["accent"])
        assertEquals("#445566", mirror.colors["secondary"])
        assertEquals("#000000", mirror.colors["background"])
        assertEquals("true", mirror.colors["navSameAsBackground"])
        assertEquals("SOLID", mirror.colors["playerControlStyle"])
        assertEquals("#AABBCC", mirror.colors["playerFocus"])
        assertNull(mirror.colors["playerSelected"])
    }

    @Test
    fun events_areUploadedInBatchesOfAtMost500() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val events = (1..1201).map { event(it) }

        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        assertEquals(1201, engine.pendingCount())

        val batchSizes = mutableListOf<Int>()
        while (true) {
            val operation = engine.nextOperation() ?: break
            assertTrue(operation is PendingOperation.SendEvents)
            operation as PendingOperation.SendEvents
            assertTrue(operation.events.size in 1..500)
            assertEquals(operation.events.sortedWith(EventMirror.ORDER), operation.events)
            batchSizes += operation.events.size
            engine.complete(operation, SyncOperationOutcome.COMPLETED)
        }

        assertEquals(listOf(500, 500, 201), batchSizes)
        assertEquals(0, engine.pendingCount())
        assertEquals("event-01201", persistence.stored!!.shadow.eventCursor?.eventId)

        // Повторный снимок не должен заново ставить уже отправленные события в очередь.
        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        assertEquals(0, engine.pendingCount())
        assertNull(engine.nextOperation())
    }

    @Test
    fun newEvent_isQueuedAfterCursorAndAlreadySentEventsAreSkipped() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val first = listOf(event(1), event(2))
        engine.onLocalSnapshot(LocalProfileSnapshot(events = first))
        engine.flushAll()
        assertEquals(0, engine.pendingCount())

        engine.onLocalSnapshot(LocalProfileSnapshot(events = first + event(3)))

        assertEquals(1, engine.pendingCount())
        val operation = engine.nextOperation()
        assertTrue(operation is PendingOperation.SendEvents)
        assertEquals(
            listOf("event-00003"),
            (operation as PendingOperation.SendEvents).events.map { it.eventId },
        )
    }

    @Test
    fun eventsWithSameTimestamp_areOrderedByEventId() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val base = event(1, timestamp = 5_000L, eventId = "event-b")
        engine.onLocalSnapshot(LocalProfileSnapshot(events = listOf(base)))
        engine.flushAll()

        val largerId = event(2, timestamp = 5_000L, eventId = "event-c")
        val smallerId = event(3, timestamp = 5_000L, eventId = "event-a")
        engine.onLocalSnapshot(LocalProfileSnapshot(events = listOf(base, largerId, smallerId)))

        // event-a лексикографически раньше уже обработанного event-b и не переотправляется;
        // event-c новее курсора и уходит в очередь.
        val operation = engine.nextOperation() as PendingOperation.SendEvents
        assertEquals(listOf("event-c"), operation.events.map { it.eventId })
    }

    @Test
    fun droppedEventBatch_advancesCursorAndIsNotRetriedForever() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val events = listOf(event(1), event(2))
        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))

        val operation = engine.nextOperation() as PendingOperation.SendEvents
        engine.complete(operation, SyncOperationOutcome.DROPPED)

        assertEquals(0, engine.pendingCount())
        assertEquals("event-00002", persistence.stored!!.shadow.eventCursor?.eventId)

        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        assertEquals(0, engine.pendingCount())
    }

    @Test
    fun requeueEvents_afterImport_uploadsOldEventsAgain() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val events = listOf(event(1), event(2))
        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        engine.flushAll()
        assertEquals("event-00002", persistence.stored!!.shadow.eventCursor?.eventId)

        engine.requeueEvents(events.map { EventMirror.of(it) })

        assertNull(persistence.stored!!.shadow.eventCursor)
        assertEquals(2, engine.pendingCount())
        val operation = engine.nextOperation() as PendingOperation.SendEvents
        assertEquals(2, operation.events.size)
        engine.complete(operation, SyncOperationOutcome.COMPLETED)
        assertEquals("event-00002", persistence.stored!!.shadow.eventCursor?.eventId)
    }

    @Test
    fun locallyDeletedEvents_areRemovedFromPendingQueue() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        engine.onLocalSnapshot(LocalProfileSnapshot(events = listOf(event(1), event(2))))
        assertEquals(2, engine.pendingCount())

        engine.onLocalSnapshot(LocalProfileSnapshot(events = listOf(event(1))))

        assertEquals(1, engine.pendingCount())
        val operation = engine.nextOperation() as PendingOperation.SendEvents
        assertEquals(listOf("event-00001"), operation.events.map { it.eventId })
    }

    @Test
    fun eventCursor_survivesEngineRestart() = runBlocking {
        val persistence = InMemoryPersistence()
        val first = newEngine(persistence)
        first.prepareAccount("acc-1")
        first.onLocalSnapshot(LocalProfileSnapshot(events = listOf(event(1))))
        first.flushAll()

        val second = newEngine(persistence)
        second.prepareAccount("acc-1")
        second.onLocalSnapshot(LocalProfileSnapshot(events = listOf(event(1), event(2))))

        assertEquals(1, second.pendingCount())
        val operation = second.nextOperation() as PendingOperation.SendEvents
        assertEquals(listOf("event-00002"), operation.events.map { it.eventId })
    }

    @Test
    fun resetEventCursor_requeuesEventsOnNextSnapshot() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val events = listOf(event(1), event(2))
        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        engine.flushAll()
        assertEquals("event-00002", persistence.stored!!.shadow.eventCursor?.eventId)

        engine.resetEventCursor()

        assertNull(persistence.stored!!.shadow.eventCursor)
        assertEquals(0, engine.pendingCount())
        engine.onLocalSnapshot(LocalProfileSnapshot(events = events))
        assertEquals(2, engine.pendingCount())
        val operation = engine.nextOperation() as PendingOperation.SendEvents
        assertEquals(2, operation.events.size)
    }

    @Test
    fun sessions_areUpserted_andUpdatesAreSent() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val first = listOf(
            session("session-1", startedAt = 1_000L),
            session("session-2", startedAt = 2_000L, endedAt = 2_600L, durationSeconds = 600L),
        )
        engine.onLocalSnapshot(LocalProfileSnapshot(sessions = first))
        assertEquals(2, engine.pendingCount())

        val operation = engine.nextOperation()
        assertTrue(operation is PendingOperation.SendSessions)
        assertEquals(
            listOf("session-1", "session-2"),
            (operation as PendingOperation.SendSessions).sessions.map { it.sessionId },
        )
        engine.complete(operation, SyncOperationOutcome.COMPLETED)
        assertEquals(2, persistence.stored!!.shadow.sessions.size)

        // Активная сессия обновилась: длительность выросла, появился endedAt.
        val updated = listOf(
            session("session-1", startedAt = 1_000L, endedAt = 61_000L, durationSeconds = 60L),
            session("session-2", startedAt = 2_000L, endedAt = 2_600L, durationSeconds = 600L),
        )
        engine.onLocalSnapshot(LocalProfileSnapshot(sessions = updated))
        assertEquals(1, engine.pendingCount())
        val update = engine.nextOperation() as PendingOperation.SendSessions
        assertEquals(listOf("session-1"), update.sessions.map { it.sessionId })
        assertEquals(60L, update.sessions.single().durationSeconds)
        engine.complete(update, SyncOperationOutcome.COMPLETED)

        engine.onLocalSnapshot(LocalProfileSnapshot(sessions = updated))
        assertEquals(0, engine.pendingCount())
        assertEquals(60L, persistence.stored!!.shadow.sessions.getValue("session-1").durationSeconds)
    }

    @Test
    fun sessions_areUploadedInBatchesOfAtMost500() = runBlocking {
        val persistence = InMemoryPersistence()
        val engine = newEngine(persistence)
        engine.prepareAccount("acc-1")
        val sessions = (1..501).map { index ->
            session(
                sessionId = "session-" + index.toString().padStart(4, '0'),
                startedAt = 10_000L + index,
                endedAt = 20_000L + index,
                durationSeconds = 10L,
            )
        }
        engine.onLocalSnapshot(LocalProfileSnapshot(sessions = sessions))

        val batchSizes = mutableListOf<Int>()
        while (true) {
            val operation = engine.nextOperation() ?: break
            assertTrue(operation is PendingOperation.SendSessions)
            operation as PendingOperation.SendSessions
            batchSizes += operation.sessions.size
            engine.complete(operation, SyncOperationOutcome.COMPLETED)
        }

        assertEquals(listOf(500, 1), batchSizes)
        assertEquals(501, persistence.stored!!.shadow.sessions.size)
    }
}
