package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.data.profile.local.dao.ActivityEventDao
import com.alaka_ala.flora.data.profile.local.dao.AppSessionDao
import com.alaka_ala.flora.data.profile.local.dao.FavoriteItemDao
import com.alaka_ala.flora.data.profile.local.dao.SettingsDao
import com.alaka_ala.flora.data.profile.local.dao.UserProfileDao
import com.alaka_ala.flora.data.profile.local.dao.WatchHistoryDao
import com.alaka_ala.flora.data.profile.local.entity.ActivityEventEntity
import com.alaka_ala.flora.data.profile.local.entity.AppSessionEntity
import com.alaka_ala.flora.data.profile.local.entity.FavoriteItemEntity
import com.alaka_ala.flora.data.profile.local.entity.SettingsEntity
import com.alaka_ala.flora.data.profile.local.entity.UserProfileEntity
import com.alaka_ala.flora.data.profile.local.entity.WatchHistoryEntity
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressDao
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Полностью in-memory источник для JVM-тестов репозиториев. Повторяет контракты
 * сортировки DAO; Flow пересчитывается при каждом изменении.
 */
class FakeProfileStore : ProfileStore {

    private data class FavoriteKey(val userId: String, val filmId: Int, val type: String)
    private data class HistoryKey(val userId: String, val filmId: Int, val type: String)
    private data class SessionKey(val userId: String, val sessionId: String)

    private val revision = MutableStateFlow(0L)
    private val users = linkedMapOf<String, UserProfileEntity>()
    private val favorites = linkedMapOf<FavoriteKey, FavoriteItemEntity>()
    private val history = linkedMapOf<HistoryKey, WatchHistoryEntity>()
    private val sessions = linkedMapOf<SessionKey, AppSessionEntity>()
    private val events = linkedMapOf<String, ActivityEventEntity>()
    private val settings = linkedMapOf<String, SettingsEntity>()
    private val resume = linkedMapOf<String, PlaybackProgressEntity>()

    var legacyBookmarkRows: Int = 0
    var sizeBytes: Long = 0L

    private fun bump() {
        revision.value += 1
    }

    private fun <T> observe(query: () -> T): Flow<T> = revision.map { query() }

    override val userProfileDao: UserProfileDao = object : UserProfileDao {
        override fun observe(userId: String): Flow<UserProfileEntity?> =
            observe { users[userId] }

        override suspend fun get(userId: String): UserProfileEntity? = users[userId]

        override suspend fun insertIgnore(profile: UserProfileEntity): Long {
            if (users.containsKey(profile.id)) return -1L
            users[profile.id] = profile
            bump()
            return 1L
        }

        override suspend fun update(profile: UserProfileEntity) {
            if (users.containsKey(profile.id)) {
                users[profile.id] = profile
                bump()
            }
        }

        override suspend fun touchLogin(userId: String, now: Long, schemaVersion: Int) {
            users[userId]?.let { row ->
                users[userId] = row.copy(
                    lastLoginAt = now,
                    schemaVersion = schemaVersion,
                )
                bump()
            }
        }

        override suspend fun delete(userId: String) {
            if (users.remove(userId) != null) bump()
        }
    }

