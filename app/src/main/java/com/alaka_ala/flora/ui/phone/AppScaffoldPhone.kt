package com.alaka_ala.flora.ui.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.ui.navigation.AppNavGraph
import com.alaka_ala.flora.ui.navigation.Screen

private const val BOTTOM_BAR_ANIM_MS = 300

@Composable
fun AppScaffoldPhone(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    repository: KinopoiskRepository
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // ⚠️ Замените имена R.drawable.* на реальные имена ваших иконок.
    //    Для закладок уже используется R.drawable.favorite (как в деталях фильма).
    val bottomItems = listOf(
        Triple(Screen.Main, "Главная", ImageVector.vectorResource(R.drawable.home_menu)),
        Triple(Screen.Search, "Поиск", ImageVector.vectorResource(R.drawable.search_menu)),
        Triple(Screen.Bookmark, "Закладки", ImageVector.vectorResource(R.drawable.favorite_menu)),
        Triple(Screen.Profile, "Профиль", ImageVector.vectorResource(R.drawable.account_menu))
    )

    // ✅ Скрываем на экране деталей фильма
    // Замени "movie" на реальный префикс из Screen.FilmInfo
    val showBottomBar = currentRoute?.startsWith("movie") != true

    // Высота навигации = контейнер + нижний системный inset
    val density = LocalDensity.current
    val systemBottomInset = with(density) {
        NavigationBarDefaults.windowInsets.getBottom(this).toDp()
    }
    val fullBottomBarHeight = 80.dp + systemBottomInset

    // ✅ Анимируем нижний отступ контента синхронно с баром
    val animatedBottomPadding by animateDpAsState(
        targetValue = if (showBottomBar) fullBottomBarHeight else 0.dp,
        animationSpec = tween(durationMillis = BOTTOM_BAR_ANIM_MS),
        label = "bottomBarPadding"
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = tween(BOTTOM_BAR_ANIM_MS)
                ) + fadeIn(tween(BOTTOM_BAR_ANIM_MS)),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = tween(BOTTOM_BAR_ANIM_MS)
                ) + fadeOut(tween(BOTTOM_BAR_ANIM_MS))
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    windowInsets = NavigationBarDefaults.windowInsets
                ) {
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
        }
    ) { padding ->
        Box(
            modifier = Modifier
                // Верхний inset — из Scaffold (status bar)
                .padding(top = padding.calculateTopPadding())
                // Нижний — анимированный вручную (синхронно с баром)
                .padding(bottom = animatedBottomPadding)
                .fillMaxSize()
        ) {
            AppNavGraph(
                navController = navController,
                mainViewModel = mainViewModel,
                repository = repository,
                isTv = false
            )
        }
    }
}