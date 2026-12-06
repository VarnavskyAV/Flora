package com.alaka_ala.flora.ui.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.ui.navigation.AppNavGraph
import com.alaka_ala.flora.ui.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffoldPhone(navController: NavHostController,
                     mainViewModel: MainViewModel,
                     repository: KinopoiskRepository
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val bottomItems = listOf(
        Triple(Screen.Main, "Главная", Icons.Filled.Home),
        Triple(Screen.Search, "Поиск", Icons.Filled.Search),
        Triple(Screen.Collections, "Подборки", Icons.Filled.Star),
        Triple(Screen.Profile, "Профиль", Icons.Filled.Person)
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(text = when (currentRoute) {
                        Screen.Main.route -> "Flora"
                        Screen.Search.route -> "Поиск"
                        Screen.Collections.route -> "Подборки"
                        Screen.Profile.route -> "Профиль"
                        else -> "Flora"
                    })
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.Settings.route) }) {
                        Icon(Icons.Filled.Settings, contentDescription = "Настройки")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                bottomItems.forEach { (screen, label, icon) ->
                    NavigationBarItem(
                        selected = currentRoute == screen.route,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(Screen.Main.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { padding ->
        // Применяем padding прямо к Box, который оборачивает граф
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            AppNavGraph(
                navController = navController,
                mainViewModel = mainViewModel,
                repository,
                isTv = false
            )
        }
    }
}