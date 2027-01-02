package com.alaka_ala.flora.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.catalog.FloraCatalogRepository
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.di.ProfileEnvironment
import com.alaka_ala.flora.ui.viewmodel.profile.BookmarksViewModel
import com.alaka_ala.flora.ui.viewmodel.profile.BookmarksViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.collections.CollectionMoviesViewModel
import com.alaka_ala.flora.ui.viewmodel.collections.CollectionMoviesViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.details.MovieDetailsViewModel
import com.alaka_ala.flora.ui.viewmodel.details.MovieDetailsViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.profile.ProfileViewModel
import com.alaka_ala.flora.ui.viewmodel.profile.ProfileViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.search.SearchViewModel
import com.alaka_ala.flora.ui.viewmodel.search.SearchViewModelFactory
import com.alaka_ala.flora.ui.viewmodel.update.UpdateViewModel
import com.alaka_ala.flora.ui.viewmodel.flora.FloraCatalogViewModel
import com.alaka_ala.flora.ui.viewmodel.flora.FloraCatalogViewModelFactory
import com.alaka_ala.flora.ui.phone.screens.main.MainScreen
import com.alaka_ala.flora.ui.common.flora.FloraCatalogScreen
import com.alaka_ala.flora.ui.phone.screens.about.AboutScreen
import com.alaka_ala.flora.ui.phone.screens.profile.bookmark.MovieBookmarkScreen
import com.alaka_ala.flora.ui.phone.screens.collections.CollectionMoviesScreen
import com.alaka_ala.flora.ui.phone.screens.details.MovieDetailsScreen
import com.alaka_ala.flora.ui.phone.screens.playerstyle.PhonePlayerStyleScreen
import com.alaka_ala.flora.ui.phone.screens.profile.ProfileScreen
import com.alaka_ala.flora.ui.phone.screens.profile.PrivacyScreen
import com.alaka_ala.flora.ui.phone.screens.search.SearchScreen
import com.alaka_ala.flora.ui.phone.screens.settings.PhoneSettingsScreen
import com.alaka_ala.flora.ui.phone.screens.profile.menu.ThemeSettingsScreen
import com.alaka_ala.flora.ui.phone.screens.update.UpdateScreen
import com.alaka_ala.flora.ui.viewmodel.theme.ThemeViewModel
import com.alaka_ala.flora.ui.tv.screens.main.TvMainScreen
import com.alaka_ala.flora.ui.tv.screens.profile.bookmark.TvMovieBookmarkScreen
import com.alaka_ala.flora.ui.tv.screens.collections.TvCollectionMoviesScreen
import com.alaka_ala.flora.ui.tv.screens.details.TvMovieDetailsScreen
import com.alaka_ala.flora.ui.tv.screens.about.TvAboutScreen
import com.alaka_ala.flora.ui.tv.screens.search.TvSearchScreen
import com.alaka_ala.flora.ui.tv.screens.playerstyle.TvPlayerStyleScreen
import com.alaka_ala.flora.ui.tv.screens.profile.TvPrivacyScreen
import com.alaka_ala.flora.ui.tv.screens.profile.TvProfileScreen
import com.alaka_ala.flora.ui.tv.screens.settings.TvAppearanceScreen
import com.alaka_ala.flora.ui.tv.screens.settings.TvSettingsScreen
import com.alaka_ala.flora.ui.tv.screens.settings.TvSourceSettingsScreen
import com.alaka_ala.flora.ui.tv.screens.settings.TvSyncSettingsScreen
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
    val appContext = LocalContext.current.applicationContext
    val floraCatalogRepository = remember(appContext) {
        FloraCatalogRepository.create(appContext)
    }
    
    NavHost(navController = navController, startDestination = Screen.Main.route) {

        // ====== MAIN ======
        composable(Screen.Main.route) {
            if (isTv) {
                TvMainScreen(navController, mainViewModel)
            } else {
                MainScreen(navController, mainViewModel)
            }
        }

        // ===== ДОПОЛНИТЕЛЬНЫЙ КАТАЛОГ FLORA =====
        composable(Screen.Flora.route) {
            val floraViewModel: FloraCatalogViewModel = viewModel(
                factory = FloraCatalogViewModelFactory(floraCatalogRepository)
            )
            FloraCatalogScreen(
                navController = navController,
                viewModel = floraViewModel,
                isTv = isTv,
            )
        }

        // ===== ПОИСК =====
        composable(Screen.Search.route) {
            val searchViewModel: SearchViewModel = viewModel(
                factory = SearchViewModelFactory(
                    repository = repository,
                    historyRepository = profileEnvironment.searchHistoryRepository,
                )
            )
            if (isTv) {
                TvSearchScreen(navController = navController, viewModel = searchViewModel)
            } else {
                SearchScreen(navController = navController, viewModel = searchViewModel)
            }
        }

        // ===== ЗАКЛАДКИ =====
        composable(Screen.Bookmark.route) {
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
                    accountController = profileEnvironment.accountController,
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
            if (isTv) {
                TvAppearanceScreen(
                    viewModel = themeViewModel,
                    onBack = { navController.popBackStack() },
                    onOpenUpdates = { navController.navigate(Screen.Update.route) },
                    onOpenPlayerStyle = { navController.navigate(Screen.PlayerStyle.route) },
                )
            } else {
                ThemeSettingsScreen(
                    navController = navController,
                    viewModel = themeViewModel,
                )
            }
        }

        composable(Screen.Settings.route) {
            if (isTv) {
                TvSettingsScreen(
                    viewModel = themeViewModel,
                    onOpenAppearance = { navController.navigate(Screen.ThemeSettings.route) },
                    onOpenPlayerStyle = { navController.navigate(Screen.PlayerStyle.route) },
                    onOpenSource = { navController.navigate(Screen.SourceSettings.route) },
                    onOpenSync = { navController.navigate(Screen.SyncSettings.route) },
                    onOpenUpdates = { navController.navigate(Screen.Update.route) },
                    onOpenAbout = { navController.navigate(Screen.About.route) },
                    onBack = { navController.popBackStack() }
                )
            } else {
                PhoneSettingsScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(Screen.SourceSettings.route) {
            if (isTv) {
                TvSourceSettingsScreen(onBack = { navController.popBackStack() })
            } else {
                PhoneSettingsScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(Screen.SyncSettings.route) {
            if (isTv) {
                TvSyncSettingsScreen(onBack = { navController.popBackStack() })
            } else {
                PhoneSettingsScreen(onBack = { navController.popBackStack() })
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

        composable(Screen.ProfileMore.route) {
            Text(stringResource(R.string.profile_more_placeholder))
        }

    }
}
