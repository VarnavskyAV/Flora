package com.alaka_ala.flora.domain.account

import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import java.util.Locale

/**
 * Компактные снимки синхронизируемых сущностей. Они не зависят от FloraLib
 * и используются одновременно как содержимое очереди и как «тень» (shadow) —
 * последнее состояние, подтверждённое сервером.
 */
data class FavoriteMirror(
    val filmId: Int,
    val type: String,
    val title: String,
    val posterUrl: String? = null,
    val addedAt: Long = 0L,
) {
    companion object {
        fun of(item: FavoriteItem): FavoriteMirror = FavoriteMirror(
            filmId = item.filmId,
            type = MediaTypes.normalize(item.type),
            title = item.title,
            posterUrl = item.posterUrl,
            addedAt = item.addedAt,
        )

        fun keyOf(filmId: Int, type: String): String = "$filmId:${MediaTypes.normalize(type)}"
    }
}

data class HistoryMirror(
    val filmId: Int,
    val type: String,
    val title: String,
    val posterUrl: String? = null,
    val progressSeconds: Long = 0L,
    val totalDurationSeconds: Long = 0L,
    val status: String = "started",
    val lastWatchedAt: Long = 0L,
) {
    companion object {
        fun of(item: WatchHistory): HistoryMirror = HistoryMirror(
            filmId = item.filmId,
            type = MediaTypes.normalize(item.type),
            title = item.title,
            posterUrl = item.posterUrl,
            progressSeconds = item.progressSeconds,
            totalDurationSeconds = item.totalDurationSeconds,
            status = item.status.value,
            lastWatchedAt = item.lastWatchedAt,
        )

        fun keyOf(filmId: Int, type: String): String = "$filmId:${MediaTypes.normalize(type)}"
    }
}

data class ResumeMirror(
    val movieId: Int,
    val title: String = "",
    val seasonIndex: Int = 0,
    val episodeIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val translation: String? = null,
    val isFinished: Boolean = false,
    val wasPlaying: Boolean = false,
    val updatedAt: Long = 0L,
) {
    companion object {
        /** Сервер умеет хранить точки только для числовых Kinopoisk ID. */
        fun of(progress: PlaybackProgress): ResumeMirror? {
            val movieId = progress.movieId.toIntOrNull()?.takeIf { it > 0 } ?: return null
            return ResumeMirror(
                movieId = movieId,
                title = progress.title,
                seasonIndex = progress.seasonIndex.coerceAtLeast(0),
                episodeIndex = progress.episodeIndex.coerceAtLeast(0),
                positionMs = progress.positionMs.coerceAtLeast(0L),
                durationMs = progress.durationMs.coerceAtLeast(0L),
                translation = progress.translation,
                isFinished = progress.isFinished,
                wasPlaying = progress.wasPlaying,
                updatedAt = progress.updatedAt,
            )
        }
    }
}

/** На сервере у настроек только два поля; автоудаление истории остаётся локальным. */
data class SettingsMirror(
    val theme: String,
    val language: String,
)

data class AppearanceMirror(
    val themeMode: String,
    val colors: Map<String, String>,
) {
    companion object {
        fun of(appearance: ProfileAppearance): AppearanceMirror {
            val colors = LinkedHashMap<String, String>()
            colors["accent"] = argbToHex(appearance.primaryArgb)
            colors["secondary"] = argbToHex(appearance.secondaryArgb)
            colors["background"] = argbToHex(appearance.backgroundArgb)
            colors["navSameAsBackground"] = appearance.navSameAsBackground.toString()
            colors["playerControlStyle"] = appearance.playerControlStyle
            appearance.playerFocusArgb?.let { colors["playerFocus"] = argbToHex(it) }
            appearance.playerSelectedArgb?.let { colors["playerSelected"] = argbToHex(it) }
            appearance.playerInactiveArgb?.let { colors["playerInactive"] = argbToHex(it) }
            return AppearanceMirror(
                themeMode = appearance.themeMode.trim().lowercase(Locale.ROOT),
                colors = colors,
            )
        }

        fun argbToHex(value: Long): String =
            String.format(Locale.ROOT, "#%06X", value and 0xFFFFFFL)
    }
}