    override val favoriteItemDao: FavoriteItemDao = object : FavoriteItemDao {
        override fun observeActive(userId: String): Flow<List<FavoriteItemEntity>> = observe {
            favorites.values
                .filter { it.userId == userId && it.isFavorite }
                .sortedWith(compareByDescending<FavoriteItemEntity> { it.addedAt }.thenBy { it.filmId })
        }

        override fun observeIsFavorite(userId: String, filmId: Int): Flow<Boolean> = observe {
            favorites.values.any { it.userId == userId && it.filmId == filmId && it.isFavorite }
        }

        override suspend fun isFavorite(userId: String, filmId: Int): Boolean =
            favorites.values.any { it.userId == userId && it.filmId == filmId && it.isFavorite }

        override suspend fun getByFilm(userId: String, filmId: Int): FavoriteItemEntity? =
            favorites.values
                .filter { it.userId == userId && it.filmId == filmId }
                .maxByOrNull { it.addedAt }

        override suspend fun upsert(item: FavoriteItemEntity) {
            favorites[item.key()] = item
            bump()
        }

        override suspend fun upsertAll(items: List<FavoriteItemEntity>) {
            items.forEach { favorites[it.key()] = it }
            bump()
        }

        override suspend fun deactivateAllTypes(userId: String, filmId: Int, now: Long) {
            favorites.values
                .filter { it.userId == userId && it.filmId == filmId && it.isFavorite }
                .forEach { favorites[it.key()] = it.copy(isFavorite = false, addedAt = now) }
            bump()
        }

        override suspend fun deactivate(userId: String, filmId: Int, type: String, now: Long) {
            favorites.values
                .filter {
                    it.userId == userId && it.filmId == filmId &&
                        it.type == type && it.isFavorite
                }
                .forEach { favorites[it.key()] = it.copy(isFavorite = false, addedAt = now) }
            bump()
        }

        override suspend fun clearActive(userId: String, now: Long) {
            favorites.values
                .filter { it.userId == userId && it.isFavorite }
                .forEach { favorites[it.key()] = it.copy(isFavorite = false, addedAt = now) }
            bump()
        }

        override suspend fun getAll(userId: String): List<FavoriteItemEntity> =
            favorites.values
                .filter { it.userId == userId }
                .sortedWith(compareBy<FavoriteItemEntity> { it.filmId }.thenBy { it.type })

        override suspend fun deleteAll(userId: String) {
            favorites.values.removeAll { it.userId == userId }
            bump()
        }
    }

    override val watchHistoryDao: WatchHistoryDao = object : WatchHistoryDao {
        override fun observeAll(userId: String): Flow<List<WatchHistoryEntity>> = observe {
            history.values
                .filter { it.userId == userId }
                .sortedWith(compareByDescending<WatchHistoryEntity> { it.lastWatchedAt }.thenBy { it.filmId })
        }

        override suspend fun getAll(userId: String): List<WatchHistoryEntity> =
            history.values
                .filter { it.userId == userId }
                .sortedWith(compareByDescending<WatchHistoryEntity> { it.lastWatchedAt }.thenBy { it.filmId })

        override suspend fun get(userId: String, filmId: Int, type: String): WatchHistoryEntity? =
            history[HistoryKey(userId, filmId, type)]

        override suspend fun upsert(item: WatchHistoryEntity) {
            history[item.key()] = item
            bump()
        }

        override suspend fun upsertAll(items: List<WatchHistoryEntity>) {
            items.forEach { history[it.key()] = it }
            bump()
        }

        override suspend fun delete(userId: String, filmId: Int, type: String) {
            history.remove(HistoryKey(userId, filmId, type))
            bump()
        }

        override suspend fun deleteAllTypes(userId: String, filmId: Int) {
            history.values.removeAll { it.userId == userId && it.filmId == filmId }
            bump()
        }

        override suspend fun deleteAll(userId: String) {
            history.values.removeAll { it.userId == userId }
            bump()
        }

        override suspend fun getOlderThan(userId: String, threshold: Long): List<WatchHistoryEntity> =
            history.values
                .filter { it.userId == userId && it.lastWatchedAt < threshold }
                .sortedBy { it.lastWatchedAt }
    }

