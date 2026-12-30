package com.alaka_ala.flora.data.profile.local.backup

import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.EXPORT_FORMAT
import com.alaka_ala.flora.domain.profile.model.EXPORT_SCHEMA_VERSION
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.MediaTypes
import com.alaka_ala.flora.domain.profile.model.PROFILE_SCHEMA_VERSION
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileAppearanceDefaults
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOnboarding
import com.alaka_ala.flora.domain.profile.model.ProfileUpdatePreferences
import com.alaka_ala.flora.domain.profile.model.SearchHistoryEntry
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.profile.model.WatchStatus
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.math.BigDecimal
import java.math.BigInteger
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

internal data class ProfileBackupSnapshot(
    val profile: UserProfile,
    val favorites: List<FavoriteItem>,
    val watchHistory: List<WatchHistory>,
    val sessions: List<AppSession>,
    val events: List<ActivityEvent>,
    val settings: UserSettings,
    val resumePoints: List<PlaybackProgress>,
    val searchHistory: List<SearchHistoryEntry> = emptyList(),
    val appearance: ProfileAppearance = ProfileAppearance(),
    val onboarding: ProfileOnboarding = ProfileOnboarding(),
    val updatePreferences: ProfileUpdatePreferences = ProfileUpdatePreferences(),
)

internal data class EncodedProfileBackup(
    val json: String,
    val checksum: String,
)

internal data class DecodedProfileBackup(
    val snapshot: ProfileBackupSnapshot,
    val exportedAt: Long,
    val sourceAppVersion: String,
    val schemaVersion: Int,
)

internal class ProfileBackupException(
    val failure: ProfileFailure,
    val details: String? = null,
) : Exception(details ?: failure.name)

/**
 * Кодек формата `flora.profile`. Контрольная сумма считается по каноническому
 * JSON (ключи объектов отсортированы), поэтому пробелы и порядок ключей не важны.
 */
internal class ProfileBackupCodec {

    private val gson: Gson = GsonBuilder()
        .serializeNulls()
        .disableHtmlEscaping()
        .create()
    private val prettyGson: Gson = gson.newBuilder().setPrettyPrinting().create()