/**
 * Событие активности. События неизменяемы и отправляются на сервер пачками;
 * сервер дедуплицирует их по (userId, eventId), поэтому повтор после сетевой
 * ошибки безопасен.
 */
data class EventMirror(
    val eventId: String,
    val type: String,
    val timestamp: Long,
    val metadata: Map<String, String> = emptyMap(),
) {
    fun cursor(): EventCursor = EventCursor(timestamp = timestamp, eventId = eventId)

    /** События сравниваются по (timestamp, eventId) — в этом же порядке их отдаёт Room. */
    fun isAfter(cursor: EventCursor?): Boolean =
        cursor == null ||
            timestamp > cursor.timestamp ||
            (timestamp == cursor.timestamp && eventId > cursor.eventId)

    companion object {
        fun of(event: ActivityEvent): EventMirror = EventMirror(
            eventId = event.eventId,
            type = event.type,
            timestamp = event.timestamp,
            metadata = event.metadata,
        )

        val ORDER: Comparator<EventMirror> =
            compareBy<EventMirror> { it.timestamp }.thenBy { it.eventId }
    }
}

/** Позиция последнего обработанного события в локальном журнале. */
data class EventCursor(
    val timestamp: Long,
    val eventId: String,
) {
    fun isBefore(other: EventCursor): Boolean =
        timestamp < other.timestamp ||
            (timestamp == other.timestamp && eventId < other.eventId)
}

/**
 * Сессия активности (время на переднем плане). Сервер принимает старт/конец и
 * длительность, upsert по sessionId; более поздние end/длительность не откатываются.
 */
data class SessionMirror(
    val sessionId: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val durationSeconds: Long = 0L,
) {
    companion object {
        fun of(session: AppSession): SessionMirror = SessionMirror(
            sessionId = session.sessionId,
            startedAt = session.startedAt,
            endedAt = session.endedAt,
            durationSeconds = session.durationSeconds.coerceAtLeast(0L),
        )

        val ORDER: Comparator<SessionMirror> =
            compareBy<SessionMirror> { it.startedAt }.thenBy { it.sessionId }
    }
}

/**
 * Локальный снимок синхронизируемых данных. Все поля опциональны: если какой-то
 * поток ещё не успел отдать значение, соответствующая группа просто не меняется.
 */
data class LocalProfileSnapshot(
    val favorites: List<FavoriteItem> = emptyList(),
    val history: List<WatchHistory> = emptyList(),
    val resumes: List<PlaybackProgress> = emptyList(),
    val settings: UserSettings? = null,
    val appearance: ProfileAppearance? = null,
    val events: List<ActivityEvent> = emptyList(),
    val sessions: List<AppSession> = emptyList(),
)

/** Последнее состояние, успешно отправленное на сервер. */
data class SyncShadow(
    val favorites: Map<String, FavoriteMirror> = emptyMap(),
    val history: Map<String, HistoryMirror> = emptyMap(),
    val resumes: Map<String, ResumeMirror> = emptyMap(),
    val settings: SettingsMirror? = null,
    val appearance: AppearanceMirror? = null,
    val eventCursor: EventCursor? = null,
    val sessions: Map<String, SessionMirror> = emptyMap(),
)

