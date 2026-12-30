package com.alaka_ala.flora.domain.profile

object ProfileRules {
    const val NICKNAME_MIN_LENGTH = 2
    const val NICKNAME_MAX_LENGTH = 24
    const val DELETE_CONFIRMATION = "УДАЛИТЬ"
    const val DEFAULT_NICKNAME = "Зритель"
    const val DEFAULT_THEME = "system"
    const val DEFAULT_LANGUAGE = "ru"
    const val MAX_BACKUP_CHARS = 5_000_000
    const val MAX_RESUME_POINTS = 5_000
    const val MAX_FAVORITES = 10_000
    const val MAX_HISTORY = 10_000
    const val MAX_SESSIONS = 100_000
    const val MAX_EVENTS = 100_000

    val autoDeleteOptions = listOf(0, 30, 90, 365)

    /** Возвращает очищенный никнейм или null, если значение не проходит проверку. */
    fun normalizeNickname(raw: String): String? {
        val normalized = raw.trim().replace(Regex("\\s+"), " ")
        if (normalized.length !in NICKNAME_MIN_LENGTH..NICKNAME_MAX_LENGTH) return null
        if (normalized.any { it.isISOControl() }) return null
        return normalized
    }
}
