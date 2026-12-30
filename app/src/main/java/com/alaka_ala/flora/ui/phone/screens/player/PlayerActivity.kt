package com.alaka_ala.flora.ui.phone.screens.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.alaka_ala.flora.FloraApplication
import com.alaka_ala.flora.data.profile.local.progress.PlaybackProgressRepository
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.profile.playback.PlaybackResume
import com.alaka_ala.flora.ui.common.player.PlayerLaunch
import com.alaka_ala.flora.ui.viewmodel.player.PlayerViewModel
import com.alaka_ala.flora.ui.viewmodel.player.PlayerViewModelFactory
import com.alaka_ala.flora.ui.common.player.model.TypeContent
import com.alaka_ala.flora.ui.common.theme.FloraTheme
import com.alaka_ala.flora.ui.common.theme.PlayerStyleConfig
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel

/**
 * Единая Activity плеера телефона. Источник контента приходит в [EXTRA_SOURCE],
 * вся логика — в общей [PlayerViewModel]. ТВ-плеер переиспользует ту же ViewModel.
 */
@OptIn(UnstableApi::class)
class PlayerActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels()

    private var player: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var playerViewModel: PlayerViewModel? = null

    private val progressRepository by lazy {
        (application as FloraApplication).profileEnvironment.playbackProgressRepository
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val movieId = intent.getStringExtra(PlayerLaunch.EXTRA_MOVIE_ID) ?: "-1"
        val type = intent.getStringExtra(PlayerLaunch.EXTRA_TYPE) ?: TypeContent.MOVIE.name
        val source = PlayerLaunch.sourceOf(intent)
        val startTr = intent.getIntExtra(PlayerLaunch.EXTRA_START_TRANSLATION, 0)
        val startS = intent.getIntExtra(PlayerLaunch.EXTRA_START_SEASON, 0)
        val startE = intent.getIntExtra(PlayerLaunch.EXTRA_START_EPISODE, 0)
        val resume = PlayerLaunch.resumeOf(intent)
        val restoreProgress = PlayerLaunch.shouldRestoreProgress(intent)
        val title = intent.getStringExtra(PlayerLaunch.EXTRA_TITLE)
        val posterUrl = intent.getStringExtra(PlayerLaunch.EXTRA_POSTER_URL)

        setContent {
            val themeConfig by themeViewModel.config.collectAsStateWithLifecycle()
            FloraTheme(config = themeConfig) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    PlayerRoot(
                        activity = this,
                        movieId = movieId,
                        type = type,
                        source = source,
                        startTr = startTr,
                        startS = startS,
                        startE = startE,
                        resume = resume,
                        restoreProgress = restoreProgress,
                        title = title,
                        posterUrl = posterUrl,
                        playerStyle = themeConfig.playerStyle,
                    )
                }
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && player?.isPlaying == true) {
            val pip = buildPipParams() ?: return
            enterPictureInPictureMode(pip)
        }
    }

    override fun onStop() {
        playerViewModel?.saveProgress()
        super.onStop()
    }

    private fun buildPipParams(): PictureInPictureParams? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return null

        val w = playerView?.width ?: 16
        val h = playerView?.height ?: 9
        val ratio = if (w > 0 && h > 0) Rational(w, h) else Rational(16, 9)
        return PictureInPictureParams.Builder().setAspectRatio(ratio).build()
    }

    @Composable
    private fun PlayerRoot(
        activity: ComponentActivity,
        movieId: String,
        type: String,
        source: PlayerSourceId,
        startTr: Int,
        startS: Int,
        startE: Int,
        resume: PlaybackResume?,
        restoreProgress: Boolean,
        title: String?,
        posterUrl: String?,
        playerStyle: PlayerStyleConfig,
    ) {
        val context = LocalContext.current
        val vm: PlayerViewModel = viewModel(
            factory = PlayerViewModelFactory(context.applicationContext, source, progressRepository)
        )
        val state by vm.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(vm) {
            player = vm.player
            playerViewModel = vm
        }

        LaunchedEffect(movieId) {
            vm.init(
                movieId, type, startTr, startS, startE,
                resume = resume,
                restoreProgress = restoreProgress,
                title = title,
                posterUrl = posterUrl,
            )
        }

        PlayerScreen(
            state = state,
            vm = vm,
            activity = activity,
            onPlayerViewReady = { playerView = it },
            playerStyle = playerStyle,
        )
    }

    companion object {
        fun intent(
            context: Context,
            source: PlayerSourceId,
            movieId: String,
            type: String?,
            startTranslation: Int = 0,
            startSeason: Int = 0,
            startEpisode: Int = 0,
            resume: PlaybackResume? = null,
            restoreProgress: Boolean = true,
            title: String? = null,
            posterUrl: String? = null,
        ): Intent = PlayerLaunch.intent(
            context, PlayerActivity::class.java, source, movieId, type,
            startTranslation, startSeason, startEpisode,
            resume = resume,
            restoreProgress = restoreProgress,
            title = title,
            posterUrl = posterUrl,
        )
    }
}
