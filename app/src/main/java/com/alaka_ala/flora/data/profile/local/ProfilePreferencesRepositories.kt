package com.alaka_ala.flora.data.profile.local

import com.alaka_ala.flora.domain.profile.model.ProfileAppearance
import com.alaka_ala.flora.domain.profile.model.ProfileAppearanceDefaults
import com.alaka_ala.flora.domain.profile.model.ProfileFailure
import com.alaka_ala.flora.domain.profile.model.ProfileOperationError
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.model.SearchHistoryRules
import com.alaka_ala.flora.domain.profile.repository.AppearanceRepository
import com.alaka_ala.flora.domain.profile.repository.OnboardingRepository
import com.alaka_ala.flora.domain.profile.repository.SearchHistoryRepository
import com.alaka_ala.flora.domain.profile.repository.UpdatePreferencesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SearchHistoryRepositoryImpl(
    private val store: ProfilePreferencesStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: ProfileLog = AndroidProfileLog,
) : SearchHistoryRepository {

    override fun observeHistory(): Flow<List<String>> =
        store.observeSearchHistory().map { entries -> entries.map { it.query } }

    override suspend fun add(query: String) {
        val normalized = SearchHistoryRules.normalize(query) ?: return
        safely("search_history_add") {
            store.addSearchQuery(normalized, now())
        }
    }

    override suspend fun remove(query: String) {
        safely("search_history_remove") {
            store.removeSearchQuery(query)
        }
    }

    override suspend fun clear() {
        safely("search_history_clear") {
            store.clearSearchHistory()
        }
    }

    private suspend fun safely(name: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error(name, t)
        }
    }
}

class AppearanceRepositoryImpl(
    private val store: ProfilePreferencesStore,
    private val now: () -> Long = System::currentTimeMillis,
    private val log: ProfileLog = AndroidProfileLog,
) : AppearanceRepository {

    override fun observeAppearance(): Flow<ProfileAppearance> = store.observeAppearance()

    override suspend fun getAppearance(): ProfileAppearance = store.getAppearance()

    override suspend fun updateAppearance(
        appearance: ProfileAppearance,
    ): ProfileOutcome<ProfileAppearance> {
        if (!appearance.isValid()) {
            return ProfileOutcome.Failure(
                ProfileOperationError(ProfileFailure.VALIDATION_FAILED, "appearance")
            )
        }
        return try {
            val updated = appearance.copy(updatedAt = now())
            store.saveAppearance(updated)
            ProfileOutcome.Success(updated)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("appearance_update", t)
            ProfileOutcome.Failure(ProfileOperationError(ProfileFailure.IO_ERROR))
        }
    }

    private fun ProfileAppearance.isValid(): Boolean {
        if (themeMode !in ProfileAppearanceDefaults.themeModes) return false
        if (playerControlStyle !in ProfileAppearanceDefaults.playerControlStyles) return false
        val required = listOf(primaryArgb, secondaryArgb, backgroundArgb)
        if (required.any { !ProfileAppearanceDefaults.isValidArgb(it) }) return false
        return listOf(playerFocusArgb, playerSelectedArgb, playerInactiveArgb)
            .all { it == null || ProfileAppearanceDefaults.isValidArgb(it) }
    }
}

class OnboardingRepositoryImpl(
    private val store: ProfilePreferencesStore,
    private val now: () -> Long = System::currentTimeMillis,
) : OnboardingRepository {

    override val shouldShowPermissionsOnboarding: Flow<Boolean> =
        store.observeOnboarding().map { onboarding ->
            !onboarding.permissionsOnboardingShown
        }

    override suspend fun markPermissionsOnboardingShown() {
        val current = store.getOnboarding()
        store.saveOnboarding(
            current.copy(
                permissionsOnboardingShown = true,
                updatedAt = now(),
            )
        )
    }
}

class UpdatePreferencesRepositoryImpl(
    private val store: ProfilePreferencesStore,
    private val now: () -> Long = System::currentTimeMillis,
) : UpdatePreferencesRepository {

    override val dismissedVersionCode: Flow<Long> =
        store.observeUpdatePreferences().map { it.dismissedVersionCode }

    override suspend fun setDismissedVersionCode(versionCode: Long) {
        if (versionCode <= 0L) return
        val current = store.getUpdatePreferences()
        val merged = maxOf(current.dismissedVersionCode, versionCode)
        if (merged == current.dismissedVersionCode && current.updatedAt > 0L) return
        store.saveUpdatePreferences(
            current.copy(
                dismissedVersionCode = merged,
                updatedAt = now(),
            )
        )
    }
}
