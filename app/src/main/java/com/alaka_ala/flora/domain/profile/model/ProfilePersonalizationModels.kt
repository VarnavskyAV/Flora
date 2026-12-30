package com.alaka_ala.flora.domain.profile.model

import java.util.Locale

/**
 * Значения по умолчанию для оформления. Совпадают с прежними настройками
 * DataStore, чтобы обновление приложения не меняло внешний вид пользователя.
 */
object ProfileAppearanceDefaults {
    const val THEME_MODE = "DARK"
    const val PRIMARY_ARGB = 0xFF8BAF28L
    const val SECONDARY_ARGB = 0xFF8BAF28L
    const val BACKGROUND_ARGB = 0xFF191919L
    const val PLAYER_CONTROL_STYLE = "GLASS"

    val themeModes: Set<String> = setOf("SYSTEM", "LIGHT", "DARK", "CUSTOM")
    val playerControlStyles: Set<String> = setOf("GLASS", "SOLID", "OUTLINE")

    fun isValidArgb(value: Long): Boolean = value in 0L..0xFFFFFFFFL
}

/**
 * Персональное оформление приложения и плеера. Хранится в профиле, поэтому
 * переносится вместе с ним. Цвета записаны как беззнаковый ARGB, чтобы файл
 * экспорта не зависел от знакового представления Compose Color.
 */
data class ProfileAppearance(
    val themeMode: String = ProfileAppearanceDefaults.THEME_MODE,
    val primaryArgb: Long = ProfileAppearanceDefaults.PRIMARY_ARGB,
    val secondaryArgb: Long = ProfileAppearanceDefaults.SECONDARY_ARGB,
    val backgroundArgb: Long = ProfileAppearanceDefaults.BACKGROUND_ARGB,
    val navSameAsBackground: Boolean = false,
    val playerControlStyle: String = ProfileAppearanceDefaults.PLAYER_CONTROL_STYLE,
    val playerFocusArgb: Long? = null,
    val playerSelectedArgb: Long? = null,
    val playerInactiveArgb: Long? = null,
    val updatedAt: Long = 0L,
)

data class SearchHistoryEntry(
    val query: String,
    val lastUsedAt: Long,
)

/** Правила нормализации истории поиска используются БД, импортом и UI. */
object SearchHistoryRules {
    const val MAX_ITEMS = 10
    const val MAX_QUERY_LENGTH = 500

    private val whitespace = Regex("\\s+")

    fun normalize(raw: String): String? {
        val query = raw.trim().replace(whitespace, " ")
        if (query.isEmpty() || query.length > MAX_QUERY_LENGTH) return null
        if (query.any(Char::isISOControl)) return null
        return query
    }

    fun key(query: String): String = query.lowercase(Locale.ROOT)
}

/** Состояние одноразового экрана разрешений. */
data class ProfileOnboarding(
    val permissionsOnboardingShown: Boolean = false,
    val updatedAt: Long = 0L,
)

/** Версия обновления, которую пользователь отложил. */
data class ProfileUpdatePreferences(
    val dismissedVersionCode: Long = 0L,
    val updatedAt: Long = 0L,
)
