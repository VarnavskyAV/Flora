package com.alaka_ala.flora.domain.account

/**
 * Частота синхронизации необязательного аккаунта Flora с сервером.
 *
 * Настройка управляет синхронизацией в обе стороны: отправкой локальных
 * изменений (outbox) и загрузкой данных с сервера (pull/merge).
 * [intervalMs] задаёт период автоматических запусков, `null` означает их
 * отсутствие. Для [MANUAL] синхронизация доступна только по явному действию
 * пользователя, для [NEVER] она отключена полностью.
 */
enum class AccountSyncFrequency(
    val intervalMs: Long?,
) {
    EVERY_20_MINUTES(20 * 60_000L),
    EVERY_35_MINUTES(35 * 60_000L),
    EVERY_HOUR(60 * 60_000L),
    EVERY_12_HOURS(12 * 60 * 60_000L),
    NEVER(null),
    MANUAL(null),
    ;

    /** Есть ли автоматический запуск по таймеру. */
    val isAutomatic: Boolean
        get() = intervalMs != null

    /** Синхронизация выключена полностью, включая ручные действия. */
    val isDisabled: Boolean
        get() = this == NEVER

    companion object {
        /** Значение для новых установок и при повреждённых сохранённых данных. */
        val DEFAULT: AccountSyncFrequency = EVERY_35_MINUTES

        fun fromStored(value: String?): AccountSyncFrequency =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
