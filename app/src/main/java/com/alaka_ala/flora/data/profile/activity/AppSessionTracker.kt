package com.alaka_ala.flora.data.profile.activity

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.alaka_ala.flora.data.profile.local.ProfileLog
import com.alaka_ala.flora.domain.profile.repository.ActivityRepository
import com.alaka_ala.flora.domain.profile.repository.ProfileRepository
import com.alaka_ala.flora.domain.profile.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Считает время только на переднем плане процесса. Activity внутри приложения
 * (например, плеер) не завершают сессию, а уход в фон — завершает.
 */
class AppSessionTracker(
    private val profileRepository: ProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val activityRepository: ActivityRepository,
    private val scope: CoroutineScope,
    private val log: ProfileLog,
) : DefaultLifecycleObserver {

    private enum class Signal { START, STOP }

    private val signals = Channel<Signal>(Channel.UNLIMITED)
    private var ticker: Job? = null

    init {
        scope.launch {
            for (signal in signals) {
                when (signal) {
                    Signal.START -> onForeground()
                    Signal.STOP -> onBackground()
                }
            }
        }
    }

    override fun onStart(owner: LifecycleOwner) {
        signals.trySend(Signal.START)
    }

    override fun onStop(owner: LifecycleOwner) {
        signals.trySend(Signal.STOP)
    }

    private suspend fun onForeground() {
        try {
            profileRepository.ensureProfile()
            settingsRepository.pruneExpiredHistory()
            activityRepository.startSession()
            ticker?.cancelAndJoin()
            ticker = scope.launch {
                // Первый тик быстрый, чтобы график появился без заметной задержки.
                delay(1_000L)
                while (isActive) {
                    activityRepository.touchSession()
                    delay(TOUCH_INTERVAL_MS)
                }
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("session_start", t)
        }
    }

    private suspend fun onBackground() {
        ticker?.cancelAndJoin()
        ticker = null
        try {
            activityRepository.endSession()
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (t: Throwable) {
            log.error("session_stop", t)
        }
    }

    private companion object {
        const val TOUCH_INTERVAL_MS = 10_000L
    }
}