/** Очередь операций. Внутри группы операции схлопываются по ключу сущности. */
data class SyncOutbox(
    val favoriteUpserts: Map<String, FavoriteMirror> = emptyMap(),
    val favoriteRemovals: Set<Int> = emptySet(),
    val favoritesClear: Boolean = false,
    val historyUpserts: Map<String, HistoryMirror> = emptyMap(),
    val historyRemovals: Set<Int> = emptySet(),
    val historyClear: Boolean = false,
    val resumeUpserts: Map<String, ResumeMirror> = emptyMap(),
    val resumeRemovals: Set<Int> = emptySet(),
    val resumesClear: Boolean = false,
    val settings: SettingsMirror? = null,
    val appearance: AppearanceMirror? = null,
    val pendingEvents: Map<String, EventMirror> = emptyMap(),
    val pendingSessions: Map<String, SessionMirror> = emptyMap(),
) {
    fun isEmpty(): Boolean =
        favoriteUpserts.isEmpty() && favoriteRemovals.isEmpty() && !favoritesClear &&
            historyUpserts.isEmpty() && historyRemovals.isEmpty() && !historyClear &&
            resumeUpserts.isEmpty() && resumeRemovals.isEmpty() && !resumesClear &&
            settings == null && appearance == null && pendingEvents.isEmpty() &&
            pendingSessions.isEmpty()

    fun pendingCount(): Int {
        var count = 0
        count += favoriteUpserts.size + favoriteRemovals.size + if (favoritesClear) 1 else 0
        count += historyUpserts.size + historyRemovals.size + if (historyClear) 1 else 0
        count += resumeUpserts.size + resumeRemovals.size + if (resumesClear) 1 else 0
        count += if (settings != null) 1 else 0
        count += if (appearance != null) 1 else 0
        count += pendingEvents.size
        count += pendingSessions.size
        return count
    }
}

/**
 * Состояние синхронизации, которое переживает перезапуск приложения.
 * [accountId] привязывает «тень» и очередь к конкретному аккаунту Flora.
 */
data class PersistedSyncState(
    val accountId: String = "",
    val shadow: SyncShadow = SyncShadow(),
    val outbox: SyncOutbox = SyncOutbox(),
    val lastSyncedAt: Long? = null,
)

interface SyncStatePersistence {
    fun load(): PersistedSyncState?

    fun save(state: PersistedSyncState)
}

/**
 * Абстракция над FloraLib. Реализация живёт в data-слое; домен и UI
 * не знают о библиотеке. Все методы должны бросать исходные ошибки сети/API,
 * решение о повторе принимает менеджер аккаунта.
 */
interface FloraProfileRemote {
    /** Проверка связи и валидности токена. */
    suspend fun ping()

    suspend fun clearFavorites()

    suspend fun upsertFavorite(value: FavoriteMirror)

    suspend fun removeFavorite(filmId: Int)

    suspend fun clearHistory()

    suspend fun upsertHistory(value: HistoryMirror)

    suspend fun removeHistory(filmId: Int)

    suspend fun clearResumes()

    suspend fun upsertResume(value: ResumeMirror)

    suspend fun removeResume(movieId: Int)

    suspend fun updateSettings(value: SettingsMirror)

    suspend fun updateAppearance(value: AppearanceMirror)

    /** Один батч событий активности (не более 500 за вызов API). */
    suspend fun sendEvents(events: List<EventMirror>)

    /** Один батч сессий активности (не более 500 за вызов API). */
    suspend fun sendSessions(sessions: List<SessionMirror>)
}

/** Одна операция, готовая к отправке. Порядок групп фиксирован движком. */
sealed interface PendingOperation {
    data object ClearFavorites : PendingOperation

    data class UpsertFavorite(
        val key: String,
        val value: FavoriteMirror,
    ) : PendingOperation

    data class RemoveFavorite(val filmId: Int) : PendingOperation

    data object ClearHistory : PendingOperation

    data class UpsertHistory(
        val key: String,
        val value: HistoryMirror,
    ) : PendingOperation

    data class RemoveHistory(val filmId: Int) : PendingOperation

    data object ClearResumes : PendingOperation

    data class UpsertResume(val value: ResumeMirror) : PendingOperation

    data class RemoveResume(val movieId: Int) : PendingOperation

    data class UpdateSettings(val value: SettingsMirror) : PendingOperation

    data class UpdateAppearance(val value: AppearanceMirror) : PendingOperation

    data class SendEvents(val events: List<EventMirror>) : PendingOperation

    data class SendSessions(val sessions: List<SessionMirror>) : PendingOperation
}

enum class SyncOperationOutcome {
    /** Сервер принял операцию: «тень» обновляется, операция снимается с очереди. */
    COMPLETED,

    /** Сервер окончательно отклонил операцию: она снимается, «тень» не меняется. */
    DROPPED,
}
