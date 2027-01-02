package com.alaka_ala.flora.ui.common.account

import androidx.annotation.StringRes
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.AccountSyncFrequency

/** Название варианта частоты для карточек настроек (телефон и ТВ). */
@StringRes
fun AccountSyncFrequency.titleRes(): Int = when (this) {
    AccountSyncFrequency.EVERY_20_MINUTES -> R.string.settings_sync_option_20_min
    AccountSyncFrequency.EVERY_35_MINUTES -> R.string.settings_sync_option_35_min
    AccountSyncFrequency.EVERY_HOUR -> R.string.settings_sync_option_1_hour
    AccountSyncFrequency.EVERY_12_HOURS -> R.string.settings_sync_option_12_hours
    AccountSyncFrequency.NEVER -> R.string.settings_sync_option_never
    AccountSyncFrequency.MANUAL -> R.string.settings_sync_option_manual
}

/** Пояснение к выбранному варианту частоты. */
@StringRes
fun AccountSyncFrequency.descriptionRes(): Int = when (this) {
    AccountSyncFrequency.NEVER -> R.string.settings_sync_desc_never
    AccountSyncFrequency.MANUAL -> R.string.settings_sync_desc_manual
    else -> R.string.settings_sync_desc_auto
}

/** Короткая подпись для шкалы ползунка в настройках телефона. */
@StringRes
fun AccountSyncFrequency.shortLabelRes(): Int = when (this) {
    AccountSyncFrequency.EVERY_20_MINUTES -> R.string.settings_sync_short_20_min
    AccountSyncFrequency.EVERY_35_MINUTES -> R.string.settings_sync_short_35_min
    AccountSyncFrequency.EVERY_HOUR -> R.string.settings_sync_short_1_hour
    AccountSyncFrequency.EVERY_12_HOURS -> R.string.settings_sync_short_12_hours
    AccountSyncFrequency.NEVER -> R.string.settings_sync_short_never
    AccountSyncFrequency.MANUAL -> R.string.settings_sync_short_manual
}
