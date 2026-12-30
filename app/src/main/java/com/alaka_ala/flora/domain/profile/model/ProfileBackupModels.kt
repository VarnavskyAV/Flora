package com.alaka_ala.flora.domain.profile.model

enum class ImportStrategy {
    MERGE,
    REPLACE,
}

data class ProfileExport(
    val fileName: String,
    val json: String,
    val exportedAt: Long,
    val summary: ExportSummary,
)

data class ExportSummary(
    val favoritesCount: Int,
    val historyCount: Int,
    val sessionsCount: Int,
    val eventsCount: Int,
    val resumePointsCount: Int,
)

/**
 * Результат проверки файла без изменения базы. Конфликты показываются для
 * merge-стратегии; replace всегда заменяет данные целиком.
 */
data class ImportPreview(
    val profileNickname: String,
    val profileCreatedAt: Long,
    val exportedAt: Long,
    val sourceAppVersion: String,
    val schemaVersion: Int,
    val checksumVerified: Boolean,
    val favoriteRowsCount: Int,
    val activeFavoritesCount: Int,
    val historyCount: Int,
    val sessionsCount: Int,
    val eventsCount: Int,
    val resumePointsCount: Int,
    val favoritesToAdd: Int,
    val favoritesToUpdate: Int,
    val historyToAdd: Int,
    val historyToUpdate: Int,
    val sessionsToAdd: Int,
    val eventsToAdd: Int,
    val searchQueriesCount: Int = 0,
    val searchQueriesToAdd: Int = 0,
    val appearanceIncluded: Boolean = false,
    val onboardingIncluded: Boolean = false,
    val updatePreferencesIncluded: Boolean = false,
)

data class ImportSummary(
    val strategy: ImportStrategy,
    val favoritesApplied: Int,
    val historyApplied: Int,
    val sessionsApplied: Int,
    val eventsApplied: Int,
    val resumePointsApplied: Int,
    val searchQueriesApplied: Int = 0,
    val preferencesApplied: Int = 0,
) {
    val totalApplied: Int
        get() = favoritesApplied + historyApplied + sessionsApplied + eventsApplied +
            resumePointsApplied + searchQueriesApplied + preferencesApplied
}
