package com.alaka_ala.flora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.utils.KinopoiskDatabase
import com.alaka_ala.flora.di.ProfileEnvironment
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.main.ViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.phone.AppScaffoldPhone
import com.alaka_ala.flora.ui.common.permissions.PermissionOnboarding
import com.alaka_ala.flora.ui.common.theme.FloraTheme
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.tv.AppScaffoldTv
import com.alaka_ala.flora.ui.common.update.UpdateDialogHost
import com.alaka_ala.flora.ui.common.utils.isAndroidTv

class MainActivity : ComponentActivity() {
    private val themeViewModel: ThemeViewModel by viewModels()
    private val updateViewModel: UpdateViewModel by viewModels()
    private val profileEnvironment: ProfileEnvironment
        get() = (application as FloraApplication).profileEnvironment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Инициализация БД и Репозитория (делаем это один раз)
        val db = KinopoiskDatabase.getInstance(applicationContext)
        val repository = KinopoiskRepository(db.kinopoiskDao())
        val environment = profileEnvironment
        val progressRepository = environment.playbackProgressRepository

        val isTv = applicationContext.isAndroidTv()



        setContent {
            val config by themeViewModel.config.collectAsStateWithLifecycle()
            FloraTheme(config = config) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    // Создаем фабрику с ОБОИМИ репозиториями
                    val factory = ViewModelFactory(
                        kinopoiskRepository = repository,
                        progressRepository = progressRepository,
                    )

                    val mainViewModel: MainViewModel = viewModel(factory = factory)

                    // Проверяем обновления при каждом возвращении приложения на
                    // передний план (не чаще раза в 30 минут) и обновляем
                    // разрешение на установку APK после системных настроек.
                    LifecycleResumeEffect(updateViewModel) {
                        updateViewModel.onAppResumed()
                        onPauseOrDispose { }
                    }

                    if (isTv) {
                        AppScaffoldTv(
                            themeViewModel = themeViewModel,
                            navController = navController,
                            mainViewModel = mainViewModel,
                            repository,
                            updateViewModel = updateViewModel,
                            profileEnvironment = environment,
                        )
                    } else {
                        AppScaffoldPhone(
                            themeViewModel = themeViewModel,
                            navController = navController,
                            mainViewModel = mainViewModel,
                            repository,
                            updateViewModel = updateViewModel,
                            profileEnvironment = environment,
                        )
                    }

                    UpdateDialogHost(
                        viewModel = updateViewModel,
                        isTv = isTv,
                    )
                }

                PermissionOnboarding(
                    isTv = isTv,
                    onboardingRepository = environment.onboardingRepository,
                )
            }
        }
    }
}
