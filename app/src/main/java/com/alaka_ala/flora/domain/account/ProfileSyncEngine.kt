package com.alaka_ala.flora.domain.account

import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Ядро фоновой синхронизации. Не знает ни об Android, ни о FloraLib, поэтому
 * легко тестируется без сети.
 *
 * Модель работы:
 *  * локальные данные — источник истины; снимок приходит из Room-потоков;
 *  * comparison snapshot vs [SyncShadow] даёт операции для [SyncOutbox];
 *  * «тень» обновляется только после успешного ответа сервера;
 *  * очередь и «тень» сохраняются, поэтому переживают перезапуск и падение сервера;
 *  * при смене аккаунта состояние сбрасывается, при выходе — очередь очищается,
 *    но «тень» остаётся, чтобы после повторного входа дослать несинхронизированное.
 */
class ProfileSyncEngine(
    private val persistence: SyncStatePersistence,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()
    private var loaded = false
    private var state = PersistedSyncState()

    private suspend fun ensureLoaded() {
        if (loaded) return
        state = sanitize(runCatching { persistence.load() }.getOrNull())
        loaded = true
    }

    private fun persist() {
        runCatching { persistence.save(state) }
    }

    /** ID аккаунта, к которому привязано сохранённое состояние (если есть). */
    suspend fun persistedAccountId(): String? = mutex.withLock {
        ensureLoaded()
        state.accountId.ifBlank { null }
    }

    /**
     * Подготовить состояние под аккаунт. Для другого аккаунта «тень» и очередь
     * очищаются; для того же — сохраняются.
     */
    suspend fun prepareAccount(accountId: String) = mutex.withLock {
        ensureLoaded()
        if (state.accountId != accountId) {
            state = PersistedSyncState(accountId = accountId)
            persist()
        }
    }

    suspend fun lastSyncedAt(): Long? = mutex.withLock {
        ensureLoaded()
        state.lastSyncedAt
    }

    suspend fun pendingCount(): Int = mutex.withLock {
        ensureLoaded()
        state.outbox.pendingCount()
    }

    /** Отметить успешную проверку связи, даже если отправлять было нечего. */
    suspend fun markSynced(at: Long) = mutex.withLock {
        ensureLoaded()
        state = state.copy(lastSyncedAt = at)
        persist()
    }

    /**
     * Пересчитать очередь по текущему локальному снимку. Вызывается на каждое
     * изменение Room-потоков и идемпотентна.
     */
    suspend fun onLocalSnapshot(snapshot: LocalProfileSnapshot) = mutex.withLock {
        ensureLoaded()
        if (state.accountId.isBlank()) return@withLock
        val shadow = state.shadow
        val outbox = state.outbox
        val updated = reconcileEvents(
            snapshot,
            shadow.eventCursor,
            reconcileSessions(
                snapshot,
                shadow.sessions,
                reconcileAppearance(
                    snapshot,
                    shadow.appearance,
                    reconcileSettings(
                        snapshot,
                        shadow.settings,
                        reconcileResumes(
                            snapshot,
                            shadow.resumes,
                            reconcileHistory(
                                snapshot,
                                shadow.history,
                                reconcileFavorites(snapshot, shadow.favorites, outbox),
                            ),
                        ),
                    ),
                ),
            ),
        )
        if (updated != outbox) {
            state = state.copy(outbox = updated)
            persist()
        }
    }

    /** Следующая операция в фиксированном порядке групп; null — очередь пуста. */
    suspend fun nextOperation(): PendingOperation? = mutex.withLock {
        ensureLoaded()
        val outbox = state.outbox
        when {
            outbox.favoritesClear -> PendingOperation.ClearFavorites
            outbox.favoriteUpserts.isNotEmpty() -> {
                val entry = outbox.favoriteUpserts.entries.first()
                PendingOperation.UpsertFavorite(entry.key, entry.value)
            }

            outbox.favoriteRemovals.isNotEmpty() ->
                PendingOperation.RemoveFavorite(outbox.favoriteRemovals.first())

            outbox.historyClear -> PendingOperation.ClearHistory
            outbox.historyUpserts.isNotEmpty() -> {
                val entry = outbox.historyUpserts.entries.first()
                PendingOperation.UpsertHistory(entry.key, entry.value)
            }

            outbox.historyRemovals.isNotEmpty() ->
                PendingOperation.RemoveHistory(outbox.historyRemovals.first())

            outbox.resumesClear -> PendingOperation.ClearResumes
            outbox.resumeUpserts.isNotEmpty() ->
                PendingOperation.UpsertResume(outbox.resumeUpserts.entries.first().value)

            outbox.resumeRemovals.isNotEmpty() ->
                PendingOperation.RemoveResume(outbox.resumeRemovals.first())

            outbox.settings != null -> PendingOperation.UpdateSettings(outbox.settings)
            outbox.appearance != null -> PendingOperation.UpdateAppearance(outbox.appearance)
            outbox.pendingSessions.isNotEmpty() -> PendingOperation.SendSessions(
                outbox.pendingSessions.values
                    .sortedWith(SessionMirror.ORDER)
                    .take(EVENT_BATCH_SIZE),
            )
            outbox.pendingEvents.isNotEmpty() -> PendingOperation.SendEvents(
                outbox.pendingEvents.values
                    .sortedWith(EventMirror.ORDER)
                    .take(EVENT_BATCH_SIZE),
            )
            else -> null
        }
    }

    /**
     * Зафиксировать результат отправки операции.
     *
     * При [SyncOperationOutcome.COMPLETED] операция убирается из очереди, а «тень»
     * обновляется, только если операция всё ещё актуальна (её не заменила более
     * свежая при следующем локальном изменении). При [SyncOperationOutcome.DROPPED]
     * операция убирается без изменения «тени».
     */
    suspend fun complete(
        operation: PendingOperation,
        outcome: SyncOperationOutcome,
    ) = mutex.withLock {
        ensureLoaded()
        val outbox = state.outbox
        if (!isPending(outbox, operation)) return@withLock
        val cleaned = removePending(outbox, operation)
        if (outcome == SyncOperationOutcome.DROPPED) {
            var newShadow = state.shadow
            if (operation is PendingOperation.SendEvents) {
                // Битый/отклонённый батч не должен блокировать журнал: двигаем
                // курсор, чтобы следующие события могли уйти.
                newShadow = newShadow.copy(
                    eventCursor = advancedEventCursor(newShadow.eventCursor, operation.events),
                )
            }
            state = state.copy(outbox = cleaned, shadow = newShadow)
            persist()
            return@withLock
        }
        val shadow = state.shadow
        var newShadow = shadow
        when (operation) {
            PendingOperation.ClearFavorites ->
                newShadow = shadow.copy(favorites = emptyMap())

            is PendingOperation.UpsertFavorite -> newShadow = shadow.copy(
                favorites = shadow.favorites
                    .filterValues { it.filmId != operation.value.filmId } +
                    (operation.key to operation.value),
            )

            is PendingOperation.RemoveFavorite -> newShadow = shadow.copy(
                favorites = shadow.favorites.filterValues { it.filmId != operation.filmId },
            )

            PendingOperation.ClearHistory ->
                newShadow = shadow.copy(history = emptyMap())

            is PendingOperation.UpsertHistory -> newShadow = shadow.copy(
                history = shadow.history
                    .filterValues { it.filmId != operation.value.filmId } +
                    (operation.key to operation.value),
            )

            is PendingOperation.RemoveHistory -> newShadow = shadow.copy(
                history = shadow.history.filterValues { it.filmId != operation.filmId },
            )

            PendingOperation.ClearResumes ->
                newShadow = shadow.copy(resumes = emptyMap())

            is PendingOperation.UpsertResume -> newShadow = shadow.copy(
                resumes = shadow.resumes + (operation.value.movieId.toString() to operation.value),
            )

            is PendingOperation.RemoveResume -> newShadow = shadow.copy(
                resumes = shadow.resumes.filterValues { it.movieId != operation.movieId },
            )

            is PendingOperation.UpdateSettings ->
                newShadow = shadow.copy(settings = operation.value)

            is PendingOperation.UpdateAppearance ->
                newShadow = shadow.copy(appearance = operation.value)

            is PendingOperation.SendEvents -> newShadow = shadow.copy(
                eventCursor = advancedEventCursor(shadow.eventCursor, operation.events),
            )

            is PendingOperation.SendSessions -> newShadow = shadow.copy(
                sessions = shadow.sessions + operation.sessions.associateBy { it.sessionId },
            )
        }
        val lastSyncedAt = if (cleaned.isEmpty()) clock() else state.lastSyncedAt
        state = state.copy(outbox = cleaned, shadow = newShadow, lastSyncedAt = lastSyncedAt)
        persist()
    }

    /**
     * Выход из аккаунта: неотправленная очередь сбрасывается, «тень» остаётся.
     * После повторного входа в тот же аккаунт изменения досчитаются заново.
     */
    suspend fun clearOutbox() = mutex.withLock {
        ensureLoaded()
        if (!state.outbox.isEmpty()) {
            state = state.copy(outbox = SyncOutbox())
            persist()
        }
    }

    /** Полный локальный wipe: забываем аккаунт, «тень» и очередь. */
    suspend fun forgetAccount() = mutex.withLock {
        ensureLoaded()
        state = PersistedSyncState()
        persist()
    }

    /**
     * Повторно поставить в очередь переданные события (например, после импорта
     * профиля). Курсор сбрасывается, поэтому сервер получит и старые события;
     * дубли отсекаются идемпотентностью /events/batch.
     */
    suspend fun requeueEvents(events: List<EventMirror>) = mutex.withLock {
        ensureLoaded()
        if (state.accountId.isBlank()) return@withLock
        val pending = LinkedHashMap<String, EventMirror>()
        events.forEach { event ->
            if (event.eventId.isNotBlank() && event.timestamp > 0L) {
                pending[event.eventId] = event
            }
        }
        state = state.copy(
            outbox = state.outbox.copy(pendingEvents = pending),
            shadow = state.shadow.copy(eventCursor = null),
        )
        persist()
    }

    /**
     * Сбросить курсор событий, не трогая очередь. Нужно при импорте профиля вне
     * аккаунта: после следующего входа коллектор поставит в очередь все локальные
     * события, включая импортированные.
     */
    suspend fun resetEventCursor() = mutex.withLock {
        ensureLoaded()
        if (state.accountId.isBlank()) return@withLock
        if (state.shadow.eventCursor != null) {
            state = state.copy(shadow = state.shadow.copy(eventCursor = null))
            persist()
        }
    }

    // ────────────────────────────── Diff по группам ──────────────────────────────

    private fun reconcileFavorites(
        snapshot: LocalProfileSnapshot,
        shadow: Map<String, FavoriteMirror>,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val local = LinkedHashMap<String, FavoriteMirror>()
        snapshot.favorites.forEach { item ->
            if (item.isFavorite && item.filmId > 0) {
                local[FavoriteMirror.keyOf(item.filmId, item.type)] = FavoriteMirror.of(item)
            }
        }
        var upserts = outbox.favoriteUpserts.toMutableMap()
        var removals = outbox.favoriteRemovals.toMutableSet()
        var clear = outbox.favoritesClear
        if (local.isEmpty() && shadow.isNotEmpty()) {
            clear = true
            upserts.clear()
            removals.clear()
        } else {
            if (clear && local.isNotEmpty()) clear = false
            for ((key, mirror) in local) {
                removals.remove(mirror.filmId)
                if (shadow[key] != mirror) {
                    if (upserts[key] != mirror) upserts[key] = mirror
                } else {
                    upserts.remove(key)
                }
            }
            val localFilmIds = local.values.mapTo(HashSet()) { it.filmId }
            for ((key, mirror) in shadow) {
                if (local.containsKey(key)) continue
                if (mirror.filmId in localFilmIds) {
                    // Тот же фильм остался с другим типом: на сервере запись одна
                    // (ключ filmId), её обновит upsert; удалять её нельзя.
                    upserts.remove(key)
                } else {
                    upserts.keys.removeAll { pendingKey -> upserts[pendingKey]?.filmId == mirror.filmId }
                    removals.add(mirror.filmId)
                }
            }
        }
        return outbox.copy(
            favoriteUpserts = upserts,
            favoriteRemovals = removals,
            favoritesClear = clear,
        )
    }

    private fun reconcileHistory(
        snapshot: LocalProfileSnapshot,
        shadow: Map<String, HistoryMirror>,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val local = LinkedHashMap<String, HistoryMirror>()
        snapshot.history.forEach { item ->
            if (item.filmId > 0) {
                local[HistoryMirror.keyOf(item.filmId, item.type)] = HistoryMirror.of(item)
            }
        }
        var upserts = outbox.historyUpserts.toMutableMap()
        var removals = outbox.historyRemovals.toMutableSet()
        var clear = outbox.historyClear
        if (local.isEmpty() && shadow.isNotEmpty()) {
            clear = true
            upserts.clear()
            removals.clear()
        } else {
            if (clear && local.isNotEmpty()) clear = false
            for ((key, mirror) in local) {
                removals.remove(mirror.filmId)
                if (shadow[key] != mirror) {
                    if (upserts[key] != mirror) upserts[key] = mirror
                } else {
                    upserts.remove(key)
                }
            }
            val localFilmIds = local.values.mapTo(HashSet()) { it.filmId }
            for ((key, mirror) in shadow) {
                if (local.containsKey(key)) continue
                if (mirror.filmId in localFilmIds) {
                    upserts.remove(key)
                } else {
                    upserts.keys.removeAll { pendingKey -> upserts[pendingKey]?.filmId == mirror.filmId }
                    removals.add(mirror.filmId)
                }
            }
        }
        return outbox.copy(
            historyUpserts = upserts,
            historyRemovals = removals,
            historyClear = clear,
        )
    }

    private fun reconcileResumes(
        snapshot: LocalProfileSnapshot,
        shadow: Map<String, ResumeMirror>,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val local = LinkedHashMap<String, ResumeMirror>()
        snapshot.resumes.forEach { progress ->
            ResumeMirror.of(progress)?.let { mirror ->
                local[mirror.movieId.toString()] = mirror
            }
        }
        var upserts = outbox.resumeUpserts.toMutableMap()
        var removals = outbox.resumeRemovals.toMutableSet()
        var clear = outbox.resumesClear
        if (local.isEmpty() && shadow.isNotEmpty()) {
            clear = true
            upserts.clear()
            removals.clear()
        } else {
            if (clear && local.isNotEmpty()) clear = false
            for ((key, mirror) in local) {
                removals.remove(mirror.movieId)
                if (shadow[key] != mirror) {
                    if (upserts[key] != mirror) upserts[key] = mirror
                } else {
                    upserts.remove(key)
                }
            }
            for ((key, mirror) in shadow) {
                if (local.containsKey(key)) continue
                upserts.remove(key)
                removals.add(mirror.movieId)
            }
        }
        return outbox.copy(
            resumeUpserts = upserts,
            resumeRemovals = removals,
            resumesClear = clear,
        )
    }

    private fun reconcileSettings(
        snapshot: LocalProfileSnapshot,
        shadow: SettingsMirror?,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val settings = snapshot.settings ?: return outbox
        val local = SettingsMirror(
            theme = settings.theme.trim().lowercase(Locale.ROOT),
            language = settings.language.trim().lowercase(Locale.ROOT),
        )
        val pending = when {
            shadow == local -> null
            outbox.settings == local -> outbox.settings
            else -> local
        }
        return outbox.copy(settings = pending)
    }

    private fun reconcileAppearance(
        snapshot: LocalProfileSnapshot,
        shadow: AppearanceMirror?,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val appearance = snapshot.appearance ?: return outbox
        val local = AppearanceMirror.of(appearance)
        val pending = when {
            shadow == local -> null
            outbox.appearance == local -> outbox.appearance
            else -> local
        }
        return outbox.copy(appearance = pending)
    }

    /**
     * Сессии изменяются (растёт durationSeconds, появляется endedAt), поэтому
     * сравниваются с «тенью» как обычные upsert-сущности. Удалённые локально
     * сессии из очереди убираются; на сервере они не удаляются.
     */
    private fun reconcileSessions(
        snapshot: LocalProfileSnapshot,
        shadow: Map<String, SessionMirror>,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val local = LinkedHashMap<String, SessionMirror>()
        snapshot.sessions.forEach { session ->
            if (session.sessionId.isNotBlank() && session.startedAt > 0L) {
                local[session.sessionId] = SessionMirror.of(session)
            }
        }
        val pending = outbox.pendingSessions.filterKeys { it in local }.toMutableMap()
        for ((sessionId, mirror) in local) {
            if (shadow[sessionId] != mirror) {
                if (pending[sessionId] != mirror) pending[sessionId] = mirror
            } else {
                pending.remove(sessionId)
            }
        }
        return outbox.copy(pendingSessions = pending)
    }

    /**
     * События только добавляются. В очередь попадает всё, что новее курсора
     * (timestamp, eventId), и ещё не лежит в очереди. Удалённые локально события
     * из очереди убираются. Курсор сдвигается только после отправки батча.
     */
    private fun reconcileEvents(
        snapshot: LocalProfileSnapshot,
        cursor: EventCursor?,
        outbox: SyncOutbox,
    ): SyncOutbox {
        val local = LinkedHashMap<String, EventMirror>()
        snapshot.events.forEach { event ->
            if (event.eventId.isNotBlank() && event.timestamp > 0L) {
                local[event.eventId] = EventMirror.of(event)
            }
        }
        val pending = outbox.pendingEvents.filterKeys { it in local }.toMutableMap()
        for ((eventId, mirror) in local) {
            if (mirror.isAfter(cursor) && !pending.containsKey(eventId)) {
                pending[eventId] = mirror
            }
        }
        return outbox.copy(pendingEvents = pending)
    }

    private fun advancedEventCursor(
        current: EventCursor?,
        events: List<EventMirror>,
    ): EventCursor? {
        var cursor = current
        for (event in events) {
            val candidate = event.cursor()
            if (cursor == null || cursor.isBefore(candidate)) cursor = candidate
        }
        return cursor
    }

    // ───────────────────────────── Учёт операций ─────────────────────────────

    private fun isPending(outbox: SyncOutbox, operation: PendingOperation): Boolean = when (operation) {
        PendingOperation.ClearFavorites -> outbox.favoritesClear
        is PendingOperation.UpsertFavorite -> outbox.favoriteUpserts[operation.key] == operation.value
        is PendingOperation.RemoveFavorite -> operation.filmId in outbox.favoriteRemovals
        PendingOperation.ClearHistory -> outbox.historyClear
        is PendingOperation.UpsertHistory -> outbox.historyUpserts[operation.key] == operation.value
        is PendingOperation.RemoveHistory -> operation.filmId in outbox.historyRemovals
        PendingOperation.ClearResumes -> outbox.resumesClear
        is PendingOperation.UpsertResume -> outbox.resumeUpserts[operation.value.movieId.toString()] == operation.value
        is PendingOperation.RemoveResume -> operation.movieId in outbox.resumeRemovals
        is PendingOperation.UpdateSettings -> outbox.settings == operation.value
        is PendingOperation.UpdateAppearance -> outbox.appearance == operation.value
        is PendingOperation.SendEvents ->
            operation.events.isNotEmpty() &&
                operation.events.all { outbox.pendingEvents[it.eventId] == it }
        is PendingOperation.SendSessions ->
            operation.sessions.isNotEmpty() &&
                operation.sessions.all { outbox.pendingSessions[it.sessionId] == it }
    }

    private fun removePending(outbox: SyncOutbox, operation: PendingOperation): SyncOutbox = when (operation) {
        PendingOperation.ClearFavorites -> outbox.copy(favoritesClear = false)
        is PendingOperation.UpsertFavorite ->
            outbox.copy(favoriteUpserts = outbox.favoriteUpserts - operation.key)

        is PendingOperation.RemoveFavorite ->
            outbox.copy(favoriteRemovals = outbox.favoriteRemovals - operation.filmId)

        PendingOperation.ClearHistory -> outbox.copy(historyClear = false)
        is PendingOperation.UpsertHistory ->
            outbox.copy(historyUpserts = outbox.historyUpserts - operation.key)

        is PendingOperation.RemoveHistory ->
            outbox.copy(historyRemovals = outbox.historyRemovals - operation.filmId)

        PendingOperation.ClearResumes -> outbox.copy(resumesClear = false)
        is PendingOperation.UpsertResume ->
            outbox.copy(resumeUpserts = outbox.resumeUpserts - operation.value.movieId.toString())

        is PendingOperation.RemoveResume ->
            outbox.copy(resumeRemovals = outbox.resumeRemovals - operation.movieId)

        is PendingOperation.UpdateSettings -> outbox.copy(settings = null)
        is PendingOperation.UpdateAppearance -> outbox.copy(appearance = null)
        is PendingOperation.SendEvents -> outbox.copy(
            pendingEvents = outbox.pendingEvents - operation.events.map { it.eventId }.toSet(),
        )
        is PendingOperation.SendSessions -> outbox.copy(
            pendingSessions = outbox.pendingSessions - operation.sessions.map { it.sessionId }.toSet(),
        )
    }

    @Suppress("SENSELESS_COMPARISON", "USELESS_ELVIS")
    private fun sanitize(raw: PersistedSyncState?): PersistedSyncState {
        if (raw == null) return PersistedSyncState()
        val shadow = if (raw.shadow == null) SyncShadow() else raw.shadow
        val outbox = if (raw.outbox == null) SyncOutbox() else raw.outbox
        return PersistedSyncState(
            accountId = raw.accountId ?: "",
            shadow = SyncShadow(
                favorites = shadow.favorites ?: emptyMap(),
                history = shadow.history ?: emptyMap(),
                resumes = shadow.resumes ?: emptyMap(),
                settings = shadow.settings,
                appearance = shadow.appearance,
                eventCursor = shadow.eventCursor,
                sessions = shadow.sessions ?: emptyMap(),
            ),
            outbox = SyncOutbox(
                favoriteUpserts = outbox.favoriteUpserts ?: emptyMap(),
                favoriteRemovals = outbox.favoriteRemovals ?: emptySet(),
                favoritesClear = outbox.favoritesClear,
                historyUpserts = outbox.historyUpserts ?: emptyMap(),
                historyRemovals = outbox.historyRemovals ?: emptySet(),
                historyClear = outbox.historyClear,
                resumeUpserts = outbox.resumeUpserts ?: emptyMap(),
                resumeRemovals = outbox.resumeRemovals ?: emptySet(),
                resumesClear = outbox.resumesClear,
                settings = outbox.settings,
                appearance = outbox.appearance,
                pendingEvents = outbox.pendingEvents ?: emptyMap(),
                pendingSessions = outbox.pendingSessions ?: emptyMap(),
            ),
            lastSyncedAt = raw.lastSyncedAt,
        )
    }

    private companion object {
        /** Ограничение Flora API: ArrayMaxSize(500) у /events/batch. */
        const val EVENT_BATCH_SIZE = 500
    }
}
