package com.alaka_ala.flora.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.alaka_ala.flora.data.network.kinopoisk.KinopoiskRepository
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.ViewModelFactory
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModel
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModelFactory
import com.alaka_ala.flora.ui.phone.screens.MainScreen
import com.alaka_ala.flora.ui.phone.screens.MovieDetailsScreen
import com.alaka_ala.flora.ui.phone.screens.SearchScreen
import com.alaka_ala.flora.ui.tv.screens.TvMainScreen
import com.alaka_ala.flora.ui.tv.screens.main.TvMovieDetailsScreen
import com.alaka_ala.flora.ui.tv.screens.search.TvSearchScreen

@Composable
fun AppNavGraph(
    navController: NavHostController,
    mainViewModel: MainViewModel,
    repository: KinopoiskRepository,
    isTv: Boolean
) {
    NavHost(navController = navController, startDestination = Screen.Main.route) {

        composable(Screen.Main.route) {
            if (isTv) {
                TvMainScreen(navController, mainViewModel)
            } else {
                MainScreen(navController, mainViewModel)
            }
        }

        composable(Screen.Search.route) {
            val searchViewModel: SearchViewModel = viewModel(
                factory = SearchViewModelFactory(repository)
            )
            if (isTv) {
                TvSearchScreen(navController = navController, viewModel = searchViewModel)
            } else {
                SearchScreen(navController = navController, viewModel = searchViewModel)
            }
        }

        composable(Screen.Collections.route) { Text("Подборки (в разработке)") }
        composable(Screen.Profile.route) { Text("Профиль (в разработке)") }
        composable(Screen.Settings.route) { Text("Настройки (в разработке)") }

        composable(
            route = Screen.MovieDetails.route,
            arguments = listOf(navArgument("kinopoiskId") { type = NavType.IntType })
        ) { backStackEntry ->
            val kinopoiskId = backStackEntry.arguments?.getInt("kinopoiskId") ?: 0
            val detailsViewModel: MovieDetailsViewModel = viewModel(
                factory = ViewModelFactory(repository, kinopoiskId)
            )
            if (isTv) {
                TvMovieDetailsScreen(viewModel = detailsViewModel, navController = navController)
            } else {
                MovieDetailsScreen(viewModel = detailsViewModel, navController = navController)
            }
        }
    }
}