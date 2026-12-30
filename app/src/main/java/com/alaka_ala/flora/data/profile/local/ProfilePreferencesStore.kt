package com.alaka_ala.flora.data.profile.local

import androidx.room.withTransaction
import com.alaka_ala.flora.data.profile.local.LocalDatabase
import com.alaka_ala.flora.data.profile.local.entity.AppearanceEntity
import com.alaka_ala.flora.data.profile.local.entity.OnboardingEntity
import com.alaka_ala.flora.data.profile.local.entity.SearchHistoryEntity
import com.alaka_ala.flora.data.profile.local.entity.UpdatePreferencesEntity
import com.alaka_ala.flora.domain.profile.model.LOCAL_USER_ID
import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileOnboarding
import com.alaka_ala.flora.domain.profile.model.ProfileUpdatePreferences
import com.alaka_ala.flora.domain.profile.model.SearchHistoryEntry
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Не-табличные данные профиля: история поиска, оформление, онбординг и
 * отложенные обновления. В production это те же таблицы Room, что и у
 * остального профиля, поэтому снимок и импорт выполняются в одной транзакции.
 */
interface ProfilePreferencesStore {
    fun observeSearchHistory(): Flow<List<SearchHistoryEntry>>

    suspend fun getSearchHistory(): List<SearchHistoryEntry>

    suspend fun addSearchQuery(query: String, usedAt: Long)

    suspend fun removeSearchQuery(query: String)

    suspend fun clearSearchHistory()

    suspend fun replaceSearchHistory(entries: List<SearchHistoryEntry>)

    fun observeAppearance(): Flow<ProfileAppearance>

    suspend fun getAppearance(): ProfileAppearance

    suspend fun saveAppearance(appearance: ProfileAppearance)

    fun observeOnboarding(): Flow<ProfileOnboarding>

    suspend fun getOnboarding(): ProfileOnboarding

    suspend fun saveOnboarding(onboarding: ProfileOnboarding)

    fun observeUpdatePreferences(): Flow<ProfileUpdatePreferences>

    suspend fun getUpdatePreferences(): ProfileUpdatePreferences

    suspend fun saveUpdatePreferences(update: ProfileUpdatePreferences)

    suspend fun clearAllPreferences()
}

