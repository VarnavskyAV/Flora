package com.alaka_ala.flora.common

// ═══════════════════════════════════════════════════════════════════════════════
//                          НОРМАЛИЗАЦИЯ СУБТИТРОВ
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Превращает человекочитаемое имя субтитра в стабильный ключ.
 * Пример: "Рус. полные - 3" -> "ru_full".
 */
fun normalizeSubtitleName(name: String): String = when {
    name.contains("форсирован", ignoreCase = true) -> "ru_forced"
    name.contains("полные", ignoreCase = true) -> "ru_full"
    name.contains("SDH", ignoreCase = true) -> "en_sdh"
    name.contains("Eng. full", ignoreCase = true) -> "en_full"
    else -> name.lowercase()
        .replace(Regex("[^a-zа-я0-9]+"), "_")
        .trim('_')
}