    override val appSessionDao: AppSessionDao = object : AppSessionDao {
        override fun observeAll(userId: String): Flow<List<AppSessionEntity>> = observe {
            sessions.values
                .filter { it.userId == userId }
                .sortedWith(compareBy<AppSessionEntity> { it.startedAt }.thenBy { it.sessionId })
        }

        override suspend fun getAll(userId: String): List<AppSessionEntity> =
            sessions.values
                .filter { it.userId == userId }
                .sortedWith(compareBy<AppSessionEntity> { it.startedAt }.thenBy { it.sessionId })

        override suspend fun get(userId: String, sessionId: String): AppSessionEntity? =
            sessions[SessionKey(userId, sessionId)]

        override suspend fun getOpen(userId: String): List<AppSessionEntity> =
            sessions.values
                .filter { it.userId == userId && it.endedAt == null }
                .sortedWith(compareBy<AppSessionEntity> { it.startedAt }.thenBy { it.sessionId })

        override suspend fun insert(session: AppSessionEntity) {
            sessions[session.key()] = session
            bump()
        }

        override suspend fun insertAll(newSessions: List<AppSessionEntity>) {
            newSessions.forEach { sessions[it.key()] = it }
            bump()
        }

        override suspend fun updateSession(
            userId: String,
            sessionId: String,
            endedAt: Long?,
            durationSeconds: Long,
        ) {
            val key = SessionKey(userId, sessionId)
            sessions[key]?.let { sessions[key] = it.copy(endedAt = endedAt, durationSeconds = durationSeconds) }
            bump()
        }

        override suspend fun deleteAll(userId: String) {
            sessions.values.removeAll { it.userId == userId }
            bump()
        }
    }

    override val activityEventDao: ActivityEventDao = object : ActivityEventDao {
        override suspend fun getAll(userId: String): List<ActivityEventEntity> =
            events.values
                .filter { it.userId == userId }
                .sortedWith(compareBy<ActivityEventEntity> { it.timestamp }.thenBy { it.eventId })

        override suspend fun insert(event: ActivityEventEntity) {
            events[event.eventId] = event
            bump()
        }

        override suspend fun insertAll(newEvents: List<ActivityEventEntity>) {
            newEvents.forEach { events[it.eventId] = it }
            bump()
        }

        override suspend fun deleteAll(userId: String) {
            events.values.removeAll { it.userId == userId }
            bump()
        }
    }

    override val settingsDao: SettingsDao = object : SettingsDao {
        override fun observe(userId: String): Flow<SettingsEntity?> = observe { settings[userId] }

        override suspend fun get(userId: String): SettingsEntity? = settings[userId]

        override suspend fun upsert(item: SettingsEntity) {
            settings[item.userId] = item
            bump()
        }

        override suspend fun upsertAll(newSettings: List<SettingsEntity>) {
            newSettings.forEach { settings[it.userId] = it }
            bump()
        }

        override suspend fun delete(userId: String) {
            settings.remove(userId)
            bump()
        }
    }

    override val playbackProgressDao: PlaybackProgressDao = object : PlaybackProgressDao {
        override suspend fun upsert(progress: PlaybackProgressEntity) {
            resume[progress.movieId] = progress
            bump()
        }

        override suspend fun upsertAll(progress: List<PlaybackProgressEntity>) {
            progress.forEach { resume[it.movieId] = it }
            bump()
        }

        override suspend fun getById(movieId: String): PlaybackProgressEntity? = resume[movieId]

        override fun observeById(movieId: String): Flow<PlaybackProgressEntity?> =
            observe { resume[movieId] }

        override fun observeRecent(limit: Int): Flow<List<PlaybackProgressEntity>> = observe {
            resume.values
                .filter { !it.isFinished }
                .sortedByDescending { it.updatedAt }
                .take(limit)
        }

        override suspend fun delete(movieId: String) {
            resume.remove(movieId)
            bump()
        }

        override suspend fun getAll(): List<PlaybackProgressEntity> =
            resume.values.sortedByDescending { it.updatedAt }

        override suspend fun clearAll() {
            resume.clear()
            bump()
        }
    }

    override suspend fun <T> transaction(block: suspend () -> T): T = block()

    override suspend fun clearLegacyBookmarks() {
        legacyBookmarkRows = 0
    }

    override suspend fun databaseSizeBytes(): Long = sizeBytes

    private fun FavoriteItemEntity.key() = FavoriteKey(userId, filmId, type)
    private fun WatchHistoryEntity.key() = HistoryKey(userId, filmId, type)
    private fun AppSessionEntity.key() = SessionKey(userId, sessionId)
}