class RoomProfilePreferencesStore(
    private val database: LocalDatabase,
) : ProfilePreferencesStore {

    private val userId = LOCAL_USER_ID
    private val searchHistoryDao get() = database.searchHistoryDao()
    private val appearanceDao get() = database.appearanceDao()
    private val onboardingDao get() = database.onboardingDao()
    private val updatePreferencesDao get() = database.updatePreferencesDao()

    override fun observeSearchHistory(): Flow<List<SearchHistoryEntry>> =
        searchHistoryDao.observeAll(userId).map { rows ->
            rows.map { SearchHistoryEntry(it.query, it.lastUsedAt) }
        }

    override suspend fun getSearchHistory(): List<SearchHistoryEntry> =
        searchHistoryDao.getAll(userId).map { SearchHistoryEntry(it.query, it.lastUsedAt) }

    override suspend fun addSearchQuery(query: String, usedAt: Long) {
        val normalized = SearchHistoryRules.normalize(query) ?: return
        database.withTransaction {
            searchHistoryDao.upsert(
                SearchHistoryEntity(
                    userId = userId,
                    normalizedQuery = SearchHistoryRules.key(normalized),
                    query = normalized,
                    lastUsedAt = usedAt,
                )
            )
            searchHistoryDao.getAll(userId)
                .drop(SearchHistoryRules.MAX_ITEMS)
                .forEach { searchHistoryDao.delete(userId, it.normalizedQuery) }
        }
    }

    override suspend fun removeSearchQuery(query: String) {
        val normalized = SearchHistoryRules.normalize(query) ?: return
        searchHistoryDao.delete(userId, SearchHistoryRules.key(normalized))
    }

    override suspend fun clearSearchHistory() {
        searchHistoryDao.deleteAll(userId)
    }

    override suspend fun replaceSearchHistory(entries: List<SearchHistoryEntry>) {
        val rows = entries
            .mapNotNull { entry ->
                val query = SearchHistoryRules.normalize(entry.query) ?: return@mapNotNull null
                SearchHistoryEntity(
                    userId = userId,
                    normalizedQuery = SearchHistoryRules.key(query),
                    query = query,
                    lastUsedAt = entry.lastUsedAt,
                )
            }
            .distinctBy { it.normalizedQuery }
            .sortedWith(
                compareByDescending<SearchHistoryEntity> { it.lastUsedAt }
                    .thenBy { it.normalizedQuery }
            )
            .take(SearchHistoryRules.MAX_ITEMS)
        database.withTransaction {
            searchHistoryDao.deleteAll(userId)
            if (rows.isNotEmpty()) searchHistoryDao.insertAll(rows)
        }
    }

    override fun observeAppearance(): Flow<ProfileAppearance> =
        appearanceDao.observe(userId).map { it?.toDomain() ?: ProfileAppearance() }

    override suspend fun getAppearance(): ProfileAppearance =
        appearanceDao.get(userId)?.toDomain() ?: ProfileAppearance()

    override suspend fun saveAppearance(appearance: ProfileAppearance) {
        appearanceDao.upsert(appearance.toEntity(userId))
    }

    override fun observeOnboarding(): Flow<ProfileOnboarding> =
        onboardingDao.observe(userId).map { it?.toDomain() ?: ProfileOnboarding() }

    override suspend fun getOnboarding(): ProfileOnboarding =
        onboardingDao.get(userId)?.toDomain() ?: ProfileOnboarding()

    override suspend fun saveOnboarding(onboarding: ProfileOnboarding) {
        onboardingDao.upsert(onboarding.toEntity(userId))
    }

    override fun observeUpdatePreferences(): Flow<ProfileUpdatePreferences> =
        updatePreferencesDao.observe(userId).map { it?.toDomain() ?: ProfileUpdatePreferences() }

    override suspend fun getUpdatePreferences(): ProfileUpdatePreferences =
        updatePreferencesDao.get(userId)?.toDomain() ?: ProfileUpdatePreferences()

    override suspend fun saveUpdatePreferences(update: ProfileUpdatePreferences) {
        updatePreferencesDao.upsert(update.toEntity(userId))
    }

    override suspend fun clearAllPreferences() {
        searchHistoryDao.deleteAll(userId)
        appearanceDao.delete(userId)
        onboardingDao.delete(userId)
        updatePreferencesDao.delete(userId)
    }
}

/**
 * Локальный fallback для JVM-тестов и других источников без Room. Поведение
 * повторяет production-хранилище, но живёт только в памяти процесса.
 */
class InMemoryProfilePreferencesStore : ProfilePreferencesStore {

    private val mutex = Mutex()
    private val searchHistory = MutableStateFlow<List<SearchHistoryEntry>>(emptyList())
    private val appearance = MutableStateFlow(ProfileAppearance())
    private val onboarding = MutableStateFlow(ProfileOnboarding())
    private val updatePreferences = MutableStateFlow(ProfileUpdatePreferences())

    override fun observeSearchHistory(): Flow<List<SearchHistoryEntry>> = searchHistory

    override suspend fun getSearchHistory(): List<SearchHistoryEntry> = searchHistory.value

    override suspend fun addSearchQuery(query: String, usedAt: Long) {
        val normalized = SearchHistoryRules.normalize(query) ?: return
        mutex.withLock {
            val key = SearchHistoryRules.key(normalized)
            val updated = (listOf(SearchHistoryEntry(normalized, usedAt)) +
                searchHistory.value.filterNot { SearchHistoryRules.key(it.query) == key })
                .sortedWith(
                    compareByDescending<SearchHistoryEntry> { it.lastUsedAt }
                        .thenBy { SearchHistoryRules.key(it.query) }
                )
                .take(SearchHistoryRules.MAX_ITEMS)
            searchHistory.value = updated
        }
    }

    override suspend fun removeSearchQuery(query: String) {
        val normalized = SearchHistoryRules.normalize(query) ?: return
        mutex.withLock {
            val key = SearchHistoryRules.key(normalized)
            searchHistory.value = searchHistory.value.filterNot {
                SearchHistoryRules.key(it.query) == key
            }
        }
    }

