package com.alaka_ala.flora.ui.common.account

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.account.FloraAccountError
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FloraSyncError
import java.text.DateFormat
import java.util.Date

/**
 * Одна строка статуса синхронизации для карточки на телефоне и диалога на ТВ.
 * Приоритет: ошибка сервера → идёт отправка → очередь → последняя синхронизация.
 */
@Composable
internal fun floraSyncStatusText(state: FloraAccountState): String {
    val lastSynced = state.lastSyncedAt?.let { millis ->
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))
    }
    return when {
        state.syncError == FloraSyncError.OFFLINE ->
            stringResource(R.string.flora_account_offline)

        state.syncError == FloraSyncError.SERVER_REJECTED ->
            stringResource(R.string.flora_account_server_rejected)

        state.isSyncing ->
            stringResource(R.string.flora_account_syncing)

        state.pendingCount > 0 ->
            stringResource(R.string.flora_account_pending, state.pendingCount)

        lastSynced != null ->
            stringResource(R.string.flora_account_synced_at, lastSynced)

        else -> stringResource(R.string.flora_account_synced)
    }
}

/**
 * Стабильная строка «когда была синхронизация» для карточки профиля.
 * Не зависит от того, идёт ли сейчас отправка или загрузка, поэтому текст
 * не переключается между статусами во время синхронизации.
 */
@Composable
internal fun floraLastSyncText(state: FloraAccountState): String {
    val lastSynced = state.lastSyncedAt?.let { millis ->
        DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(millis))
    }
    return if (lastSynced != null) {
        stringResource(R.string.flora_account_synced_at, lastSynced)
    } else {
        stringResource(R.string.flora_account_not_synced)
    }
}

/**
 * Короткий статус текущей синхронизации для второй строки карточки профиля.
 * Длинные пояснения об ошибках остаются в диалоге аккаунта.
 */
@Composable
internal fun floraSyncActivityText(state: FloraAccountState): String = when {
    state.syncError == FloraSyncError.OFFLINE ->
        stringResource(R.string.flora_account_offline_short)

    state.syncError == FloraSyncError.SERVER_REJECTED ->
        stringResource(R.string.flora_account_server_rejected_short)

    state.syncFrequency.isDisabled ->
        stringResource(R.string.flora_account_sync_disabled)

    state.isSyncing || state.isRestoring ->
        stringResource(R.string.flora_account_syncing)

    state.pendingCount > 0 ->
        stringResource(R.string.flora_account_pending, state.pendingCount)

    else -> stringResource(R.string.flora_account_sync_idle)
}

@Composable
internal fun floraAccountErrorText(error: FloraAccountError): String =
    stringResource(
        when (error) {
            FloraAccountError.NETWORK -> R.string.flora_account_error_network
            FloraAccountError.INVALID_CREDENTIALS -> R.string.flora_account_error_credentials
            FloraAccountError.EMAIL_TAKEN -> R.string.flora_account_error_email_taken
            FloraAccountError.VALIDATION -> R.string.flora_account_error_validation
            FloraAccountError.UNAUTHORIZED -> R.string.flora_account_error_unauthorized
            FloraAccountError.SERVER -> R.string.flora_account_error_server
            FloraAccountError.UNKNOWN -> R.string.flora_account_error_unknown
            FloraAccountError.LINK_CODE_INVALID -> R.string.flora_account_error_link_code
            FloraAccountError.ALREADY_SUBMITTED -> R.string.flora_account_error_already_submitted
            FloraAccountError.RESTORE_FAILED -> R.string.flora_account_error_restore
            FloraAccountError.SYNC_DISABLED -> R.string.flora_account_error_sync_disabled
        }
    )

@Composable
internal fun floraSubmissionStatusText(status: String): String = stringResource(
    when (status.trim().lowercase()) {
        "approved" -> R.string.flora_submission_status_approved
        "rejected" -> R.string.flora_submission_status_rejected
        else -> R.string.flora_submission_status_pending
    }
)
