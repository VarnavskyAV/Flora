package com.alaka_ala.flora.ui.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.di.ProfileEnvironment
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.navigation.AppNavGraph
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import kotlinx.coroutines.launch

private const val BOTTOM_BAR_ANIM_MS = 200

@Composable
fun AppScaffoldPhone(
    themeViewModel: ThemeViewModel,
    navController: NavHostController,
    mainViewModel: MainViewModel,
    repository: KinopoiskRepository,
    updateViewModel: UpdateViewModel,
    profileEnvironment: ProfileEnvironment,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        Box(
            modifier = Modifier
                .padding(top = padding.calculateTopPadding())
                .fillMaxSize()
        ) {
            AppNavGraph(
                navController = navController,
                mainViewModel = mainViewModel,
                themeViewModel = themeViewModel,
                repository = repository,
                updateViewModel = updateViewModel,
                isTv = false,
                profileEnvironment = profileEnvironment,
            )

            BottomBarHost(
                navController = navController,
                themeViewModel = themeViewModel
            )
        }
    }
}

@Composable
private fun BottomBarHost(
    navController: NavHostController,
    themeViewModel: ThemeViewModel
) {
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val themeConfig by themeViewModel.config.collectAsState()

    val navBackground = if (themeConfig.navSameAsBackground) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surface
    }

    val homeIcon = ImageVector.vectorResource(R.drawable.home_menu)
    val searchIcon = ImageVector.vectorResource(R.drawable.search_menu)
    val bookmarkIcon = ImageVector.vectorResource(R.drawable.favorite_menu)
    val profileIcon = ImageVector.vectorResource(R.drawable.account_menu)
    val floraIcon = ImageVector.vectorResource(R.drawable.flora_menu)

    val bottomItems = listOf(
        Triple(Screen.Main, stringResource(R.string.nav_home), homeIcon),
        Triple(Screen.Flora, stringResource(R.string.nav_flora), floraIcon),
        Triple(Screen.Search, stringResource(R.string.nav_search), searchIcon),
        Triple(Screen.Bookmark, stringResource(R.string.nav_bookmarks), bookmarkIcon),
        Triple(Screen.Profile, stringResource(R.string.nav_profile), profileIcon)
    )

    val showBottomBar = currentRoute?.startsWith("movie") != true
            && currentRoute?.startsWith("collection") != true
            && currentRoute != Screen.ThemeSettings.route
            && currentRoute != Screen.PlayerStyle.route
            && currentRoute != Screen.About.route
            && currentRoute != Screen.Settings.route
            && currentRoute != Screen.ProfileMore.route
            && currentRoute != Screen.Privacy.route
            && currentRoute != Screen.Update.route

    val density = LocalDensity.current
    val systemBottomInset = with(density) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = systemBottomInset + 12.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        AnimatedVisibility(
            visible = showBottomBar,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            ) + fadeIn(tween(BOTTOM_BAR_ANIM_MS)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(BOTTOM_BAR_ANIM_MS)
            ) + fadeOut(tween(BOTTOM_BAR_ANIM_MS))
        ) {
            FloatingBottomBar(
                items = bottomItems,
                currentRoute = currentRoute,
                navBackground = navBackground,
                onSelect = { screen ->
                    if (currentRoute != screen.route) {
                        scope.launch {
                            withFrameNanos { }
                            navController.navigate(screen.route) {
                                popUpTo(Screen.Main.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            )
        }
    }
}

@Composable
private fun FloatingBottomBar(
    items: List<Triple<Screen, String, ImageVector>>,
    currentRoute: String?,
    navBackground: Color,
    onSelect: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant

    val selectedIndex = items.indexOfFirst {
        it.first.route == currentRoute
    }.coerceAtLeast(0)

    Box(
        modifier = modifier
            .height(76.dp)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = primary.copy(alpha = 0.10f),
                spotColor = Color.Black.copy(alpha = 0.12f)
            )
            .clip(RoundedCornerShape(28.dp))
            .background(navBackground.copy(alpha = 0.94f))
            .border(
                width = 0.8.dp,
                color = outline.copy(alpha = 0.35f),
                shape = RoundedCornerShape(28.dp)
            )
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val itemWidth = maxWidth / items.size

            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex + 4.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "indicatorOffset"
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth - 8.dp)
                    .height(56.dp)
                    .align(Alignment.CenterStart)
                    .clip(RoundedCornerShape(20.dp))
                    .background(primary.copy(alpha = 0.12f))
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, (screen, label, icon) ->
                    val selected = index == selectedIndex

                    BottomBarButton(
                        modifier = Modifier.weight(1f),
                        selected = selected,
                        label = label,
                        icon = icon,
                        onClick = { onSelect(screen) },
                        selectedColor = primary,
                        unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarButton(
    modifier: Modifier = Modifier,
    selected: Boolean,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    selectedColor: Color,
    unselectedColor: Color
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "buttonScale"
    )

    val iconColor by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = tween(220),
        label = "iconColor"
    )

    val labelColor by animateColorAsState(
        targetValue = if (selected) selectedColor else unselectedColor,
        animationSpec = tween(220),
        label = "labelColor"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconColor,
            modifier = Modifier.size(22.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = label,
            color = labelColor,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}
