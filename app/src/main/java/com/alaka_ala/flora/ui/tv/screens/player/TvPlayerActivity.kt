package com.alaka_ala.flora.ui.tv.screens.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.ui.player.PlayerLaunch
import com.alaka_ala.flora.ui.player.PlayerViewModel
import com.alaka_ala.flora.ui.player.PlayerViewModelFactory
import com.alaka_ala.flora.ui.player.model.TypeContent
import com.alaka_ala.flora.ui.theme.FloraTheme
import com.alaka_ala.flora.ui.theme.ThemeViewModel

/**
 * Плеер для ТВ. Вся логика данных и воспроизведения — в общей [PlayerViewModel],
 * здесь только окно и экранный UI под пульт ([TvPlayerScreen]).
 */
@OptIn(UnstableApi::class)
class TvPlayerActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

        setContent {
            val themeConfig by themeViewModel.config.collectAsStateWithLifecycle()
            FloraTheme(config = themeConfig) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
                    TvPlayerRoot(
                        activity = this,
                        movieId = movieId,
                        type = type,
                        source = source,
                        startTr = startTr,
                        startS = startS,
                        startE = startE,
                    )
                }
            }
        }
    }

    @Composable
    private fun TvPlayerRoot(
        activity: ComponentActivity,
        movieId: String,
        type: String,
        source: PlayerSourceId,
        startTr: Int,
        startS: Int,
        startE: Int,
    ) {
        val context = LocalContext.current
        val vm: PlayerViewModel = viewModel(
            factory = PlayerViewModelFactory(context.applicationContext, source)
        )
        val state by vm.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(movieId) {
            vm.init(movieId, type, startTr, startS, startE)
        }

        TvPlayerScreen(state = state, vm = vm, activity = activity)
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
        ): Intent = PlayerLaunch.intent(
            context, TvPlayerActivity::class.java, source, movieId, type,
            startTranslation, startSeason, startEpisode,
        )
    }
}
