package com.alaka_ala.flora.data.account.flora

import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupSnapshot
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.PROFILE_SCHEMA_VERSION
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileAppearanceDefaults
import com.alaka_ala.flora.domain.profile.model.ProfileOnboarding
import com.alaka_ala.flora.domain.profile.model.ProfileUpdatePreferences
import com.alaka_ala.flora.domain.profile.model.SearchHistoryEntry
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import java.time.Instant
import java.time.OffsetDateTime
import java.util.Locale

/** Локальные данные, которые нужны, чтобы не потерять поля, отсутствующие на сервере. */
internal data class ServerMergeContext(
    val localProfile: UserProfile? = null,
    val localFavorites: Map<String, FavoriteItem> = emptyMap(),
    val localHistory: Map<String, WatchHistory> = emptyMap(),
    val localResumes: Map<String, PlaybackProgress> = emptyMap(),
    val localSettings: UserSettings? = null,
    val localAppearance: ProfileAppearance = ProfileAppearance(),
)

internal fun favoriteMergeKey(filmId: Int, type: String): String =
    "$filmId|${MediaTypes.normalize(type)}"

internal fun historyMergeKey(filmId: Int, type: String): String =
    "$filmId|${MediaTypes.normalize(type)}"

/**
 * Превращает ответ `GET /profile/export` (Flora API) в снимок локального формата
 * `flora.profile`, который затем кодируется штатным ProfileBackupCodec и
 * применяется через ProfileRepository.importProfile(MERGE).
 *
 * Сервер не хранит часть локальных полей (жанры, источник плеера, срок
 * автоудаления, часть цветов оформления), поэтому они подставляются из
 * [context], чтобы pull не обнулял их. Профиль (никнейм/аватар) остаётся
 * локальным: серверная копия не должна переписывать личность устройства.
 */
internal class ServerProfileBackupMapper {

    fun toBackupSnapshot(
        export: JsonObject,
        settingsUpdatedAt: Long,
        appearanceUpdatedAt: Long,
        context: ServerMergeContext,
        exportedAtFallback: Long,
    ): ProfileBackupSnapshot {
        val exportedAt = parseIsoMillis(export.string("exportedAt")) ?: exportedAtFallback
        val profileJson = export.obj("profile")
        val localProfile = context.localProfile
        val profile = UserProfile(
            id = LOCAL_USER_ID,
            nickname = ProfileRules.normalizeNickname(localProfile?.nickname.orEmpty())
                ?: ProfileRules.normalizeNickname(profileJson?.string("nickname").orEmpty())
                ?: ProfileRules.DEFAULT_NICKNAME,
            avatarUri = localProfile?.avatarUri ?: profileJson?.text("avatarUri", 2048),
            createdAt = localProfile?.createdAt
                ?: parseIsoMillis(profileJson?.string("createdAt"))
                ?: exportedAt,
            lastLoginAt = maxOf(
                localProfile?.lastLoginAt ?: 0L,
                parseIsoMillis(profileJson?.string("lastLoginAt")) ?: 0L,
            ),
            updatedAt = localProfile?.updatedAt ?: 0L,
            schemaVersion = PROFILE_SCHEMA_VERSION,
        )

        val favorites = ArrayList<FavoriteItem>()
        export.array("favorites")?.forEach { element ->
            val item = element.obj() ?: return@forEach
            val filmId = item.long("filmId")?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }
                ?: return@forEach
            val type = MediaTypes.normalize(item.string("type"))
            val id = filmId.toInt()
            favorites += FavoriteItem(
                userId = LOCAL_USER_ID,
                filmId = id,
                type = type,
                title = item.text("title", 500).orEmpty(),
                posterUrl = item.text("posterUrl", 2048),
                addedAt = parseIsoMillis(item.string("addedAt")) ?: exportedAt,
                isFavorite = item.bool("isFavorite") ?: true,
                genres = context.localFavorites[favoriteMergeKey(id, type)]?.genres.orEmpty(),
            )
        }

        val history = ArrayList<WatchHistory>()
        export.array("watchHistory")?.forEach { element ->
            val item = element.obj() ?: return@forEach
            val filmId = item.long("filmId")?.takeIf { it in 1L..Int.MAX_VALUE.toLong() }
                ?: return@forEach
            val type = MediaTypes.normalize(item.string("type"))
            val id = filmId.toInt()
            history += WatchHistory(
                userId = LOCAL_USER_ID,
                filmId = id,
                type = type,
                title = item.text("title", 500).orEmpty(),
                posterUrl = item.text("posterUrl", 2048),
                progressSeconds = (item.long("progressSeconds") ?: 0L).coerceAtLeast(0L),
                totalDurationSeconds = (item.long("totalDurationSeconds") ?: 0L).coerceAtLeast(0L),
                lastWatchedAt = parseIsoMillis(item.string("lastWatchedAt")) ?: exportedAt,
                status = remoteWatchStatus(item.string("status")),
                genres = context.localHistory[historyMergeKey(id, type)]?.genres.orEmpty(),
            )
        }

