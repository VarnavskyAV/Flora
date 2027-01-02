package com.alaka_ala.flora.domain.account

/**
 * Частота синхронизации необязательного аккаунта Flora с сервером.
 *
 * Настройка управляет автоматической загрузкой данных с сервера (pull/merge):
 * [intervalMs] задаёт её период, `null` означает отсутствие автоматических
 * запусков. Для [MANUAL] загрузка доступна только по явному действию
 * пользователя, для [NEVER] она отключена полностью (отправка локальных
 * изменений продолжает работать как обычно).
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

    /** Загрузка данных с сервера выключена полностью, включая ручные действия. */
    val isDisabled: Boolean
        get() = this == NEVER

    companion object {
        /** Значение для новых установок и при повреждённых сохранённых данных. */
        val DEFAULT: AccountSyncFrequency = EVERY_HOUR

        fun fromStored(value: String?): AccountSyncFrequency =
            entries.firstOrNull { it.name == value } ?: DEFAULT
    }
}
