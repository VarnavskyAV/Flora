package com.alaka_ala.flora.domain.account

import kotlinx.coroutines.flow.StateFlow

/**
 * Состояние необязательного аккаунта Flora.
 *
 * Локальный профиль существует всегда и не зависит от этого состояния:
 * [LOCAL_ONLY] — обычная работа приложения без сервера, [SIGNED_IN] — включена
 * фоновая синхронизация выбранных разделов профиля.
 */
enum class FloraAccountStatus {
    LOCAL_ONLY,
    SIGNED_IN,
}

enum class FloraAccountError {
    NETWORK,
    INVALID_CREDENTIALS,
    EMAIL_TAKEN,
    VALIDATION,
    UNAUTHORIZED,
    SERVER,
    UNKNOWN,
    LINK_CODE_INVALID,
    ALREADY_SUBMITTED,
    RESTORE_FAILED,

    /** Синхронизация отключена в настройках («Не обновлять»). */
    SYNC_DISABLED,
}

/** Последняя проблема фоновой синхронизации. */
enum class FloraSyncError {
    /** Сервер недоступен или ответил 5xx/429 — очередь сохраняется и будет повторена. */
    OFFLINE,

    /** Сервер отклонил конкретную операцию (4xx) — она снята с очереди, остальные продолжаются. */
    SERVER_REJECTED,
}

data class FloraAccountState(
    val status: FloraAccountStatus = FloraAccountStatus.LOCAL_ONLY,
    val email: String? = null,
    val nickname: String? = null,
    val isBusy: Boolean = false,
    val isSyncing: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncedAt: Long? = null,
    val syncError: FloraSyncError? = null,
    val isRestoring: Boolean = false,
    val lastRestoredAt: Long? = null,
    val restoreError: FloraAccountError? = null,
    val lastRestore: FloraRestoreSummary? = null,
    /** Выбранная в настройках частота синхронизации аккаунта. */
    val syncFrequency: AccountSyncFrequency = AccountSyncFrequency.DEFAULT,
)

sealed interface FloraAccountResult {
    data object Success : FloraAccountResult

    data class Failure(val error: FloraAccountError) : FloraAccountResult
}

/** Что удалось применить при слиянии профиля с серверной копией. */
data class FloraRestoreSummary(
    val favorites: Int = 0,
    val history: Int = 0,
    val sessions: Int = 0,
    val events: Int = 0,
    val resumePoints: Int = 0,
    val searchQueries: Int = 0,
    val preferences: Int = 0,
) {
    val total: Int
        get() = favorites + history + sessions + events + resumePoints + searchQueries + preferences
}

sealed interface FloraRestoreResult {
    data class Success(val summary: FloraRestoreSummary) : FloraRestoreResult

    data class Failure(val error: FloraAccountError) : FloraRestoreResult
}

data class FloraTvLinkCode(
    val code: String,
    val expiresAt: String?,
    val expiresInSeconds: Long?,
    val status: String?,
)

sealed interface FloraTvLinkRequestResult {
    data class Success(val link: FloraTvLinkCode) : FloraTvLinkRequestResult

    data class Failure(val error: FloraAccountError) : FloraTvLinkRequestResult
}

sealed interface FloraLinkPollResult {
    data object Waiting : FloraLinkPollResult

    data object Confirmed : FloraLinkPollResult

    data object Expired : FloraLinkPollResult

    data class Failure(val error: FloraAccountError) : FloraLinkPollResult
}

data class FilmSubmissionItem(
    val id: String,
    val kinopoiskId: Long?,
    val note: String?,
    val status: String,
    val createdAt: String?,
    val reviewComment: String?,
    val filmName: String?,
)

data class FilmSubmissionsPage(
    val items: List<FilmSubmissionItem>,
    val page: Int,
    val limit: Int,
    val total: Int,
    val pages: Int,
)

sealed interface FilmSubmissionsResult {
    data class Success(val page: FilmSubmissionsPage) : FilmSubmissionsResult

    data class Failure(val error: FloraAccountError) : FilmSubmissionsResult
}

sealed interface FilmSubmissionCreateResult {
    data class Success(val item: FilmSubmissionItem) : FilmSubmissionCreateResult

    data class Failure(val error: FloraAccountError) : FilmSubmissionCreateResult
}

/**
 * Контроллер необязательного аккаунта Flora для UI. Не тянет в экраны
 * зависимости FloraLib: всё общение с библиотекой остаётся в data-слое.
 */
interface FloraAccountController {
    val state: StateFlow<FloraAccountState>

    suspend fun login(email: String, password: String): FloraAccountResult

    suspend fun register(
        email: String,
        password: String,
        nickname: String? = null,
    ): FloraAccountResult

    suspend fun logout(): FloraAccountResult

    /** Разбудить отправку очереди и проверить связь с сервером. */
    fun syncNow()

    /**
     * Изменить частоту синхронизации аккаунта (отправка и загрузка данных).
     * Выбор сохраняется на устройстве и применяется сразу: расписание
     * перезапускается, а очередь перестаёт отправляться в режиме «Не обновлять».
     */
    fun setSyncFrequency(frequency: AccountSyncFrequency)

    /**
     * Локальный профиль полностью очищен. Аккаунт отключается локально,
     * серверная копия при этом не изменяется.
     */
    fun onLocalProfileWiped()

    /**
     * Локальный профиль импортирован (MERGE/REPLACE). События активности
     * переотправляются, чтобы на сервере появились и события из резервной копии;
     * дубли отсекает идемпотентный /events/batch.
     */
    fun onLocalProfileImported()

    /**
     * Загрузить профиль с сервера и объединить с локальным (MERGE: более старые
     * записи не перезаписывают локальные). Локальные данные при этом не удаляются.
     */
    suspend fun restoreFromServer(): FloraRestoreResult

    /** ТВ запрашивает код сопряжения; телефон подтверждает его под своим аккаунтом. */
    suspend fun requestTvLink(): FloraTvLinkRequestResult

    /** Опрос статуса кода ТВ-устройством. При confirmed токены уже сохранены. */
    suspend fun pollTvLink(code: String): FloraLinkPollResult

    /** Телефон (уже авторизованный) подтверждает код с ТВ. */
    suspend fun confirmTvLink(code: String): FloraAccountResult

    suspend fun loadMyFilmSubmissions(page: Int = 1, limit: Int = 20): FilmSubmissionsResult

    suspend fun submitFilm(kinopoiskId: Int, note: String?): FilmSubmissionCreateResult
}
