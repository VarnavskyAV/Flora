package com.alaka_ala.flora.data.account.flora

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import androidx.annotation.Keep
import com.alaka_ala.flora.BuildConfig
import com.alaka_ala.flora.data.account.SharedPreferencesSyncStatePersistence
import com.alaka_ala.flora.data.profile.local.AndroidProfileLog
import com.alaka_ala.flora.data.profile.local.ProfileLog
import com.alaka_ala.flora.data.profile.local.backup.ProfileBackupCodec
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.account.AccountSyncFrequency
import com.alaka_ala.flora.domain.account.FilmSubmissionCreateResult
import com.alaka_ala.flora.domain.account.FilmSubmissionItem
import com.alaka_ala.flora.domain.account.FilmSubmissionsPage
import com.alaka_ala.flora.domain.account.FilmSubmissionsResult
import com.alaka_ala.flora.domain.account.FloraAccountController
import com.alaka_ala.flora.domain.account.FloraAccountError
import com.alaka_ala.flora.domain.account.FloraAccountResult
import com.alaka_ala.flora.domain.account.FloraAccountState
import com.alaka_ala.flora.domain.account.FloraAccountStatus
import com.alaka_ala.flora.domain.account.FloraLinkPollResult
import com.alaka_ala.flora.domain.account.FloraProfileRemote
import com.alaka_ala.flora.domain.account.FloraRestoreResult
import com.alaka_ala.flora.domain.account.FloraRestoreSummary
import com.alaka_ala.flora.domain.account.FloraSyncError
import com.alaka_ala.flora.domain.account.FloraTvLinkCode
import com.alaka_ala.flora.domain.account.FloraTvLinkRequestResult
import com.alaka_ala.flora.domain.account.EventMirror
import com.alaka_ala.flora.domain.account.LocalProfileSnapshot
import com.alaka_ala.flora.domain.account.PendingOperation
import com.alaka_ala.flora.domain.account.ProfileSyncEngine
import com.alaka_ala.flora.domain.account.SyncOperationOutcome
import com.alaka_ala.flora.domain.profile.model.ImportStrategy
import com.alaka_ala.flora.domain.profile.model.ProfileOutcome
import com.alaka_ala.flora.domain.profile.ProfileRules
import com.alaka_ala.flora.domain.profile.repository.AppearanceRepository
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.FavoritesRepository
import com.alaka_ala.flora.domain.profile.repository.HistoryRepository
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
import com.alaka_ala.floralib.FloraApi
import com.alaka_ala.floralib.FloraApiException
import com.alaka_ala.floralib.FloraFilmSubmission
import com.alaka_ala.floralib.FloraUser
import com.alaka_ala.floralib.SharedPreferencesTokenStore
import com.alaka_ala.floralib.createDefaultFloraHttpClient
import com.google.gson.Gson
import com.google.gson.JsonParser
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Необязательный аккаунт Flora и фоновая синхронизация профиля.
 *
 * Гарантии, важные для приложения:
 *  * ни один метод не вызывается из UI-потока синхронно; сеть идёт в IO-скоупе;
 *  * ошибки сети/сервера не выбрасываются наружу и не меняют локальные данные;
 *  * очередь и «тень» сохраняются, поэтому недоступный сервер не теряет изменения;
 *  * при 401 токены очищаются, пользователь возвращается в локальный режим;
 *  * выход из аккаунта и локальный wipe не удаляют данные на устройстве.
 *
 * Комментарий для будущих изменений: FloraLib используется только здесь и в
 * [FloraApiProfileRemote]. UI и домен зависят от [FloraAccountController].
 */
