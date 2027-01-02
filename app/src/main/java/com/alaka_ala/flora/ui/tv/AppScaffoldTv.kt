package com.alaka_ala.flora.ui.tv

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.di.ProfileEnvironment
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.navigation.AppNavGraph
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun AppScaffoldTv(
    themeViewModel: ThemeViewModel,
    navController: NavHostController,
    mainViewModel: MainViewModel,
    repository: KinopoiskRepository,
    updateViewModel: UpdateViewModel,
    profileEnvironment: ProfileEnvironment,
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val themeConfig by themeViewModel.config.collectAsState()

    val colors = MaterialTheme.colorScheme
    val background = colors.background
    val primary = colors.primary
    val secondary = colors.secondary

    val navBackground = if (themeConfig.navSameAsBackground) {
        background
    } else {
        colors.surface
    }

    // Навигационная панель не показывается на страницах, где она мешает контенту.
    val showNavigation = currentRoute != Screen.MovieDetails.route
            && currentRoute?.startsWith("collection") != true
            && currentRoute != Screen.Settings.route
            && currentRoute != Screen.ThemeSettings.route
            && currentRoute != Screen.SourceSettings.route
            && currentRoute != Screen.PlayerStyle.route
            && currentRoute != Screen.Update.route
            && currentRoute != Screen.Privacy.route
            && currentRoute != Screen.About.route

    val navItems = listOf(
        Triple(Screen.Main, stringResource(R.string.nav_home), ImageVector.vectorResource(R.drawable.home_menu)),
        Triple(Screen.Flora, stringResource(R.string.nav_flora), ImageVector.vectorResource(R.drawable.flora_menu)),
        Triple(Screen.Search, stringResource(R.string.nav_search), ImageVector.vectorResource(R.drawable.search_menu)),
        Triple(Screen.Bookmark, stringResource(R.string.nav_bookmarks), ImageVector.vectorResource(R.drawable.favorite_menu)),
        Triple(Screen.Profile, stringResource(R.string.nav_profile), ImageVector.vectorResource(R.drawable.account_menu)),
        Triple(Screen.Settings, stringResource(R.string.nav_settings), ImageVector.vectorResource(R.drawable.settings_menu))
    )

    val focusRequesters = remember { List(navItems.size) { FocusRequester() } }
    val railShape = RoundedCornerShape(28.dp)

    LaunchedEffect(currentRoute, showNavigation) {
        // У Flora собственный стартовый фокус: витрина на обзоре или поиск
        // в каталоге. Иначе рельс перебивал бы его через 50 мс после входа.
        if (showNavigation && currentRoute != Screen.Flora.route) {
            delay(50.milliseconds)
            val index = navItems.indexOfFirst { it.first.route == currentRoute }
            if (index != -1) {
                runCatching { focusRequesters[index].requestFocus() }
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            // Мягкие цветовые засветы вместо ровной серой плоскости.
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primary.copy(alpha = 0.18f), Color.Transparent),
                        center = Offset(size.width * 0.78f, size.height * 0.03f),
                        radius = size.width * 0.62f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(secondary.copy(alpha = 0.09f), Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.96f),
                        radius = size.width * 0.56f
                    )
                )
            }
    ) {
        if (showNavigation) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(start = 16.dp, top = 18.dp, bottom = 18.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(96.dp)
                        .fillMaxHeight()
                        .shadow(
                            elevation = 22.dp,
                            shape = railShape,
                            clip = false,
                            ambientColor = primary.copy(alpha = 0.14f),
                            spotColor = Color.Black.copy(alpha = 0.35f)
                        )
                        .clip(railShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    navBackground.copy(alpha = 0.95f),
                                    navBackground.copy(alpha = 0.8f)
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = colors.outlineVariant.copy(alpha = 0.45f),
                            shape = railShape
                        )
                        .padding(horizontal = 8.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    TvBrandMark()

                    Spacer(Modifier.height(18.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        navItems.forEachIndexed { index, (screen, label, icon) ->
                            // «Настройки» остаются внизу панели, образуя утилитарную зону.
                            if (index == navItems.lastIndex) {
                                Spacer(Modifier.weight(1f))
                            }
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
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            AppNavGraph(
                navController = navController,
                mainViewModel = mainViewModel,
                themeViewModel = themeViewModel,
                repository = repository,
                updateViewModel = updateViewModel,
                isTv = true,
                profileEnvironment = profileEnvironment,
            )
        }
    }
}

@Composable
private fun TvBrandMark() {
    val colors = MaterialTheme.colorScheme

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.primary, colors.secondary)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "F",
                color = colors.onPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = "FLORA",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            maxLines = 1
        )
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
    val shape = RoundedCornerShape(18.dp)

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .focusRequester(focusRequester),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            } else {
                Color.Transparent
            },
            contentColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.78f)),
                shape = shape
            )
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(22.dp)
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
