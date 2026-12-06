package com.alaka_ala.flora

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.data.network.kinopoisk.utils.KinopoiskDatabase
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.ViewModelFactory
import com.alaka_ala.flora.ui.phone.AppScaffoldPhone
import com.alaka_ala.flora.ui.theme.FloraTheme
import com.alaka_ala.flora.ui.tv.AppScaffoldTv
import com.alaka_ala.flora.ui.utils.isAndroidTv

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Инициализация БД и Репозитория (делаем это один раз)
        val db = KinopoiskDatabase.getInstance(applicationContext)
        val repository = KinopoiskRepository(db.kinopoiskDao())
        val isTv = applicationContext.isAndroidTv()

        setContent {
            FloraTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()

                    // Создаем ViewModel на уровне Activity
                    val mainViewModel: MainViewModel = viewModel(
                        factory = ViewModelFactory(repository)
                    )

                    if (isTv) {
                        AppScaffoldTv(
                            navController = navController,
                            mainViewModel = mainViewModel,
                            repository
                        )
                    } else {
                        AppScaffoldPhone(
                            navController = navController,
                            mainViewModel = mainViewModel,
                            repository
                        )
                    }
                }
            }
        }
    }
}