class FloraAccountManager(
    context: Context,
    private val favoritesRepository: FavoritesRepository,
    private val historyRepository: HistoryRepository,
    private val activityRepository: ActivityRepository,
    private val playbackProgressRepository: PlaybackProgressRepository,
    private val settingsRepository: SettingsRepository,
    private val appearanceRepository: AppearanceRepository,
    private val profileRepository: ProfileRepository,
    private val log: ProfileLog = AndroidProfileLog,
    private val clock: () -> Long = System::currentTimeMillis,
    private val remoteLogoutTimeoutMs: Long = REMOTE_LOGOUT_TIMEOUT_MS,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : FloraAccountController {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    @Volatile
    private var syncFrequency: AccountSyncFrequency =
        AccountSyncFrequency.fromStored(prefs.getString(KEY_SYNC_FREQUENCY, null))

    private val engine = ProfileSyncEngine(
        persistence = SharedPreferencesSyncStatePersistence(prefs, gson),
        clock = clock,
    )

    private val tokenStore = SharedPreferencesTokenStore(appContext, TOKEN_PREFS_NAME)

    private val httpClient = createDefaultFloraHttpClient().newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private val api: FloraApi = FloraApi(
        baseUrl = FloraApi.DEFAULT_BASE_URL,
        tokenStore = tokenStore,
        httpClient = httpClient,
        onUnauthorized = { handleUnauthorized() },
    )

    private val remote: FloraProfileRemote = FloraApiProfileRemote(api)
    private val serverProfileMapper = ServerProfileBackupMapper()
    private val restoreMutex = Mutex()

    private val _state = MutableStateFlow(FloraAccountState(syncFrequency = syncFrequency))
    override val state: StateFlow<FloraAccountState> = _state.asStateFlow()

    private val flushSignal = Channel<Unit>(Channel.CONFLATED)
    private val forcePing = AtomicBoolean(false)
    private val flushWaitersLock = Any()
    private val flushWaiters = mutableListOf<CompletableDeferred<Boolean>>()

    private var sessionJob: Job? = null
    private var sessionAccountId: String = ""
    @Volatile
    private var sessionGeneration: Long = 0L

    init {
        scope.launch { restoreSession() }
    }

    // ─────────────────────────────── Публичный API ───────────────────────────────

    override suspend fun login(email: String, password: String): FloraAccountResult {
        val normalizedEmail = email.trim()
        if (!looksLikeEmail(normalizedEmail) || password.isEmpty()) {
            return FloraAccountResult.Failure(FloraAccountError.VALIDATION)
        }
        _state.update { it.copy(isBusy = true) }
        var authenticated = false
        return try {
            val result = api.auth.login(normalizedEmail, password)
            authenticated = true
            val user = result.user ?: api.auth.me()
            // Сохранение очереди/«тени» синхронное (commit), поэтому не на Main.
            withContext(Dispatchers.IO) { applyAuthenticatedUser(user) }
            FloraAccountResult.Success
        } catch (cancel: CancellationException) {
            _state.update { it.copy(isBusy = false) }
            throw cancel
        } catch (error: FloraApiException) {
            if (authenticated) api.clearTokens()
            _state.update { it.copy(isBusy = false) }
            FloraAccountResult.Failure(mapAuthError(error))
        } catch (error: Throwable) {
            if (authenticated) api.clearTokens()
            log.error("flora_account_login", error)
            _state.update { it.copy(isBusy = false) }
            FloraAccountResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    override suspend fun register(
        email: String,
        password: String,
        nickname: String?,
    ): FloraAccountResult {
        val normalizedEmail = email.trim()
        val normalizedNickname = nickname?.trim()?.takeIf { it.isNotEmpty() }
        if (!looksLikeEmail(normalizedEmail) ||
            password.length !in 8..72 ||
            (normalizedNickname?.length ?: 0) > 100
        ) {
            return FloraAccountResult.Failure(FloraAccountError.VALIDATION)
        }
        _state.update { it.copy(isBusy = true) }
        var authenticated = false
        return try {
            val result = api.auth.register(normalizedEmail, password, normalizedNickname)
            authenticated = true
            val user = result.user ?: api.auth.me()
            withContext(Dispatchers.IO) { applyAuthenticatedUser(user) }
            FloraAccountResult.Success
        } catch (cancel: CancellationException) {
            _state.update { it.copy(isBusy = false) }
            throw cancel
        } catch (error: FloraApiException) {
            if (authenticated) api.clearTokens()
            _state.update { it.copy(isBusy = false) }
            FloraAccountResult.Failure(mapAuthError(error))
        } catch (error: Throwable) {
            if (authenticated) api.clearTokens()
            log.error("flora_account_register", error)
            _state.update { it.copy(isBusy = false) }
            FloraAccountResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    override suspend fun logout(): FloraAccountResult {
        _state.update { it.copy(isBusy = true) }
        stopSession()
        // Серверный отзыв refresh-токена — best effort с коротким таймаутом:
        // недоступный сервер не должен задерживать выход из аккаунта.
        try {
            withTimeoutOrNull(remoteLogoutTimeoutMs) { api.auth.logout() }
        } catch (cancel: CancellationException) {
            if (!currentCoroutineContext().isActive) throw cancel
        } catch (error: Throwable) {
            log.error("flora_account_logout_remote", error)
        }
        withContext(Dispatchers.IO) {
            api.clearTokens()
            try {
                engine.clearOutbox()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                log.error("flora_account_logout_outbox", error)
            }
            val cached = readCachedAccount()
            if (cached != null) {
                saveCachedAccount(cached.copy(email = null, nickname = null))
            }
        }
        _state.value = FloraAccountState(syncFrequency = syncFrequency)
        return FloraAccountResult.Success
    }

    override fun syncNow() {
        if (!api.isAuthenticated) return
        if (syncFrequency.isDisabled) return
        forcePing.set(true)
        flushSignal.trySend(Unit)
    }

    override fun setSyncFrequency(frequency: AccountSyncFrequency) {
        if (syncFrequency == frequency) return
        syncFrequency = frequency
        prefs.edit().putString(KEY_SYNC_FREQUENCY, frequency.name).apply()
        _state.update { it.copy(syncFrequency = frequency) }
    }

    override fun onLocalProfileWiped() {
        scope.launch {
            stopSession()
            api.clearTokens()
            try {
                engine.forgetAccount()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                log.error("flora_account_wipe_state", error)
            }
            prefs.edit().remove(KEY_CACHED_ACCOUNT).commit()
            _state.value = FloraAccountState(syncFrequency = syncFrequency)
        }
    }

    override fun onLocalProfileImported() {
        scope.launch {
            try {
                if (api.isAuthenticated) {
                    val events = activityRepository.observeEvents().first()
                    engine.requeueEvents(events.map { EventMirror.of(it) })
                    publishProgress()
                } else {
                    // Импорт вне аккаунта: после следующего входа события
                    // импортированной копии должны попасть на сервер.
                    engine.resetEventCursor()
                }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                log.error("flora_account_import_events", error)
            }
        }
    }

    // ─────────────────────────── Восстановление профиля ───────────────────────────

    override suspend fun restoreFromServer(): FloraRestoreResult = restoreMutex.withLock {
        if (!api.isAuthenticated) {
            return@withLock FloraRestoreResult.Failure(FloraAccountError.UNAUTHORIZED)
        }
        if (syncFrequency.isDisabled) {
            return@withLock FloraRestoreResult.Failure(FloraAccountError.SYNC_DISABLED)
        }
        _state.update { it.copy(isRestoring = true, restoreError = null) }
        try {
            val exportJson = JsonParser.parseString(api.profile.export().toString()).asJsonObject
            val remoteSettings = api.settings.get()
            val remoteAppearance = api.appearance.get()
            val localFavorites = favoritesRepository.observeFavorites().first()
            val localHistory = historyRepository.observeHistory().first()
            val localResumes = playbackProgressRepository.getAll()
            val localSettings = settingsRepository.getSettings()
            val localAppearance = appearanceRepository.getAppearance()
            val localProfile = profileRepository.getProfile()
            val exportedAt = exportJson.get("exportedAt")
                ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
                ?.asString
                ?.let(::parseIsoMillis)
                ?: clock()
            val context = ServerMergeContext(
                localProfile = localProfile,
                localFavorites = localFavorites.associateBy {
                    favoriteMergeKey(it.filmId, it.type)
                },
                localHistory = localHistory.associateBy {
                    historyMergeKey(it.filmId, it.type)
                },
                localResumes = localResumes.associateBy { it.movieId },
                localSettings = localSettings,
                localAppearance = localAppearance,
            )
            var snapshot = serverProfileMapper.toBackupSnapshot(
                export = exportJson,
                settingsUpdatedAt = parseIsoMillis(remoteSettings.updatedAt) ?: 0L,
                appearanceUpdatedAt = parseIsoMillis(remoteAppearance.updatedAt) ?: 0L,
                context = context,
                exportedAtFallback = exportedAt,
            )
            val codec = ProfileBackupCodec()
            var encoded = codec.encode(
                snapshot = snapshot,
                exportedAt = exportedAt,
                appVersion = BuildConfig.VERSION_NAME,
            )
            // Локальный импорт ограничен размером файла. Если у пользователя на
            // сервере очень длинный журнал активности, отбрасываем самые старые
            // события/сессии, чтобы не потерять весь профиль из-за лимита.
            var trimAttempts = 0
            while (encoded.json.length > ProfileRules.MAX_BACKUP_CHARS && trimAttempts < 8) {
                val trimmedEvents = if (snapshot.events.size > 1) {
                    snapshot.events.drop(snapshot.events.size / 4)
                } else {
                    snapshot.events
                }
                val trimmedSessions = if (snapshot.sessions.size > 1) {
                    snapshot.sessions.drop(snapshot.sessions.size / 4)
                } else {
                    snapshot.sessions
                }
                if (trimmedEvents.size == snapshot.events.size &&
                    trimmedSessions.size == snapshot.sessions.size
                ) {
                    break
                }
                snapshot = snapshot.copy(events = trimmedEvents, sessions = trimmedSessions)
                encoded = codec.encode(
                    snapshot = snapshot,
                    exportedAt = exportedAt,
                    appVersion = BuildConfig.VERSION_NAME,
                )
                trimAttempts++
            }
            when (val preview = profileRepository.previewImport(encoded.json)) {
                is ProfileOutcome.Failure -> {
                    log.error(
                        "flora_restore_preview",
                        Exception("${preview.error.reason}:${preview.error.details}"),
                    )
                    _state.update {
                        it.copy(isRestoring = false, restoreError = FloraAccountError.RESTORE_FAILED)
                    }
                    return@withLock FloraRestoreResult.Failure(FloraAccountError.RESTORE_FAILED)
                }

                is ProfileOutcome.Success -> Unit
            }
            when (val outcome = profileRepository.importProfile(encoded.json, ImportStrategy.MERGE)) {
                is ProfileOutcome.Success -> {
                    val imported = outcome.value
                    val summary = FloraRestoreSummary(
                        favorites = imported.favoritesApplied,
                        history = imported.historyApplied,
                        sessions = imported.sessionsApplied,
                        events = imported.eventsApplied,
                        resumePoints = imported.resumePointsApplied,
                        searchQueries = imported.searchQueriesApplied,
                        preferences = imported.preferencesApplied,
                    )
                    val now = clock()
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            lastRestoredAt = now,
                            restoreError = null,
                            lastRestore = summary,
                        )
                    }
                    publishProgress()
                    FloraRestoreResult.Success(summary)
                }

                is ProfileOutcome.Failure -> {
                    log.error(
                        "flora_restore_import",
                        Exception("${outcome.error.reason}:${outcome.error.details}"),
                    )
                    _state.update {
                        it.copy(isRestoring = false, restoreError = FloraAccountError.RESTORE_FAILED)
                    }
                    FloraRestoreResult.Failure(FloraAccountError.RESTORE_FAILED)
                }
            }
        } catch (cancel: CancellationException) {
            _state.update { it.copy(isRestoring = false) }
            throw cancel
        } catch (error: FloraApiException) {
            if (error.isUnauthorized || error.isForbidden) {
                handleUnauthorized()
                return@withLock FloraRestoreResult.Failure(FloraAccountError.UNAUTHORIZED)
            }
            val mapped = mapAuthError(error)
            _state.update { it.copy(isRestoring = false, restoreError = mapped) }
            FloraRestoreResult.Failure(mapped)
        } catch (error: Throwable) {
            log.error("flora_restore_failed", error)
            _state.update {
                it.copy(isRestoring = false, restoreError = FloraAccountError.RESTORE_FAILED)
            }
            FloraRestoreResult.Failure(FloraAccountError.RESTORE_FAILED)
        }
    }

    // ─────────────────────────────── Сопряжение ТВ ───────────────────────────────

    override suspend fun requestTvLink(): FloraTvLinkRequestResult {
        val deviceName = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}"
            .trim()
            .ifBlank { "Android TV" }
            .take(100)
        val fingerprint = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.take(255)
        return try {
            val link = api.link.request(deviceName = deviceName, fingerprint = fingerprint)
            FloraTvLinkRequestResult.Success(
                FloraTvLinkCode(
                    code = link.code,
                    expiresAt = link.expiresAt,
                    expiresInSeconds = link.expiresInSeconds,
                    status = link.status,
                )
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            FloraTvLinkRequestResult.Failure(mapAuthError(error))
        } catch (error: Throwable) {
            log.error("flora_link_request", error)
            FloraTvLinkRequestResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    override suspend fun pollTvLink(code: String): FloraLinkPollResult {
        val normalized = normalizeLinkCode(code)
            ?: return FloraLinkPollResult.Failure(FloraAccountError.LINK_CODE_INVALID)
        return try {
            val status = api.link.status(normalized)
            when (status.status.trim().lowercase(Locale.ROOT)) {
                "pending" -> FloraLinkPollResult.Waiting
                "confirmed" -> {
                    val user = status.user ?: try {
                        api.auth.me()
                    } catch (error: Throwable) {
                        api.clearTokens()
                        throw error
                    }
                    withContext(Dispatchers.IO) { applyAuthenticatedUser(user) }
                    FloraLinkPollResult.Confirmed
                }

                "expired", "cancelled", "consumed" -> FloraLinkPollResult.Expired
                else -> FloraLinkPollResult.Waiting
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            when {
                error.isNotFound -> FloraLinkPollResult.Failure(FloraAccountError.LINK_CODE_INVALID)
                error.isUnauthorized || error.isForbidden ->
                    FloraLinkPollResult.Failure(FloraAccountError.UNAUTHORIZED)

                else -> FloraLinkPollResult.Failure(mapAuthError(error))
            }
        } catch (error: Throwable) {
            log.error("flora_link_poll", error)
            FloraLinkPollResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    override suspend fun confirmTvLink(code: String): FloraAccountResult {
        if (!api.isAuthenticated) return FloraAccountResult.Failure(FloraAccountError.UNAUTHORIZED)
        val normalized = normalizeLinkCode(code)
            ?: return FloraAccountResult.Failure(FloraAccountError.LINK_CODE_INVALID)
        return try {
            api.link.confirm(normalized)
            FloraAccountResult.Success
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            when {
                error.statusCode == 400 || error.isNotFound ->
                    FloraAccountResult.Failure(FloraAccountError.LINK_CODE_INVALID)

                else -> FloraAccountResult.Failure(mapAuthError(error))
            }
        } catch (error: Throwable) {
            log.error("flora_link_confirm", error)
            FloraAccountResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    // ─────────────────────────────── Заявки на фильмы ───────────────────────────────

    override suspend fun loadMyFilmSubmissions(page: Int, limit: Int): FilmSubmissionsResult {
        if (!api.isAuthenticated) return FilmSubmissionsResult.Failure(FloraAccountError.UNAUTHORIZED)
        return try {
            val result = api.filmSubmissions.my(
                page = page.coerceAtLeast(1),
                limit = limit.coerceIn(1, 50),
            )
            FilmSubmissionsResult.Success(
                FilmSubmissionsPage(
                    items = result.items.map { it.toDomainItem() },
                    page = result.page,
                    limit = result.limit,
                    total = result.total,
                    pages = result.pages,
                )
            )
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            FilmSubmissionsResult.Failure(mapAuthError(error))
        } catch (error: Throwable) {
            log.error("flora_submissions_load", error)
            FilmSubmissionsResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    override suspend fun submitFilm(
        kinopoiskId: Int,
        note: String?,
    ): FilmSubmissionCreateResult {
        if (!api.isAuthenticated) {
            return FilmSubmissionCreateResult.Failure(FloraAccountError.UNAUTHORIZED)
        }
        if (kinopoiskId <= 0) {
            return FilmSubmissionCreateResult.Failure(FloraAccountError.VALIDATION)
        }
        val safeNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(1000)
        return try {
            val created = api.filmSubmissions.create(kinopoiskId = kinopoiskId, note = safeNote)
            FilmSubmissionCreateResult.Success(created.toDomainItem())
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            when {
                error.statusCode == 409 ->
                    FilmSubmissionCreateResult.Failure(FloraAccountError.ALREADY_SUBMITTED)

                error.isUnauthorized || error.isForbidden ->
                    FilmSubmissionCreateResult.Failure(FloraAccountError.UNAUTHORIZED)

                else -> FilmSubmissionCreateResult.Failure(mapAuthError(error))
            }
        } catch (error: Throwable) {
            log.error("flora_submission_create", error)
            FilmSubmissionCreateResult.Failure(FloraAccountError.UNKNOWN)
        }
    }

    // ─────────────────────────────── Восстановление ───────────────────────────────

    private suspend fun restoreSession() {
        if (!api.isAuthenticated) return
        val cached = readCachedAccount()
        if (cached != null) {
            engine.prepareAccount(cached.id)
            _state.value = FloraAccountState(
                status = FloraAccountStatus.SIGNED_IN,
                email = cached.email,
                nickname = cached.nickname,
                pendingCount = engine.pendingCount(),
                lastSyncedAt = engine.lastSyncedAt(),
                syncFrequency = syncFrequency,
            )
            startSession(cached.id)
        }
        try {
            val user = api.auth.me()
            applyAuthenticatedUser(user)
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            if (error.isUnauthorized || error.isForbidden) {
                handleUnauthorizedNow()
            } else if (cached == null) {
                log.error("flora_account_restore", error)
            }
        } catch (error: Throwable) {
            log.error("flora_account_restore", error)
        }
    }

    private suspend fun applyAuthenticatedUser(user: FloraUser) {
        engine.prepareAccount(user.id)
        saveCachedAccount(CachedAccount(user.id, user.email, user.nickname))
        val pending = engine.pendingCount()
        val syncedAt = engine.lastSyncedAt()
        _state.update {
            it.copy(
                status = FloraAccountStatus.SIGNED_IN,
                email = user.email ?: it.email,
                nickname = user.nickname ?: it.nickname,
                isBusy = false,
                pendingCount = pending,
                lastSyncedAt = syncedAt,
                syncError = null,
            )
        }
        startSession(user.id)
        // После входа мягко подтягиваем серверную копию: MERGE не затирает
        // локальные записи, которые новее серверных. В ручном режиме и при
        // полностью отключённой синхронизации автоматический pull не нужен.
        // Отправка локальных изменений идёт по расписанию, а не сразу после входа.
        if (syncFrequency.isAutomatic) {
            scope.launch { restoreFromServer() }
        }
    }

    // ─────────────────────────────── Сессия и коллектор ───────────────────────────────

    private fun startSession(accountId: String) {
        if (sessionJob?.isActive == true && sessionAccountId == accountId) {
            return
        }
        sessionJob?.cancel()
        sessionGeneration++
        sessionAccountId = accountId
        sessionJob = scope.launch {
            supervisorScope {
                launch { collectLocalChanges() }
                launch { workerLoop() }
                launch { periodicSyncLoop() }
            }
        }
    }

    private suspend fun stopSession() {
        sessionGeneration++
        val job = sessionJob
        sessionJob = null
        sessionAccountId = ""
        job?.cancelAndJoin()
    }

    private suspend fun collectLocalChanges() {
        val profileFlow = combine(
            favoritesRepository.observeFavorites(),
            historyRepository.observeHistory(),
            playbackProgressRepository.observeAll(),
            settingsRepository.observeSettings(),
            appearanceRepository.observeAppearance(),
        ) { favorites, history, resumes, settings, appearance ->
            LocalProfileSnapshot(
                favorites = favorites,
                history = history,
                resumes = resumes,
                settings = settings,
                appearance = appearance,
            )
        }
        combine(
            profileFlow,
            activityRepository.observeEvents(),
            activityRepository.observeSessions(),
        ) { snapshot, events, sessions ->
            snapshot.copy(events = events, sessions = sessions)
        }.catch { error ->
            log.error("flora_sync_collect", error)
        }.collect { snapshot ->
            try {
                engine.onLocalSnapshot(snapshot)
                publishProgress()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (error: Throwable) {
                log.error("flora_sync_diff", error)
            }
        }
    }

    private suspend fun publishProgress() {
        val pending = engine.pendingCount()
        val syncedAt = engine.lastSyncedAt()
        _state.update { it.copy(pendingCount = pending, lastSyncedAt = syncedAt) }
    }

    // ───────────────────────────── Периодическая синхронизация ─────────────────────────────

    /**
     * Автоматическая синхронизация по выбранной частоте. При изменении настройки
     * расписание пересоздаётся; для [AccountSyncFrequency.MANUAL] и
     * [AccountSyncFrequency.NEVER] таймер не запускается.
     */
    private suspend fun periodicSyncLoop() {
        _state
            .map { it.syncFrequency }
            .distinctUntilChanged()
            .collectLatest { frequency ->
                val interval = frequency.intervalMs ?: return@collectLatest
                while (currentCoroutineContext().isActive) {
                    delay(interval)
                    runScheduledSync()
                }
            }
    }

    /**
     * Один плановый запуск: сначала отправляем накопленную очередь и проверяем
     * связь, затем загружаем серверную копию (pull/merge). Порядок важен:
     * локальные изменения и удаления должны дойти до сервера раньше, чем мы
     * заберём его состояние. Ошибки не выходят наружу.
     */
    private suspend fun runScheduledSync() {
        if (!syncFrequency.isAutomatic) return
        if (!api.isAuthenticated) return
        if (_state.value.status != FloraAccountStatus.SIGNED_IN) return
        if (_state.value.isBusy || _state.value.isRestoring) return
        if (!flushPendingAndAwait(SYNC_FLUSH_WAIT_TIMEOUT_MS)) return
        if (!syncFrequency.isAutomatic) return
        if (!api.isAuthenticated) return
        // Проверка связи не удалась — сервер недоступен. Не добавляем ещё один
        // заведомо неудачный запрос, повторим в следующий плановый запуск.
        if (_state.value.syncError == FloraSyncError.OFFLINE) return
        try {
            restoreFromServer()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Throwable) {
            log.error("flora_sync_scheduled", error)
        }
    }

    /**
     * Разбудить воркер отправки и дождаться, пока очередь опустеет и проверка
     * связи завершится. Возвращает false при таймауте, отключённой синхронизации
     * или потере сессии.
     */
    private suspend fun flushPendingAndAwait(timeoutMs: Long): Boolean {
        if (!api.isAuthenticated) return false
        if (syncFrequency.isDisabled) return false
        val waiter = CompletableDeferred<Boolean>()
        synchronized(flushWaitersLock) { flushWaiters.add(waiter) }
        forcePing.set(true)
        flushSignal.trySend(Unit)
        return try {
            withTimeoutOrNull(timeoutMs) { waiter.await() } ?: false
        } finally {
            synchronized(flushWaitersLock) { flushWaiters.remove(waiter) }
        }
    }

    private fun completeFlushWaiters(success: Boolean) {
        val waiters = synchronized(flushWaitersLock) {
            flushWaiters.toList().also { flushWaiters.clear() }
        }
        waiters.forEach { it.complete(success) }
    }

    // ─────────────────────────────── Отправка очереди ───────────────────────────────

    private suspend fun workerLoop() {
        var backoffMs = 0L
        var consecutiveFailures = 0
        try {
            while (currentCoroutineContext().isActive) {
                if (syncFrequency.isDisabled) {
                    // «Не обновлять»: ничего не отправляем. Просыпаемся на
                    // ручной запуск, плановый запуск или смену режима.
                    _state.update { it.copy(isSyncing = false) }
                    completeFlushWaiters(false)
                    flushSignal.receive()
                    continue
                }
                val operation = try {
                    engine.nextOperation()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: Throwable) {
                    log.error("flora_sync_next", error)
                    null
                }
                if (operation == null) {
                    _state.update { it.copy(isSyncing = false) }
                    publishProgress()
                    if (forcePing.compareAndSet(true, false)) {
                        val connected = pingServer()
                        backoffMs = 0L
                        consecutiveFailures = 0
                        if (!connected) return
                        continue
                    }
                    backoffMs = 0L
                    consecutiveFailures = 0
                    completeFlushWaiters(true)
                    flushSignal.receive()
                    continue
                }
                _state.update { it.copy(isSyncing = true) }
                try {
                    executeRemote(operation)
                    engine.complete(operation, SyncOperationOutcome.COMPLETED)
                    val pending = engine.pendingCount()
                    val syncedAt = engine.lastSyncedAt()
                    backoffMs = 0L
                    consecutiveFailures = 0
                    _state.update {
                        it.copy(
                            isSyncing = pending > 0,
                            pendingCount = pending,
                            lastSyncedAt = syncedAt,
                            syncError = null,
                        )
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (error: FloraApiException) {
                    if (error.isUnauthorized || error.isForbidden) {
                        handleUnauthorized()
                        return
                    }
                    if (error.isNetworkError || error.statusCode == 429 || error.statusCode >= 500) {
                        _state.update {
                            it.copy(isSyncing = false, syncError = FloraSyncError.OFFLINE)
                        }
                        consecutiveFailures++
                        if (consecutiveFailures >= MAX_CONSECUTIVE_SYNC_FAILURES) {
                            // Не долбим недоступный сервер: остаток очереди
                            // отправим в следующий плановый или ручной запуск.
                            completeFlushWaiters(false)
                            backoffMs = 0L
                            consecutiveFailures = 0
                            flushSignal.receive()
                            continue
                        }
                        backoffMs = nextBackoff(backoffMs)
                        delay(backoffMs)
                    } else {
                        // Сервер окончательно отклонил конкретную операцию: снимаем её,
                        // чтобы она не блокировала остальную очередь.
                        log.error("flora_sync_rejected", error)
                        try {
                            engine.complete(operation, SyncOperationOutcome.DROPPED)
                        } catch (cancel: CancellationException) {
                            throw cancel
                        } catch (dropError: Throwable) {
                            log.error("flora_sync_drop", dropError)
                        }
                        val pending = engine.pendingCount()
                        consecutiveFailures = 0
                        _state.update {
                            it.copy(
                                isSyncing = pending > 0,
                                pendingCount = pending,
                                syncError = FloraSyncError.SERVER_REJECTED,
                            )
                        }
                    }
                } catch (error: Throwable) {
                    log.error("flora_sync_failed", error)
                    _state.update {
                        it.copy(isSyncing = false, syncError = FloraSyncError.OFFLINE)
                    }
                    consecutiveFailures++
                    if (consecutiveFailures >= MAX_CONSECUTIVE_SYNC_FAILURES) {
                        completeFlushWaiters(false)
                        backoffMs = 0L
                        consecutiveFailures = 0
                        flushSignal.receive()
                        continue
                    }
                    backoffMs = nextBackoff(backoffMs)
                    delay(backoffMs)
                }
            }
        } finally {
            completeFlushWaiters(false)
        }
    }

    private suspend fun executeRemote(operation: PendingOperation) {
        when (operation) {
            PendingOperation.ClearFavorites -> remote.clearFavorites()
            is PendingOperation.UpsertFavorite -> remote.upsertFavorite(operation.value)
            is PendingOperation.RemoveFavorite -> remote.removeFavorite(operation.filmId)
            PendingOperation.ClearHistory -> remote.clearHistory()
            is PendingOperation.UpsertHistory -> remote.upsertHistory(operation.value)
            is PendingOperation.RemoveHistory -> remote.removeHistory(operation.filmId)
            PendingOperation.ClearResumes -> remote.clearResumes()
            is PendingOperation.UpsertResume -> remote.upsertResume(operation.value)
            is PendingOperation.RemoveResume -> remote.removeResume(operation.movieId)
            is PendingOperation.UpdateSettings -> remote.updateSettings(operation.value)
            is PendingOperation.UpdateAppearance -> remote.updateAppearance(operation.value)
            is PendingOperation.SendEvents -> remote.sendEvents(operation.events)
            is PendingOperation.SendSessions -> remote.sendSessions(operation.sessions)
        }
    }

    private suspend fun pingServer(): Boolean {
        return try {
            val user = api.auth.me()
            saveCachedAccount(CachedAccount(user.id, user.email, user.nickname))
            val now = clock()
            engine.markSynced(now)
            _state.update {
                it.copy(
                    email = user.email ?: it.email,
                    nickname = user.nickname ?: it.nickname,
                    lastSyncedAt = now,
                    syncError = null,
                )
            }
            true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: FloraApiException) {
            if (error.isUnauthorized || error.isForbidden) {
                handleUnauthorized()
                false
            } else {
                _state.update { it.copy(syncError = FloraSyncError.OFFLINE) }
                true
            }
        } catch (error: Throwable) {
            _state.update { it.copy(syncError = FloraSyncError.OFFLINE) }
            true
        }
    }

    private fun nextBackoff(currentMs: Long): Long =
        if (currentMs <= 0L) INITIAL_BACKOFF_MS else (currentMs * 2L).coerceAtMost(MAX_BACKOFF_MS)

    private fun handleUnauthorized() {
        // Запоминаем поколение сессии: если, пока задача очистки ждала запуска,
        // пользователь успел войти заново, старый 401 не должен сбросить новый вход.
        val generation = sessionGeneration
        scope.launch {
            if (generation != sessionGeneration) return@launch
            if (_state.value.isBusy) return@launch
            if (_state.value.status != FloraAccountStatus.SIGNED_IN) return@launch
            handleUnauthorizedNow()
        }
    }

    /**
     * Немедленная локальная очистка сессии. Вызывается из restoreSession и из
     * [handleUnauthorized] вне контекста sessionJob (иначе отменили бы сами себя).
     */
    private suspend fun handleUnauthorizedNow() {
        stopSession()
        api.clearTokens()
        // accountId и «тень» оставляем: после повторного входа в тот же
        // аккаунт несинхронизированные изменения отправятся заново.
        val cached = readCachedAccount()
        if (cached != null) {
            saveCachedAccount(cached.copy(email = null, nickname = null))
        }
        _state.value = FloraAccountState(
            status = FloraAccountStatus.LOCAL_ONLY,
            syncFrequency = syncFrequency,
        )
    }

    // ─────────────────────────────── Ошибки и кэш ───────────────────────────────

    private fun mapAuthError(error: FloraApiException): FloraAccountError = when {
        error.isNetworkError -> FloraAccountError.NETWORK
        error.statusCode == 401 -> FloraAccountError.INVALID_CREDENTIALS
        error.statusCode == 403 -> FloraAccountError.UNAUTHORIZED
        error.statusCode == 409 -> FloraAccountError.EMAIL_TAKEN
        error.statusCode == 400 || error.statusCode == 422 -> FloraAccountError.VALIDATION
        error.statusCode == 429 || error.statusCode >= 500 -> FloraAccountError.SERVER
        else -> FloraAccountError.UNKNOWN
    }

    private fun looksLikeEmail(value: String): Boolean =
        value.length in 3..320 && EMAIL_REGEX.matches(value)

    private fun normalizeLinkCode(raw: String): String? {
        val code = raw.trim().uppercase(Locale.ROOT)
        return code.takeIf { it.length == 6 && it.all(Char::isLetterOrDigit) }
    }

    private fun FloraFilmSubmission.toDomainItem(): FilmSubmissionItem = FilmSubmissionItem(
        id = id,
        kinopoiskId = kinopoiskId,
        note = note,
        status = status?.takeIf { it.isNotBlank() } ?: "pending",
        createdAt = createdAt,
        reviewComment = reviewComment,
        filmName = film?.nameRu?.takeIf { it.isNotBlank() } ?: film?.nameEn,
    )

    private fun readCachedAccount(): CachedAccount? = runCatching {
        prefs.getString(KEY_CACHED_ACCOUNT, null)?.let { raw ->
            gson.fromJson(raw, CachedAccount::class.java).takeIf { it.id.isNotBlank() }
        }
    }.getOrNull()

    private fun saveCachedAccount(account: CachedAccount) {
        prefs.edit().putString(KEY_CACHED_ACCOUNT, gson.toJson(account)).commit()
    }

    @Keep
    private data class CachedAccount(
        val id: String = "",
        val email: String? = null,
        val nickname: String? = null,
    )

    private companion object {
        const val PREFS_NAME = "flora_account_sync"
        const val TOKEN_PREFS_NAME = "flora_account_auth"
        const val KEY_CACHED_ACCOUNT = "cached_account"
        const val KEY_SYNC_FREQUENCY = "sync_frequency"
        const val REMOTE_LOGOUT_TIMEOUT_MS = 2_500L
        const val INITIAL_BACKOFF_MS = 5_000L
        const val MAX_BACKOFF_MS = 60_000L
        const val MAX_CONSECUTIVE_SYNC_FAILURES = 4
        const val SYNC_FLUSH_WAIT_TIMEOUT_MS = 120_000L
        val EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