        val historyByMovie = history.associateBy { it.filmId.toString() }
        val resumes = ArrayList<PlaybackProgress>()
        export.array("resumePoints")?.forEach { element ->
            val item = element.obj() ?: return@forEach
            val movieId = item.idString("movieId") ?: return@forEach
            val local = context.localResumes[movieId]
            val movie = historyByMovie[movieId]
            val updatedAt = parseIsoMillis(item.string("updatedAt")) ?: exportedAt
            val fallbackSource = PlayerSourceRegistry.default
            resumes += PlaybackProgress(
                movieId = movieId,
                title = (item.text("title", 500) ?: local?.title ?: movie?.title.orEmpty()).take(500),
                type = (local?.type ?: movie?.type ?: MediaTypes.MOVIE).take(32),
                posterUrl = (local?.posterUrl ?: movie?.posterUrl)?.take(2048),
                sourceId = local?.sourceId?.takeIf { it.isNotBlank() }?.take(64)
                    ?: fallbackSource.id.value,
                sourceTitle = (local?.sourceTitle ?: fallbackSource.title).take(128),
                translation = (item.text("translation", 128) ?: local?.translation)?.take(256),
                translationIndex = (local?.translationIndex ?: 0).coerceAtLeast(0),
                seasonNumber = local?.seasonNumber?.takeIf { it >= 0 },
                episodeNumber = local?.episodeNumber?.takeIf { it >= 0 },
                seasonIndex = (item.long("seasonIndex") ?: 0L).coerceIn(0L, 10_000L).toInt(),
                episodeIndex = (item.long("episodeIndex") ?: 0L).coerceIn(0L, 100_000L).toInt(),
                positionMs = (item.long("positionMs") ?: 0L).coerceAtLeast(0L),
                durationMs = (item.long("durationMs") ?: 0L).coerceAtLeast(0L),
                subtitleKey = local?.subtitleKey?.take(512),
                audioTrackIndex = local?.audioTrackIndex?.takeIf { it >= 0 },
                wasPlaying = item.bool("wasPlaying") ?: local?.wasPlaying ?: true,
                isFinished = item.bool("isFinished") ?: local?.isFinished ?: false,
                createdAt = local?.createdAt ?: updatedAt,
                updatedAt = updatedAt,
            )
        }

        val events = ArrayList<ActivityEvent>()
        export.array("activityEvents")?.forEach { element ->
            val item = element.obj() ?: return@forEach
            // Локальный формат допускает eventId до 64 символов; более длинные
            // серверные ID пропускаем, чтобы не сорвать весь pull.
            val eventId = item.string("eventId")?.trim()
                ?.takeIf { it.length in 1..64 }
                ?: return@forEach
            val type = item.text("type", 64) ?: return@forEach
            events += ActivityEvent(
                userId = LOCAL_USER_ID,
                eventId = eventId,
                type = type,
                timestamp = parseIsoMillis(item.string("timestamp")) ?: exportedAt,
                metadata = item.obj("metadata").toStringMap(),
            )
        }

        val sessions = ArrayList<AppSession>()
        export.array("sessions")?.forEach { element ->
            val item = element.obj() ?: return@forEach
            val sessionId = item.string("sessionId")?.trim()
                ?.takeIf { it.length in 1..64 }
                ?: return@forEach
            val startedAt = parseIsoMillis(item.string("startedAt")) ?: return@forEach
            sessions += AppSession(
                userId = LOCAL_USER_ID,
                sessionId = sessionId,
                startedAt = startedAt,
                endedAt = parseIsoMillis(item.string("endedAt"))?.takeIf { it >= startedAt },
                durationSeconds = (item.long("durationSeconds") ?: 0L)
                    .coerceIn(0L, MAX_SESSION_DURATION_SECONDS),
            )
        }

        val remoteSettings = export.obj("settings")
        val localSettings = context.localSettings
        val settings = UserSettings(
            userId = LOCAL_USER_ID,
            theme = remoteSettings?.text("theme", 32)?.lowercase(Locale.ROOT)
                ?.takeIf { it.none(Char::isISOControl) }
                ?: localSettings?.theme ?: ProfileRules.DEFAULT_THEME,
            language = remoteSettings?.text("language", 16)?.lowercase(Locale.ROOT)
                ?.takeIf { it.length in 2..16 && it.none(Char::isISOControl) }
                ?: localSettings?.language ?: ProfileRules.DEFAULT_LANGUAGE,
            autoDeleteHistoryDays = localSettings?.autoDeleteHistoryDays ?: 0,
            updatedAt = settingsUpdatedAt,
        )

