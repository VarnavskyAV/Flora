package com.alaka_ala.flora.ui.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.IconButtonDefaults
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.ui.navigation.AppNavGraph
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.ThemeViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AppScaffoldTv(
    themeViewModel: ThemeViewModel,
    navController: NavHostController,
    mainViewModel: MainViewModel,
    repository: KinopoiskRepository
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val themeConfig by themeViewModel.config.collectAsState()

    val navBackground = if (themeConfig.navSameAsBackground) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surface
    }

    // ✅ Скрываем на деталях и коллекциях
    val showNavigation = currentRoute != Screen.MovieDetails.route
            && currentRoute?.startsWith("collection") != true
            && currentRoute != Screen.Settings.route

    val navItems = listOf(
        Triple(Screen.Main, "Главная", ImageVector.vectorResource(R.drawable.home_menu)),
        Triple(Screen.Search, "Поиск", ImageVector.vectorResource(R.drawable.search_menu)),
        Triple(Screen.Bookmark, "Закладки", ImageVector.vectorResource(R.drawable.favorite_menu)),
        Triple(Screen.Settings, "Настройки", ImageVector.vectorResource(R.drawable.settings_menu))
    )

    val focusRequesters = remember { navItems.map { FocusRequester() } }

    LaunchedEffect(currentRoute, showNavigation) {
        if (showNavigation) {
            delay(50.milliseconds)
            val index = navItems.indexOfFirst { it.first.route == currentRoute }
            if (index != -1) {
                focusRequesters[index].requestFocus()
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showNavigation) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(80.dp)
                    .background(navBackground)
                    .padding(vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                navItems.forEachIndexed { index, (screen, label, icon) ->
                    TvNavItem(
                        icon = icon,
                        label = label,
                        isSelected = currentRoute == screen.route,
                        onClick = {
                            if (currentRoute != screen.route) {
                                navController.navigate(screen.route) {
                                    popUpTo(Screen.Main.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        },
                        focusRequester = focusRequesters[index]
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AppNavGraph(
                navController = navController,
                mainViewModel = mainViewModel,
                themeViewModel = themeViewModel,
                repository = repository,
                isTv = true
            )
        }
    }
}

@Composable
fun TvNavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester
) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.1f else 1f,
        animationSpec = tween(150),
        label = "navScale"
    )

    Box(
        modifier = Modifier
            .size(56.dp),
        contentAlignment = Alignment.Center
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(48.dp)
                .scale(scale)
                .focusRequester(focusRequester)
                .onFocusChanged { isFocused = it.isFocused },
            colors = IconButtonDefaults.colors(
                // Обычное состояние
                // - выбранный: primary-фон + primary-иконка
                // - невыбранный: прозрачный фон + onSurfaceVariant-иконка
                containerColor = when {
                    isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    else -> Color.Transparent
                },
                contentColor = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                // Состояние фокуса — всегда primary-акцент, чтобы фокус был заметен
                // независимо от того, выбран элемент или нет
                focusedContainerColor = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                },
                focusedContentColor = MaterialTheme.colorScheme.onPrimary
            )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}