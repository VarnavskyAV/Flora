package com.alaka_ala.flora.ui.navigation

sealed class Screen(val route: String) {
    object Main : Screen("main")
    object Search : Screen("search")
    object Bookmark : Screen("bookmark")
    object Profile : Screen("profile")
    object Settings : Screen("settings")
    object Images : Screen("images/{kinopoiskId}") {
        fun createRoute(kinopoiskId: Int) = "images/$kinopoiskId"
    }
    object MovieDetails : Screen("movie/{kinopoiskId}") {
        fun createRoute(id: Int) = "movie/$id"
    }
}