        val localAppearance = context.localAppearance
        val remoteAppearance = export.obj("appearance")
        val remoteColors = remoteAppearance?.obj("colors")
        val appearance = ProfileAppearance(
            themeMode = remoteAppearance?.string("themeMode")
                ?.trim()?.uppercase(Locale.ROOT)
                ?.takeIf { it in ProfileAppearanceDefaults.themeModes }
                ?: localAppearance.themeMode,
            primaryArgb = remoteColors?.color("accent") ?: localAppearance.primaryArgb,
            secondaryArgb = remoteColors?.color("secondary") ?: localAppearance.secondaryArgb,
            backgroundArgb = remoteColors?.color("background") ?: localAppearance.backgroundArgb,
            navSameAsBackground = remoteColors?.bool("navSameAsBackground")
                ?: localAppearance.navSameAsBackground,
            playerControlStyle = remoteColors?.string("playerControlStyle")
                ?.takeIf { it in ProfileAppearanceDefaults.playerControlStyles }
                ?: localAppearance.playerControlStyle,
            playerFocusArgb = remoteColors?.color("playerFocus") ?: localAppearance.playerFocusArgb,
            playerSelectedArgb = remoteColors?.color("playerSelected") ?: localAppearance.playerSelectedArgb,
            playerInactiveArgb = remoteColors?.color("playerInactive") ?: localAppearance.playerInactiveArgb,
            updatedAt = appearanceUpdatedAt,
        )

        val searchHistory = parseSearchHistory(export, exportedAt)
        val onboarding = parseOnboarding(export.obj("onboarding"), exportedAt)
        val updatePreferences = parseUpdatePreferences(export.obj("updatePreferences"))

        // Локальный формат имеет те же лимиты, что и импорт файла. Серверные
        // данные могут быть больше — оставляем самые свежие записи, чтобы pull
        // не падал на валидации и не терял весь профиль целиком.
        val limitedFavorites = favorites
            .sortedWith(compareBy<FavoriteItem> { it.addedAt }.thenBy { it.filmId })
            .takeLast(ProfileRules.MAX_FAVORITES)
        val limitedHistory = history
            .sortedWith(compareBy<WatchHistory> { it.lastWatchedAt }.thenBy { it.filmId })
            .takeLast(ProfileRules.MAX_HISTORY)
        // Локально хранится одна точка на фильм; из серверных сезонов берём самую
        // свежую, иначе локальный декодер отклонит дубликат movieId.
        val resumesByMovie = LinkedHashMap<String, PlaybackProgress>()
        resumes.forEach { current ->
            val existing = resumesByMovie[current.movieId]
            if (existing == null || current.updatedAt > existing.updatedAt) {
                resumesByMovie[current.movieId] = current
            }
        }
        val limitedResumes = resumesByMovie.values
            .sortedWith(compareBy<PlaybackProgress> { it.updatedAt }.thenBy { it.movieId })
            .takeLast(ProfileRules.MAX_RESUME_POINTS)
        val limitedEvents = events
            .sortedWith(compareBy<ActivityEvent> { it.timestamp }.thenBy { it.eventId })
            .takeLast(ProfileRules.MAX_EVENTS)
        val limitedSessions = sessions
            .sortedWith(compareBy<AppSession> { it.startedAt }.thenBy { it.sessionId })
            .takeLast(ProfileRules.MAX_SESSIONS)

        return ProfileBackupSnapshot(
            profile = profile,
            favorites = limitedFavorites,
            watchHistory = limitedHistory,
            sessions = limitedSessions,
            events = limitedEvents,
            settings = settings,
            resumePoints = limitedResumes,
            searchHistory = searchHistory,
            appearance = appearance,
            onboarding = onboarding,
            updatePreferences = updatePreferences,
        )
    }

    private fun parseSearchHistory(export: JsonObject, fallbackTime: Long): List<SearchHistoryEntry> {
        val merged = LinkedHashMap<String, SearchHistoryEntry>()
        export.array("searchHistory")?.forEach { element ->
            val query: String?
            val lastUsedAt: Long
            if (element.isJsonObject) {
                val item = element.asJsonObject
                query = item.string("query")
                lastUsedAt = item.timestamp("lastUsedAt") ?: fallbackTime
            } else if (element.isJsonPrimitive && element.asJsonPrimitive.isString) {
                query = element.asString
                lastUsedAt = fallbackTime
            } else {
                query = null
                lastUsedAt = fallbackTime
            }
            val normalized = query?.let(SearchHistoryRules::normalize) ?: return@forEach
            val key = SearchHistoryRules.key(normalized)
            val existing = merged[key]
            if (existing == null || lastUsedAt > existing.lastUsedAt) {
                merged[key] = SearchHistoryEntry(normalized, lastUsedAt)
            }
        }
        return merged.values
            .sortedWith(
                compareByDescending<SearchHistoryEntry> { it.lastUsedAt }
                    .thenBy { SearchHistoryRules.key(it.query) }
            )
            .take(SearchHistoryRules.MAX_ITEMS)
    }

    private fun parseOnboarding(value: JsonObject?, fallbackTime: Long): ProfileOnboarding {
        if (value == null) return ProfileOnboarding()
        return ProfileOnboarding(
            permissionsOnboardingShown = value.bool("permissionsOnboardingShown") ?: false,
            updatedAt = value.timestamp("updatedAt") ?: fallbackTime,
        )
    }

    private fun parseUpdatePreferences(value: JsonObject?): ProfileUpdatePreferences {
        if (value == null) return ProfileUpdatePreferences()
        return ProfileUpdatePreferences(
            dismissedVersionCode = (value.long("dismissedVersionCode") ?: 0L).coerceAtLeast(0L),
            updatedAt = value.timestamp("updatedAt") ?: 0L,
        )
    }
}

