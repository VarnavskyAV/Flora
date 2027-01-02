package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.domain.profile.ActivityAggregator
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.ActivityStatistics
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class ActivityRepositoryImpl(
    private val store: ProfileStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val log: ProfileLog = AndroidProfileLog,
) : ActivityRepository {

    private val userId = LOCAL_USER_ID
    private val mutex = Mutex()
    private var activeSessionId: String? = null

    override fun observeStatistics(period: StatsPeriod): Flow<ActivityStatistics> =
        store.appSessionDao.observeAll(userId).map { rows ->
            ActivityAggregator.statistics(
                sessions = rows.map { it.toDomain() },
                period = period,
                now = now(),
                zone = zone(),
            )
        }

    override fun observeChart(period: ChartPeriod): Flow<ActivityChart> =
        store.appSessionDao.observeAll(userId).map { rows ->
            ActivityAggregator.chart(
                sessions = rows.map { it.toDomain() },
                period = period,
                now = now(),
                zone = zone(),
            )
        }

    override fun observeEvents(): Flow<List<ActivityEvent>> =
        store.activityEventDao.observeAll(userId).map { rows -> rows.map { it.toDomain() } }

    override fun observeSessions(): Flow<List<AppSession>> =
        store.appSessionDao.observeAll(userId).map { rows -> rows.map { it.toDomain() } }

    override suspend fun startSession(): String = mutex.withLock {
        val timestamp = now()
        closeDanglingSessions(timestamp)
        val sessionId = newId()
        val session = AppSessionEntity(
            userId = userId,
            sessionId = sessionId,
            startedAt = timestamp,
            endedAt = null,
            durationSeconds = 0L,
        )
        val event = ActivityEventEntity(
            eventId = newId(),
            userId = userId,
            type = EVENT_OPEN_APP,
            timestamp = timestamp,
            metadataJson = ProfileJson.encodeMetadata(emptyMap()),
        )
        store.transaction {
            store.appSessionDao.insert(session)
            store.activityEventDao.insert(event)
        }
        activeSessionId = sessionId
        log.action("session_start")
        sessionId
    }

    override suspend fun endSession() = mutex.withLock {
        val timestamp = now()
        val current = findActive(timestamp)
        if (current != null) {
            if (current.endedAt != null) {
                activeSessionId = null
                return@withLock
            }
            val end = maxOf(timestamp, current.startedAt)
            val duration = maxOf(
                current.durationSeconds.coerceAtLeast(0L),
                ((end - current.startedAt).coerceAtLeast(0L)) / 1_000L,
            )
            store.appSessionDao.updateSession(
                userId = userId,
                sessionId = current.sessionId,
                endedAt = end,
                durationSeconds = duration,
            )
            log.action("session_end")
        }
        activeSessionId = null
    }

    override suspend fun touchSession() = mutex.withLock {
        val timestamp = now()
        val id = activeSessionId ?: return@withLock
        val current = store.appSessionDao.get(userId, id) ?: run {
            activeSessionId = null
            return@withLock
        }
        if (current.endedAt != null) {
            activeSessionId = null
            return@withLock
        }
        val duration = maxOf(
            current.durationSeconds.coerceAtLeast(0L),
            ((timestamp - current.startedAt).coerceAtLeast(0L)) / 1_000L,
        )
        if (duration != current.durationSeconds) {
            store.appSessionDao.updateSession(
                userId = userId,
                sessionId = current.sessionId,
                endedAt = null,
                durationSeconds = duration,
            )
        }
    }

    override suspend fun recordEvent(type: String, metadata: Map<String, String>) {
        val safeType = type.trim().take(64).ifBlank { "event" }
        val safeMetadata = metadata.entries
            .take(50)
            .associate { (key, value) -> key.take(64) to value.take(1024) }
        store.activityEventDao.insert(
            ActivityEventEntity(
                eventId = newId(),
                userId = userId,
                type = safeType,
                timestamp = now(),
                metadataJson = ProfileJson.encodeMetadata(safeMetadata),
            )
        )
        log.action("event", safeType)
    }

    /**
     * Закрывает сессии, оставшиеся открытыми после смерти процесса. Сохранённая
     * длительность не теряется; неподтверждённый хвост не выдумывается.
     */
    private suspend fun closeDanglingSessions(timestamp: Long) {
        store.appSessionDao.getOpen(userId).forEach { session ->
            if (session.sessionId == activeSessionId) return@forEach
            val persistedEnd = session.startedAt + session.durationSeconds.coerceAtLeast(0L) * 1_000L
            val end = persistedEnd.coerceIn(session.startedAt, maxOf(session.startedAt, timestamp))
            store.appSessionDao.updateSession(
                userId = userId,
                sessionId = session.sessionId,
                endedAt = end,
                durationSeconds = session.durationSeconds,
            )
        }
    }

    private suspend fun findActive(timestamp: Long): AppSessionEntity? {
        activeSessionId?.let { id ->
            store.appSessionDao.get(userId, id)?.let { return it }
            activeSessionId = null
        }
        val open = store.appSessionDao.getOpen(userId).lastOrNull()
        if (open != null) activeSessionId = open.sessionId
        return open
    }

    companion object {
        const val EVENT_OPEN_APP = "open_app"
    }
}
