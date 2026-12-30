package com.alaka_ala.flora.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.alaka_ala.flora.data.local.preferences.SearchHistoryPrefs
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.di.ProfileEnvironment
import com.alaka_ala.flora.domain.viewmodels.bookmark.BookmarksViewModel
import com.alaka_ala.flora.domain.viewmodels.bookmark.BookmarksViewModelFactory
import com.alaka_ala.flora.domain.viewmodels.collections.CollectionMoviesViewModel
import com.alaka_ala.flora.domain.viewmodels.collections.CollectionMoviesViewModelFactory
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModelFactory
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileViewModel
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileViewModelFactory
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModel
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModelFactory
import com.alaka_ala.flora.domain.update.UpdateViewModel
import com.alaka_ala.flora.ui.phone.screens.main.MainScreen
import com.alaka_ala.flora.ui.phone.screens.about.AboutScreen
import com.alaka_ala.flora.ui.phone.screens.bookmark.MovieBookmarkScreen
import com.alaka_ala.flora.ui.phone.screens.collections.CollectionMoviesScreen
import com.alaka_ala.flora.ui.phone.screens.details.MovieDetailsScreen
import com.alaka_ala.flora.ui.phone.screens.playerstyle.PhonePlayerStyleScreen
import com.alaka_ala.flora.ui.phone.screens.profile.ProfileScreen
import com.alaka_ala.flora.ui.phone.screens.profile.PrivacyScreen
import com.alaka_ala.flora.ui.phone.screens.search.SearchScreen
import com.alaka_ala.flora.ui.phone.screens.theme.ThemeSettingsScreen
import com.alaka_ala.flora.ui.phone.screens.update.UpdateScreen
import com.alaka_ala.flora.ui.theme.ThemeViewModel
import com.alaka_ala.flora.ui.tv.screens.main.TvMainScreen
import com.alaka_ala.flora.ui.tv.screens.bookmark.TvMovieBookmarkScreen
import com.alaka_ala.flora.ui.tv.screens.collections.TvCollectionMoviesScreen
import com.alaka_ala.flora.ui.tv.screens.main.TvMovieDetailsScreen
import com.alaka_ala.flora.ui.tv.screens.about.TvAboutScreen
import com.alaka_ala.flora.ui.tv.screens.search.TvSearchScreen
import com.alaka_ala.flora.ui.tv.screens.playerstyle.TvPlayerStyleScreen
import com.alaka_ala.flora.ui.tv.screens.profile.TvPrivacyScreen
import com.alaka_ala.flora.ui.tv.screens.profile.TvProfileScreen
import com.alaka_ala.flora.ui.tv.screens.settings.TvSettingsScreen
import com.alaka_ala.flora.ui.tv.screens.update.TvUpdateScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    themeViewModel: ThemeViewModel,
    repository: KinopoiskRepository,
    updateViewModel: UpdateViewModel,
    isTv: Boolean,
    profileEnvironment: ProfileEnvironment,
){
    NavHost(navController = navController, startDestination = Screen.Main.route) {

        // ====== MAIN ======
        composable(Screen.Main.route) {
            if (isTv) {
                TvMainScreen(navController, mainViewModel)
            } else {
                MainScreen(navController, mainViewModel)
            }
        }

        // ===== ПОИСК =====
        composable(Screen.Search.route) {
            val context = LocalContext.current
            val searchHistoryPrefs = remember(context) {
                SearchHistoryPrefs(context.applicationContext)
            }
            val searchViewModel: SearchViewModel = viewModel(
                factory = SearchViewModelFactory(repository, searchHistoryPrefs)
            )
            if (isTv) {
                TvSearchScreen(navController = navController, viewModel = searchViewModel)
            } else {
                SearchScreen(navController = navController, viewModel = searchViewModel)
            }
        }

        // ===== ЗАКЛАДКИ =====
        composable(Screen.Bookmark.route) {
            val context = LocalContext.current
            val bookmarksViewModel: BookmarksViewModel = viewModel(
                factory = BookmarksViewModelFactory(profileEnvironment.favoritesRepository)
            )
            if (isTv) {
                TvMovieBookmarkScreen(
                    viewModel = bookmarksViewModel,
                    navController = navController
                )
            } else {
                MovieBookmarkScreen(
                    viewModel = bookmarksViewModel,
                    navController = navController
                )
            }
        }

        // ===== ДЕТАЛИ ФИЛЬМА =====
        composable(
            route = Screen.MovieDetails.route,
            arguments = listOf(navArgument("kinopoiskId") { type = NavType.IntType })
        ) { backStackEntry ->
            val kinopoiskId = backStackEntry.arguments?.getInt("kinopoiskId") ?: 0

            val context = LocalContext.current
            val viewModel: MovieDetailsViewModel = viewModel(
                factory = MovieDetailsViewModelFactory(
                    repository = repository,
                    favoritesRepository = profileEnvironment.favoritesRepository,
                    progressRepository = profileEnvironment.playbackProgressRepository,
                    activityRepository = profileEnvironment.activityRepository,
                    movieId = kinopoiskId,
                )
            )
            if (isTv) {
                TvMovieDetailsScreen(viewModel = viewModel, navController = navController)
            } else {
                MovieDetailsScreen(viewModel = viewModel, navController = navController)
            }
        }

        // ===== КОЛЛЕКЦИИ
        composable(
            route = "collection/{title}/{key}",
            arguments = listOf(
                navArgument("title") { type = NavType.StringType },
                navArgument("key") { type = NavType.StringType }
            )
        ) { entry ->
            val title = java.net.URLDecoder.decode(
                entry.arguments?.getString("title").orEmpty(), "UTF-8"
            )
            val key = entry.arguments?.getString("key").orEmpty()
            val vm: CollectionMoviesViewModel = viewModel(factory = CollectionMoviesViewModelFactory(repository))
            if (isTv) TvCollectionMoviesScreen(navController, vm, key = key, title = title)
            else CollectionMoviesScreen(navController, vm, key = key, title = title)
        }

        // ===== ПРОФИЛЬ И СОПУТСТВУЮЩИЕ РАЗДЕЛЫ =====

        composable(Screen.Profile.route) {
            val profileViewModel: ProfileViewModel = viewModel(
                factory = ProfileViewModelFactory(
                    profileRepository = profileEnvironment.profileRepository,
                    favoritesRepository = profileEnvironment.favoritesRepository,
                    historyRepository = profileEnvironment.historyRepository,
                    activityRepository = profileEnvironment.activityRepository,
                    settingsRepository = profileEnvironment.settingsRepository,
                    playbackProgressRepository = profileEnvironment.playbackProgressRepository,
                    backupLanManager = profileEnvironment.backupLanManager,
                )
            )
            if (isTv) {
                TvProfileScreen(navController = navController, viewModel = profileViewModel)
            } else {
                ProfileScreen(navController = navController, viewModel = profileViewModel)
            }
        }

        composable(Screen.Privacy.route) {
            if (isTv) {
                TvPrivacyScreen(onBack = { navController.popBackStack() })
            } else {
                PrivacyScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(Screen.ThemeSettings.route) {
            ThemeSettingsScreen(
                navController = navController,
                viewModel = themeViewModel,
            )
        }

        composable(Screen.Settings.route) {
            if (isTv) {
                TvSettingsScreen(
                    viewModel = themeViewModel,
                    onOpenUpdates = { navController.navigate(Screen.Update.route) },
                    onOpenPlayerStyle = { navController.navigate(Screen.PlayerStyle.route) },
                    onBack = { navController.popBackStack() }
                )
            } else {
                Text("Настройки (в разработке)")
            }
        }

        // ===== ОФОРМЛЕНИЕ ПЛЕЕРА =====
        composable(Screen.PlayerStyle.route) {
            if (isTv) {
                TvPlayerStyleScreen(
                    viewModel = themeViewModel,
                    onBack = { navController.popBackStack() },
                )
            } else {
                PhonePlayerStyleScreen(
                    viewModel = themeViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        // ===== ОБНОВЛЕНИЯ =====
        composable(Screen.Update.route) {
            if (isTv) {
                TvUpdateScreen(
                    viewModel = updateViewModel,
                    onBack = { navController.popBackStack() },
                )
            } else {
                UpdateScreen(
                    viewModel = updateViewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }

        composable(Screen.About.route) {
            if (isTv) {
                TvAboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenUpdates = { navController.navigate(Screen.Update.route) },
                )
            } else {
                AboutScreen(
                    onBack = { navController.popBackStack() },
                    onOpenUpdates = { navController.navigate(Screen.Update.route) },
                )
            }
        }

        composable(Screen.ProfileMore.route) { Text("Расширенный профиль Ещё (в разработке)") }

    }
}
