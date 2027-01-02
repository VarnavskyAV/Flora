package com.alaka_ala.flora.ui.common.account

import com.alaka_ala.flora.domain.account.FilmSubmissionCreateResult
import com.alaka_ala.flora.domain.account.FilmSubmissionsResult
import com.alaka_ala.flora.domain.account.FloraAccountResult
import com.alaka_ala.flora.domain.account.FloraLinkPollResult
import com.alaka_ala.flora.domain.account.FloraRestoreResult
import com.alaka_ala.flora.domain.account.FloraTvLinkRequestResult

/**
 * Действия аккаунта, которые UI получает от ViewModel. Благодаря этой обёртке
 * диалоги не знают ни о ViewModel, ни о FloraLib и переиспользуются на телефоне и ТВ.
 */
class FloraAccountActions(
    val login: suspend (String, String) -> FloraAccountResult,
    val register: suspend (String, String, String?) -> FloraAccountResult,
    val logout: suspend () -> FloraAccountResult,
    val syncNow: () -> Unit,
    val restore: suspend () -> FloraRestoreResult,
    val requestTvLink: suspend () -> FloraTvLinkRequestResult,
    val pollTvLink: suspend (String) -> FloraLinkPollResult,
    val confirmTvLink: suspend (String) -> FloraAccountResult,
    val loadSubmissions: suspend (Int, Int) -> FilmSubmissionsResult,
    val submitFilm: suspend (Int, String?) -> FilmSubmissionCreateResult,
)