    override suspend fun clearSearchHistory() {
        mutex.withLock { searchHistory.value = emptyList() }
    }

    override suspend fun replaceSearchHistory(entries: List<SearchHistoryEntry>) {
        mutex.withLock {
            searchHistory.value = entries
                .mapNotNull { entry ->
                    val query = SearchHistoryRules.normalize(entry.query) ?: return@mapNotNull null
                    SearchHistoryEntry(query, entry.lastUsedAt)
                }
                .distinctBy { SearchHistoryRules.key(it.query) }
                .sortedWith(
                    compareByDescending<SearchHistoryEntry> { it.lastUsedAt }
                        .thenBy { SearchHistoryRules.key(it.query) }
                )
                .take(SearchHistoryRules.MAX_ITEMS)
        }
    }

    override fun observeAppearance(): Flow<ProfileAppearance> = appearance

    override suspend fun getAppearance(): ProfileAppearance = appearance.value

    override suspend fun saveAppearance(appearance: ProfileAppearance) {
        mutex.withLock { this.appearance.value = appearance }
    }

    override fun observeOnboarding(): Flow<ProfileOnboarding> = onboarding

    override suspend fun getOnboarding(): ProfileOnboarding = onboarding.value

    override suspend fun saveOnboarding(onboarding: ProfileOnboarding) {
        mutex.withLock { this.onboarding.value = onboarding }
    }

    override fun observeUpdatePreferences(): Flow<ProfileUpdatePreferences> = updatePreferences

    override suspend fun getUpdatePreferences(): ProfileUpdatePreferences = updatePreferences.value

    override suspend fun saveUpdatePreferences(update: ProfileUpdatePreferences) {
        mutex.withLock { updatePreferences.value = update }
    }

    override suspend fun clearAllPreferences() {
        mutex.withLock {
            searchHistory.value = emptyList()
            appearance.value = ProfileAppearance()
            onboarding.value = ProfileOnboarding()
            updatePreferences.value = ProfileUpdatePreferences()
        }
    }
}

private fun AppearanceEntity.toDomain(): ProfileAppearance = ProfileAppearance(
    themeMode = themeMode,
    primaryArgb = primaryArgb,
    secondaryArgb = secondaryArgb,
    backgroundArgb = backgroundArgb,
    navSameAsBackground = navSameAsBackground,
    playerControlStyle = playerControlStyle,
    playerFocusArgb = playerFocusArgb,
    playerSelectedArgb = playerSelectedArgb,
    playerInactiveArgb = playerInactiveArgb,
    updatedAt = updatedAt,
)

private fun ProfileAppearance.toEntity(userId: String): AppearanceEntity = AppearanceEntity(
    userId = userId,
    themeMode = themeMode,
    primaryArgb = primaryArgb,
    secondaryArgb = secondaryArgb,
    backgroundArgb = backgroundArgb,
    navSameAsBackground = navSameAsBackground,
    playerControlStyle = playerControlStyle,
    playerFocusArgb = playerFocusArgb,
    playerSelectedArgb = playerSelectedArgb,
    playerInactiveArgb = playerInactiveArgb,
    updatedAt = updatedAt,
)

private fun OnboardingEntity.toDomain(): ProfileOnboarding = ProfileOnboarding(
    permissionsOnboardingShown = permissionsOnboardingShown,
    updatedAt = updatedAt,
)

private fun ProfileOnboarding.toEntity(userId: String): OnboardingEntity = OnboardingEntity(
    userId = userId,
    permissionsOnboardingShown = permissionsOnboardingShown,
    updatedAt = updatedAt,
)

private fun UpdatePreferencesEntity.toDomain(): ProfileUpdatePreferences = ProfileUpdatePreferences(
    dismissedVersionCode = dismissedVersionCode,
    updatedAt = updatedAt,
)

private fun ProfileUpdatePreferences.toEntity(userId: String): UpdatePreferencesEntity =
    UpdatePreferencesEntity(
        userId = userId,
        dismissedVersionCode = dismissedVersionCode,
        updatedAt = updatedAt,
    )