    fun encode(snapshot: ProfileBackupSnapshot, exportedAt: Long, appVersion: String): EncodedProfileBackup {
        val data = ProfileBackupData(
            profile = BackupProfile(
                id = snapshot.profile.id,
                nickname = snapshot.profile.nickname,
                avatarUri = snapshot.profile.avatarUri,
                createdAt = snapshot.profile.createdAt,
                lastLoginAt = snapshot.profile.lastLoginAt,
                updatedAt = snapshot.profile.updatedAt,
                schemaVersion = snapshot.profile.schemaVersion,
            ),
            favorites = snapshot.favorites.map {
                BackupFavorite(
                    userId = it.userId,
                    filmId = it.filmId,
                    type = it.type,
                    title = it.title,
                    posterUrl = it.posterUrl,
                    addedAt = it.addedAt,
                    isFavorite = it.isFavorite,
                    genres = it.genres,
                )
            },
            watchHistory = snapshot.watchHistory.map {
                BackupHistory(
                    userId = it.userId,
                    filmId = it.filmId,
                    type = it.type,
                    title = it.title,
                    posterUrl = it.posterUrl,
                    progressSeconds = it.progressSeconds,
                    totalDurationSeconds = it.totalDurationSeconds,
                    lastWatchedAt = it.lastWatchedAt,
                    status = it.status.value,
                    genres = it.genres,
                )
            },
            sessions = snapshot.sessions.map {
                BackupSession(
                    userId = it.userId,
                    sessionId = it.sessionId,
                    startedAt = it.startedAt,
                    endedAt = it.endedAt,
                    durationSeconds = it.durationSeconds,
                )
            },
            activityEvents = snapshot.events.map {
                BackupEvent(
                    userId = it.userId,
                    eventId = it.eventId,
                    type = it.type,
                    timestamp = it.timestamp,
                    metadata = it.metadata,
                )
            },
            settings = BackupSettings(
                userId = snapshot.settings.userId,
                theme = snapshot.settings.theme,
                language = snapshot.settings.language,
                autoDeleteHistoryDays = snapshot.settings.autoDeleteHistoryDays,
                updatedAt = snapshot.settings.updatedAt,
            ),
            resumePoints = snapshot.resumePoints.map {
                BackupResumePoint(
                    movieId = it.movieId,
                    title = it.title,
                    type = it.type,
                    posterUrl = it.posterUrl,
                    sourceId = it.sourceId,
                    sourceTitle = it.sourceTitle,
                    translation = it.translation,
                    translationIndex = it.translationIndex,
                    seasonNumber = it.seasonNumber,
                    episodeNumber = it.episodeNumber,
                    seasonIndex = it.seasonIndex,
                    episodeIndex = it.episodeIndex,
                    positionMs = it.positionMs,
                    durationMs = it.durationMs,
                    subtitleKey = it.subtitleKey,
                    audioTrackIndex = it.audioTrackIndex,
                    wasPlaying = it.wasPlaying,
                    isFinished = it.isFinished,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            searchHistory = snapshot.searchHistory.map {
                BackupSearchQuery(
                    query = it.query,
                    lastUsedAt = it.lastUsedAt,
                )
            },
            appearance = BackupAppearance(
                themeMode = snapshot.appearance.themeMode,
                primaryArgb = snapshot.appearance.primaryArgb,
                secondaryArgb = snapshot.appearance.secondaryArgb,
                backgroundArgb = snapshot.appearance.backgroundArgb,
                navSameAsBackground = snapshot.appearance.navSameAsBackground,
                playerControlStyle = snapshot.appearance.playerControlStyle,
                playerFocusArgb = snapshot.appearance.playerFocusArgb,
                playerSelectedArgb = snapshot.appearance.playerSelectedArgb,
                playerInactiveArgb = snapshot.appearance.playerInactiveArgb,
                updatedAt = snapshot.appearance.updatedAt,
            ),
            onboarding = BackupOnboarding(
                permissionsOnboardingShown = snapshot.onboarding.permissionsOnboardingShown,
                updatedAt = snapshot.onboarding.updatedAt,
            ),
            updatePreferences = BackupUpdatePreferences(
                dismissedVersionCode = snapshot.updatePreferences.dismissedVersionCode,
                updatedAt = snapshot.updatePreferences.updatedAt,
            ),
        )
        val dataTree = gson.toJsonTree(data)
        val checksum = checksum(dataTree)
        val root = JsonObject().apply {
            addProperty("format", EXPORT_FORMAT)
            addProperty("schemaVersion", EXPORT_SCHEMA_VERSION)
            addProperty("exportedAt", exportedAt)
            addProperty("appVersion", appVersion)
            addProperty("checksum", checksum)
            add("data", dataTree)
        }
        return EncodedProfileBackup(json = prettyGson.toJson(root), checksum = checksum)
    }

    fun decode(json: String): DecodedProfileBackup {
        if (json.isBlank()) fail(ProfileFailure.INVALID_JSON, "empty")
        if (json.length > ProfileRules.MAX_BACKUP_CHARS) {
            fail(ProfileFailure.INVALID_FORMAT, "file too large")
        }
        val rootElement = try {
            JsonParser.parseString(json)
        } catch (e: RuntimeException) {
            fail(ProfileFailure.INVALID_JSON, "malformed json")
        }
        val root = rootElement as? JsonObject
            ?: fail(ProfileFailure.INVALID_FORMAT, "root is not an object")

        val format = root.string("format")
        if (format != EXPORT_FORMAT) fail(ProfileFailure.INVALID_FORMAT, "format")

        val schemaVersion = root.int("schemaVersion")
        if (schemaVersion > EXPORT_SCHEMA_VERSION) {
            fail(ProfileFailure.UNSUPPORTED_SCHEMA_VERSION, "schema=$schemaVersion")
        }
        if (schemaVersion < 1) fail(ProfileFailure.INVALID_FORMAT, "schema=$schemaVersion")

        val exportedAt = root.long("exportedAt")
        if (exportedAt < 0L) fail(ProfileFailure.VALIDATION_FAILED, "exportedAt")
        val appVersion = root.string("appVersion")
        if (appVersion.length > 64) fail(ProfileFailure.VALIDATION_FAILED, "appVersion")
        val expectedChecksum = root.string("checksum")
        if (!CHECKSUM_REGEX.matches(expectedChecksum)) {
            fail(ProfileFailure.INVALID_FORMAT, "checksum format")
        }

        val dataTree = root.get("data") as? JsonObject
            ?: fail(ProfileFailure.INVALID_FORMAT, "data")
        val actualChecksum = checksum(dataTree)
        val actualBytes = actualChecksum.toByteArray(StandardCharsets.US_ASCII)
        val expectedBytes = expectedChecksum.toByteArray(StandardCharsets.US_ASCII)
        if (!MessageDigest.isEqual(actualBytes, expectedBytes)) {
            fail(ProfileFailure.CHECKSUM_MISMATCH, "checksum")
        }
        val data = try {
            gson.fromJson(dataTree, ProfileBackupData::class.java)
        } catch (e: RuntimeException) {
            fail(ProfileFailure.VALIDATION_FAILED, "data types")
        } ?: fail(ProfileFailure.VALIDATION_FAILED, "data")

        val snapshot = validate(data, schemaVersion)
        return DecodedProfileBackup(
            snapshot = snapshot,
            exportedAt = exportedAt,
            sourceAppVersion = appVersion,
            schemaVersion = schemaVersion,
        )
    }

    private fun validate(
        data: ProfileBackupData,
        sourceSchemaVersion: Int,
    ): ProfileBackupSnapshot {
        val profile = data.profile ?: invalid("profile")
        val nickname = ProfileRules.normalizeNickname(profile.nickname.orEmpty())
            ?: invalid("nickname")
        val profileId = profile.id?.takeIf { it.isNotBlank() && it.length <= 64 } ?: invalid("profile.id")
        val createdAt = profile.createdAt?.takeIf { it >= 0L } ?: invalid("profile.createdAt")
        // Системные часы могут шагнуть назад между созданием профиля и входом.
        // Поэтому временные метки проверяем по отдельности, а не по отношению
        // lastLoginAt/updatedAt >= createdAt.
        val lastLoginAt = profile.lastLoginAt?.takeIf { it >= 0L } ?: invalid("profile.lastLoginAt")
        val updatedAt = profile.updatedAt?.takeIf { it >= 0L } ?: invalid("profile.updatedAt")
        if (profile.schemaVersion != PROFILE_SCHEMA_VERSION) {
            fail(ProfileFailure.UNSUPPORTED_SCHEMA_VERSION, "profile.schema")
        }
        val avatar = profile.avatarUri?.takeIf { it.isNotBlank() }?.also {
            if (it.length > 2048) invalid("profile.avatarUri")
        }

        val favoriteRows = data.favorites ?: invalid("favorites")
        if (favoriteRows.size > ProfileRules.MAX_FAVORITES) {
            fail(ProfileFailure.VALIDATION_FAILED, "too many favorites")
        }
        val favoriteKeys = HashSet<String>()
        val favorites = ArrayList<FavoriteItem>(favoriteRows.size)
        for (index in favoriteRows.indices) {
            val row: BackupFavorite? = favoriteRows[index]
            val item = row ?: invalid("favorites[$index]")
            val userId = validUserId(item.userId, "favorites[$index].userId")
            val filmId = item.filmId?.takeIf { it > 0 } ?: invalid("favorites[$index].filmId")
            val type = validType(item.type, "favorites[$index].type")
            val title = validTitle(item.title, "favorites[$index].title")
            val poster = validUrl(item.posterUrl, "favorites[$index].posterUrl")
            val addedAt = item.addedAt?.takeIf { it >= 0L } ?: invalid("favorites[$index].addedAt")
            val isFavorite = item.isFavorite ?: invalid("favorites[$index].isFavorite")
            if (!favoriteKeys.add("$filmId|$type")) invalid("favorites duplicate")
            favorites += FavoriteItem(
                userId = userId,
                filmId = filmId,
                type = type,
                title = title,
                posterUrl = poster,
                addedAt = addedAt,
                isFavorite = isFavorite,
                genres = validGenres(item.genres, "favorites[$index].genres"),
            )
        }

        val historyRows = data.watchHistory ?: invalid("watchHistory")
        if (historyRows.size > ProfileRules.MAX_HISTORY) {
            fail(ProfileFailure.VALIDATION_FAILED, "too many history rows")
        }
        val historyKeys = HashSet<String>()
        val history = ArrayList<WatchHistory>(historyRows.size)
        for (index in historyRows.indices) {
            val row: BackupHistory? = historyRows[index]
            val item = row ?: invalid("watchHistory[$index]")
            val userId = validUserId(item.userId, "watchHistory[$index].userId")
            val filmId = item.filmId?.takeIf { it > 0 } ?: invalid("watchHistory[$index].filmId")
            val type = validType(item.type, "watchHistory[$index].type")
            val title = validTitle(item.title, "watchHistory[$index].title")
            val poster = validUrl(item.posterUrl, "watchHistory[$index].posterUrl")
            val progress = item.progressSeconds?.takeIf { it >= 0L }
                ?: invalid("watchHistory[$index].progressSeconds")
            val total = item.totalDurationSeconds?.takeIf { it >= 0L }
                ?: invalid("watchHistory[$index].totalDurationSeconds")
            val lastWatchedAt = item.lastWatchedAt?.takeIf { it >= 0L }
                ?: invalid("watchHistory[$index].lastWatchedAt")
            val status = WatchStatus.entries.firstOrNull { it.value == item.status }
                ?: invalid("watchHistory[$index].status")
            if (!historyKeys.add("$filmId|$type")) invalid("watchHistory duplicate")
            history += WatchHistory(
                userId = userId,
                filmId = filmId,
                type = type,
                title = title,
                posterUrl = poster,
                progressSeconds = progress,
                totalDurationSeconds = total,
                lastWatchedAt = lastWatchedAt,
                status = status,
                genres = validGenres(item.genres, "watchHistory[$index].genres"),
            )
        }

        val sessionRows = data.sessions ?: invalid("sessions")
        if (sessionRows.size > ProfileRules.MAX_SESSIONS) {
            fail(ProfileFailure.VALIDATION_FAILED, "too many sessions")
        }
        val sessionIds = HashSet<String>()
        val sessions = ArrayList<AppSession>(sessionRows.size)
        for (index in sessionRows.indices) {
            val row: BackupSession? = sessionRows[index]
            val item = row ?: invalid("sessions[$index]")
            val userId = validUserId(item.userId, "sessions[$index].userId")
            val sessionId = item.sessionId?.takeIf { it.isNotBlank() && it.length <= 64 }
                ?: invalid("sessions[$index].sessionId")
            val startedAt = item.startedAt?.takeIf { it > 0L } ?: invalid("sessions[$index].startedAt")
            val endedAt = item.endedAt?.also {
                if (it < startedAt) invalid("sessions[$index].endedAt")
            }
            val duration = item.durationSeconds?.takeIf { it >= 0L }
                ?: invalid("sessions[$index].durationSeconds")
            if (!sessionIds.add("$userId|$sessionId")) invalid("sessions duplicate")
            sessions += AppSession(
                userId = userId,
                sessionId = sessionId,
                startedAt = startedAt,
                endedAt = endedAt,
                durationSeconds = duration,
            )
        }

        val eventRows = data.activityEvents ?: invalid("activityEvents")
        if (eventRows.size > ProfileRules.MAX_EVENTS) {
            fail(ProfileFailure.VALIDATION_FAILED, "too many events")
        }
        val eventIds = HashSet<String>()
        val events = ArrayList<ActivityEvent>(eventRows.size)
        for (index in eventRows.indices) {
            val row: BackupEvent? = eventRows[index]
            val item = row ?: invalid("activityEvents[$index]")
            val userId = validUserId(item.userId, "activityEvents[$index].userId")
            val eventId = item.eventId?.takeIf { it.isNotBlank() && it.length <= 64 }
                ?: invalid("activityEvents[$index].eventId")
            val type = item.type?.takeIf { it.isNotBlank() && it.length <= 64 }
                ?: invalid("activityEvents[$index].type")
            val timestamp = item.timestamp?.takeIf { it >= 0L }
                ?: invalid("activityEvents[$index].timestamp")
            val metadata = item.metadata ?: emptyMap()
            if (metadata.size > 50) invalid("activityEvents[$index].metadata")
            metadata.forEach { (key, value) ->
                if (key.isBlank() || key.length > 64 || value.length > 1024) {
                    invalid("activityEvents[$index].metadata")
                }
            }
            if (!eventIds.add(eventId)) invalid("activityEvents duplicate")
            events += ActivityEvent(
                userId = userId,
                eventId = eventId,
                type = type,
                timestamp = timestamp,
                metadata = metadata,
            )
        }

        val settings = data.settings ?: invalid("settings")
        val settingsUserId = validUserId(settings.userId, "settings.userId")
        val theme = settings.theme?.takeIf {
            it.isNotBlank() && it.length <= 32 && it.none(Char::isISOControl)
        } ?: invalid("settings.theme")
        val language = settings.language?.takeIf {
            it.length in 2..16 && it.none(Char::isISOControl)
        } ?: invalid("settings.language")
        val autoDeleteDays = settings.autoDeleteHistoryDays?.takeIf {
            it in ProfileRules.autoDeleteOptions
        } ?: invalid("settings.autoDeleteHistoryDays")
        val settingsUpdatedAt = settings.updatedAt?.takeIf { it >= 0L }
            ?: invalid("settings.updatedAt")

        val resumeRows = data.resumePoints ?: invalid("resumePoints")
        if (resumeRows.size > ProfileRules.MAX_RESUME_POINTS) {
            fail(ProfileFailure.VALIDATION_FAILED, "too many resume points")
        }
        val movieIds = HashSet<String>()
        val resumePoints = ArrayList<PlaybackProgress>(resumeRows.size)
        for (index in resumeRows.indices) {
            val row: BackupResumePoint? = resumeRows[index]
            val item = row ?: invalid("resumePoints[$index]")
            val movieId = item.movieId?.takeIf { it.isNotBlank() && it.length <= 64 }
                ?: invalid("resumePoints[$index].movieId")
            if (!movieIds.add(movieId)) invalid("resumePoints duplicate")
            val type = item.type?.takeIf { it.isNotBlank() && it.length <= 32 }
                ?: invalid("resumePoints[$index].type")
            val sourceId = item.sourceId?.takeIf { it.isNotBlank() && it.length <= 64 }
                ?: invalid("resumePoints[$index].sourceId")
            val sourceTitle = item.sourceTitle?.takeIf { it.length <= 128 }
                ?: invalid("resumePoints[$index].sourceTitle")
            val translation = item.translation?.takeIf { it.length <= 256 }
            val subtitleKey = item.subtitleKey?.takeIf { it.length <= 512 }
            val positionMs = item.positionMs?.takeIf { it >= 0L }
                ?: invalid("resumePoints[$index].positionMs")
            val durationMs = item.durationMs?.takeIf { it >= 0L }
                ?: invalid("resumePoints[$index].durationMs")
            val createdAt = item.createdAt?.takeIf { it >= 0L }
                ?: invalid("resumePoints[$index].createdAt")
            val updatedAt = item.updatedAt?.takeIf { it >= 0L }
                ?: invalid("resumePoints[$index].updatedAt")
            val translationIndex = item.translationIndex?.takeIf { it >= 0 }
                ?: invalid("resumePoints[$index].translationIndex")
            val seasonIndex = item.seasonIndex?.takeIf { it >= 0 }
                ?: invalid("resumePoints[$index].seasonIndex")
            val episodeIndex = item.episodeIndex?.takeIf { it >= 0 }
                ?: invalid("resumePoints[$index].episodeIndex")
            val seasonNumber = item.seasonNumber?.also {
                if (it < 0) invalid("resumePoints[$index].seasonNumber")
            }
            val episodeNumber = item.episodeNumber?.also {
                if (it < 0) invalid("resumePoints[$index].episodeNumber")
            }
            val audioTrackIndex = item.audioTrackIndex?.also {
                if (it < 0) invalid("resumePoints[$index].audioTrackIndex")
            }
            resumePoints += PlaybackProgress(
                movieId = movieId,
                title = item.title.orEmpty(),
                type = type,
                posterUrl = validUrl(item.posterUrl, "resumePoints[$index].posterUrl"),
                sourceId = sourceId,
                sourceTitle = sourceTitle,
                translation = translation,
                translationIndex = translationIndex,
                seasonNumber = seasonNumber,
                episodeNumber = episodeNumber,
                seasonIndex = seasonIndex,
                episodeIndex = episodeIndex,
                positionMs = positionMs,
                durationMs = durationMs,
                subtitleKey = subtitleKey,
                audioTrackIndex = audioTrackIndex,
                wasPlaying = item.wasPlaying ?: invalid("resumePoints[$index].wasPlaying"),
                isFinished = item.isFinished ?: invalid("resumePoints[$index].isFinished"),
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
        }

        val hasPersonalization = sourceSchemaVersion >= 2
        val searchHistory = if (hasPersonalization) {
            val rows = data.searchHistory ?: invalid("searchHistory")
            if (rows.size > SearchHistoryRules.MAX_ITEMS) {
                fail(ProfileFailure.VALIDATION_FAILED, "too many search queries")
            }
            val keys = HashSet<String>()
            val entries = ArrayList<SearchHistoryEntry>(rows.size)
            for (index in rows.indices) {
                val row: BackupSearchQuery? = rows[index]
                val item = row ?: invalid("searchHistory[$index]")
                val query = SearchHistoryRules.normalize(item.query.orEmpty())
                    ?: invalid("searchHistory[$index].query")
                val key = SearchHistoryRules.key(query)
                if (!keys.add(key)) invalid("searchHistory duplicate")
                val lastUsedAt = item.lastUsedAt?.takeIf { it >= 0L }
                    ?: invalid("searchHistory[$index].lastUsedAt")
                entries += SearchHistoryEntry(query = query, lastUsedAt = lastUsedAt)
            }
            entries.sortedWith(
                compareByDescending<SearchHistoryEntry> { it.lastUsedAt }
                    .thenBy { SearchHistoryRules.key(it.query) }
            )
        } else {
            emptyList()
        }

        val appearance = if (hasPersonalization) {
            val raw = data.appearance ?: invalid("appearance")
            val themeMode = raw.themeMode?.takeIf {
                it in ProfileAppearanceDefaults.themeModes
            } ?: invalid("appearance.themeMode")
            val controlStyle = raw.playerControlStyle?.takeIf {
                it in ProfileAppearanceDefaults.playerControlStyles
            } ?: invalid("appearance.playerControlStyle")
            val primary = raw.primaryArgb?.takeIf(ProfileAppearanceDefaults::isValidArgb)
                ?: invalid("appearance.primaryArgb")
            val secondary = raw.secondaryArgb?.takeIf(ProfileAppearanceDefaults::isValidArgb)
                ?: invalid("appearance.secondaryArgb")
            val background = raw.backgroundArgb?.takeIf(ProfileAppearanceDefaults::isValidArgb)
                ?: invalid("appearance.backgroundArgb")
            val focus = raw.playerFocusArgb?.also {
                if (!ProfileAppearanceDefaults.isValidArgb(it)) invalid("appearance.playerFocusArgb")
            }
            val selected = raw.playerSelectedArgb?.also {
                if (!ProfileAppearanceDefaults.isValidArgb(it)) {
                    invalid("appearance.playerSelectedArgb")
                }
            }
            val inactive = raw.playerInactiveArgb?.also {
                if (!ProfileAppearanceDefaults.isValidArgb(it)) {
                    invalid("appearance.playerInactiveArgb")
                }
            }
            val navSame = raw.navSameAsBackground ?: invalid("appearance.navSameAsBackground")
            val updatedAt = raw.updatedAt?.takeIf { it >= 0L }
                ?: invalid("appearance.updatedAt")
            ProfileAppearance(
                themeMode = themeMode,
                primaryArgb = primary,
                secondaryArgb = secondary,
                backgroundArgb = background,
                navSameAsBackground = navSame,
                playerControlStyle = controlStyle,
                playerFocusArgb = focus,
                playerSelectedArgb = selected,
                playerInactiveArgb = inactive,
                updatedAt = updatedAt,
            )
        } else {
            ProfileAppearance()
        }

        val onboarding = if (hasPersonalization) {
            val raw = data.onboarding ?: invalid("onboarding")
            ProfileOnboarding(
                permissionsOnboardingShown = raw.permissionsOnboardingShown
                    ?: invalid("onboarding.permissionsOnboardingShown"),
                updatedAt = raw.updatedAt?.takeIf { it >= 0L }
                    ?: invalid("onboarding.updatedAt"),
            )
        } else {
            ProfileOnboarding()
        }

        val updatePreferences = if (hasPersonalization) {
            val raw = data.updatePreferences ?: invalid("updatePreferences")
            ProfileUpdatePreferences(
                dismissedVersionCode = raw.dismissedVersionCode?.takeIf { it >= 0L }
                    ?: invalid("updatePreferences.dismissedVersionCode"),
                updatedAt = raw.updatedAt?.takeIf { it >= 0L }
                    ?: invalid("updatePreferences.updatedAt"),
            )
        } else {
            ProfileUpdatePreferences()
        }

        return ProfileBackupSnapshot(
            profile = UserProfile(
                id = profileId,
                nickname = nickname,
                avatarUri = avatar,
                createdAt = createdAt,
                lastLoginAt = lastLoginAt,
                updatedAt = updatedAt,
                schemaVersion = PROFILE_SCHEMA_VERSION,
            ),
            favorites = favorites,
            watchHistory = history,
            sessions = sessions,
            events = events,
            settings = UserSettings(
                userId = settingsUserId,
                theme = theme,
                language = language,
                autoDeleteHistoryDays = autoDeleteDays,
                updatedAt = settingsUpdatedAt,
            ),
            resumePoints = resumePoints,
            searchHistory = searchHistory,
            appearance = appearance,
            onboarding = onboarding,
            updatePreferences = updatePreferences,
        )
    }

    private fun validUserId(value: String?, path: String): String =
        value?.takeIf { it.isNotBlank() && it.length <= 64 } ?: invalid(path)

    private fun validType(value: String?, path: String): String {
        val raw = value?.trim()?.lowercase() ?: invalid(path)
        if (raw != MediaTypes.MOVIE && raw != MediaTypes.SERIES) invalid(path)
        return raw
    }

    private fun validTitle(value: String?, path: String): String {
        val title = value ?: invalid(path)
        if (title.length > 500) invalid(path)
        return title.trim()
    }

    private fun validUrl(value: String?, path: String): String? {
        if (value == null) return null
        if (value.length > 2048) invalid(path)
        return value.trim().takeIf { it.isNotEmpty() }
    }

    private fun validGenres(value: List<String>?, path: String): List<String> {
        val genres = value ?: emptyList()
        if (genres.size > 20) invalid(path)
        return genres.map { raw ->
            val genre = raw.trim()
            if (genre.isEmpty() || genre.length > 64) invalid(path)
            genre
        }.distinct()
    }

    private fun invalid(path: String): Nothing =
        fail(ProfileFailure.VALIDATION_FAILED, path)

    private fun fail(failure: ProfileFailure, details: String): Nothing =
        throw ProfileBackupException(failure, details)

    private fun checksum(data: JsonElement): String {
        val canonical = canonicalJson(data)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(StandardCharsets.UTF_8))
        return "sha256:" + digest.joinToString("") { "%02x".format(it) }
    }

    private fun canonicalJson(element: JsonElement): String = buildString {
        when (element) {
            is JsonObject -> {
                append('{')
                element.keySet().sorted().forEachIndexed { index, key ->
                    if (index > 0) append(',')
                    append(JsonPrimitive(key).toString())
                    append(':')
                    append(canonicalJson(element.get(key)))
                }
                append('}')
            }

            is JsonArray -> {
                append('[')
                element.forEachIndexed { index, item ->
                    if (index > 0) append(',')
                    append(canonicalJson(item))
                }
                append(']')
            }

            is JsonNull -> append("null")
            is JsonPrimitive -> {
                if (element.isString || element.isBoolean) {
                    append(element.toString())
                } else {
                    append(normalizeNumber(element.asString))
                }
            }
            else -> append(element.toString())
        }
    }

    private fun normalizeNumber(raw: String): String {
        return try {
            val normalized = BigDecimal(raw).stripTrailingZeros()
            if (normalized.scale() <= 0) normalized.toBigIntegerExact().toString()
            else normalized.toPlainString()
        } catch (_: RuntimeException) {
            try {
                BigInteger(raw).toString()
            } catch (_: RuntimeException) {
                raw
            }
        }
    }

    private fun JsonObject.string(name: String): String {
        val value = get(name)
        if (value == null || !value.isJsonPrimitive || !value.asJsonPrimitive.isString) {
            fail(ProfileFailure.INVALID_FORMAT, name)
        }
        return value.asString
    }

    private fun JsonObject.long(name: String): Long {
        val value = get(name)
        val primitive = value?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive
        if (primitive == null || !primitive.isNumber) fail(ProfileFailure.INVALID_FORMAT, name)
        val raw = primitive.asString
        if (!INTEGER_REGEX.matches(raw)) fail(ProfileFailure.INVALID_FORMAT, name)
        return raw.toLongOrNull() ?: fail(ProfileFailure.INVALID_FORMAT, name)
    }

    private fun JsonObject.int(name: String): Int {
        val value = long(name)
        if (value !in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()) {
            fail(ProfileFailure.INVALID_FORMAT, name)
        }
        return value.toInt()
    }

    private companion object {
        val CHECKSUM_REGEX = Regex("^sha256:[0-9a-f]{64}$")
        val INTEGER_REGEX = Regex("^-?(0|[1-9][0-9]*)$")
    }
}
