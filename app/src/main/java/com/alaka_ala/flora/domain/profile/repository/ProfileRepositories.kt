package com.alaka_ala.flora.domain.profile.repository

import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ActivityEvent
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.ActivityStatistics
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.ImportPreview
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.ImportSummary
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileExport
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.ProfileStorageInfo
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import com.alaka_ala.flora.domain.profile.model.UserProfile
import com.alaka_ala.flora.domain.profile.model.UserSettings
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import kotlinx.coroutines.flow.Flow

interface ProfileRepository {
    fun observeProfile(): Flow<UserProfile?>

    /** Возвращает профиль, создавая его при первом запуске, и обновляет lastLoginAt. */
    suspend fun ensureProfile(): UserProfile

    suspend fun getProfile(): UserProfile?

    suspend fun updateNickname(nickname: String): ProfileOutcome<UserProfile>

    suspend fun updateAvatar(avatarUri: String?): ProfileOutcome<UserProfile>

    /**
     * Полный wipe локальных данных. Для защиты требуется точное слово «УДАЛИТЬ».
     * После очистки создаётся новый профиль с настройками по умолчанию.
     */
    suspend fun deleteAllData(confirmation: String): ProfileOutcome<Unit>

    suspend fun exportProfile(): ProfileOutcome<ProfileExport>

    /** Проверяет формат, версию, контрольную сумму и ограничения значений. */
    suspend fun previewImport(json: String): ProfileOutcome<ImportPreview>

    suspend fun importProfile(json: String, strategy: ImportStrategy): ProfileOutcome<ImportSummary>

    suspend fun storageInfo(): ProfileStorageInfo
}

interface FavoritesRepository {
    fun observeFavorites(): Flow<List<FavoriteItem>>

    fun observeIsFavorite(filmId: Int): Flow<Boolean>

    suspend fun isFavorite(filmId: Int): Boolean

    suspend fun getByFilm(filmId: Int): FavoriteItem?

    suspend fun addFavorite(item: FavoriteItem)

    /** type = null убирает фильм из избранного независимо от типа медиа. */
    suspend fun removeFavorite(filmId: Int, type: String? = null)

    suspend fun clear()
}

interface HistoryRepository {
    fun observeHistory(): Flow<List<WatchHistory>>

    suspend fun get(filmId: Int, type: String): WatchHistory?

    /**
     * Сохраняет точку просмотра в секундах. Для плеера используйте [recordPlayback],
     * чтобы сохранить также озвучку, сезон, серию и источник.
     */
    suspend fun saveProgress(entry: WatchHistory)

    suspend fun recordPlayback(progress: PlaybackProgress)

    /** Очищает прогресс фильма, включая техническую точку возобновления плеера. */
    suspend fun clearFilm(filmId: Int, type: String? = null)

    suspend fun clearAll()
}

interface ActivityRepository {
    fun observeStatistics(period: StatsPeriod): Flow<ActivityStatistics>

    fun observeChart(period: ChartPeriod): Flow<ActivityChart>

    /** Журнал событий активности в порядке (timestamp, eventId). Нужен синхронизации. */
    fun observeEvents(): Flow<List<ActivityEvent>>

    /** Сессии активности (время на переднем плане), включая текущую. */
    fun observeSessions(): Flow<List<AppSession>>

    suspend fun startSession(): String

    suspend fun endSession()

    /** Периодически фиксирует длительность текущей foreground-сессии. */
    suspend fun touchSession()

    suspend fun recordEvent(type: String, metadata: Map<String, String> = emptyMap())
}

interface SettingsRepository {
    fun observeSettings(): Flow<UserSettings>

    suspend fun getSettings(): UserSettings

    suspend fun setTheme(theme: String): ProfileOutcome<UserSettings>

    suspend fun setLanguage(language: String): ProfileOutcome<UserSettings>

    suspend fun setAutoDeleteHistoryDays(days: Int): ProfileOutcome<UserSettings>

    /** Удаляет устаревшую историю и её технические точки возобновления. */
    suspend fun pruneExpiredHistory(): Int
}

interface SearchHistoryRepository {
    fun observeHistory(): Flow<List<String>>

    suspend fun add(query: String)

    suspend fun remove(query: String)

    suspend fun clear()
}

/**
 * Оформление и стиль плеера теперь часть профиля. UI подписывается на
 * [observeAppearance], а не читает отдельный DataStore.
 */
interface AppearanceRepository {
    fun observeAppearance(): Flow<ProfileAppearance>

    suspend fun getAppearance(): ProfileAppearance

    suspend fun updateAppearance(appearance: ProfileAppearance): ProfileOutcome<ProfileAppearance>
}

interface OnboardingRepository {
    val shouldShowPermissionsOnboarding: Flow<Boolean>

    suspend fun markPermissionsOnboardingShown()
}

interface UpdatePreferencesRepository {
    val dismissedVersionCode: Flow<Long>

    suspend fun setDismissedVersionCode(versionCode: Long)
}
