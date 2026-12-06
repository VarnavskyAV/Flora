package com.alaka_ala.flora.ui.navigation

sealed class Screen(val route: String) {
    object Main : Screen("main")
    object Search : Screen("search")
    object Collections : Screen("collections")
    object Profile : Screen("profile")
    object Settings : Screen("settings")
    object MovieDetails : Screen("movie/{kinopoiskId}") {
        fun createRoute(id: Int) = "movie/$id"
    }
}