private const val MAX_SESSION_DURATION_SECONDS = 31L * 24L * 60L * 60L

private fun remoteWatchStatus(raw: String?): WatchStatus = when (raw?.trim()?.lowercase(Locale.ROOT)) {
    "completed", "finished" -> WatchStatus.COMPLETED
    else -> WatchStatus.STARTED
}

internal fun parseIsoMillis(value: String?): Long? {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return runCatching { Instant.parse(raw).toEpochMilli() }.getOrNull()
        ?: runCatching { OffsetDateTime.parse(raw).toInstant().toEpochMilli() }.getOrNull()
}

private fun JsonElement?.obj(): JsonObject? =
    if (this != null && isJsonObject) asJsonObject else null

private fun JsonObject.obj(name: String): JsonObject? = get(name).obj()

private fun JsonObject.array(name: String): JsonArray? =
    get(name)?.takeIf { it.isJsonArray }?.asJsonArray

private fun JsonObject.string(name: String): String? {
    val element = get(name) ?: return null
    if (!element.isJsonPrimitive) return null
    val primitive = element.asJsonPrimitive
    return if (primitive.isString) primitive.asString else null
}

private fun JsonObject.text(name: String, maxLength: Int): String? =
    string(name)?.trim()?.takeIf { it.isNotEmpty() }?.take(maxLength)

private fun JsonObject.long(name: String): Long? {
    val element = get(name) ?: return null
    if (!element.isJsonPrimitive) return null
    val primitive = element.asJsonPrimitive
    return when {
        primitive.isNumber -> runCatching { primitive.asLong }.getOrNull()
        primitive.isString -> primitive.asString.trim().toLongOrNull()
        else -> null
    }
}

/** В JSONB-полях сервера дата может быть как ISO-строкой, так и epoch-миллисекундами. */
private fun JsonObject.timestamp(name: String): Long? =
    long(name)?.takeIf { it > 0L } ?: parseIsoMillis(string(name))

private fun JsonObject.bool(name: String): Boolean? {
    val element = get(name) ?: return null
    if (!element.isJsonPrimitive) return null
    val primitive = element.asJsonPrimitive
    return when {
        primitive.isBoolean -> primitive.asBoolean
        primitive.isString -> when (primitive.asString.trim().lowercase(Locale.ROOT)) {
            "true" -> true
            "false" -> false
            else -> null
        }

        else -> null
    }
}

private fun JsonObject.idString(name: String): String? {
    val element = get(name) ?: return null
    if (!element.isJsonPrimitive) return null
    val primitive = element.asJsonPrimitive
    val raw = when {
        primitive.isNumber -> runCatching { primitive.asLong.toString() }.getOrNull()
        primitive.isString -> primitive.asString.trim()
        else -> null
    } ?: return null
    return raw.takeIf { it.isNotBlank() && it.length <= 64 }
}

private fun JsonObject?.color(name: String): Long? {
    val raw = this?.string(name)?.trim()?.removePrefix("#") ?: return null
    val value = raw.toLongOrNull(16) ?: return null
    return when (raw.length) {
        6 -> 0xFF000000L or value
        8 -> value.takeIf { it in 0L..0xFFFFFFFFL }
        else -> null
    }
}

private fun JsonObject?.toStringMap(): Map<String, String> {
    if (this == null) return emptyMap()
    val result = LinkedHashMap<String, String>()
    for ((key, value) in entrySet()) {
        if (result.size >= 50) break
        if (key.isBlank()) continue
        val text = when {
            value == null || value.isJsonNull -> ""
            value.isJsonPrimitive -> value.asString
            else -> value.toString()
        }
        result[key.take(64)] = text.take(1024)
    }
    return result
}
