package com.alaka_ala.flora.ui.navigation


sealed class Screen(val route: String) {
    object Main : Screen("main")
    object Flora : Screen("flora")
    object Search : Screen("search")
    object Bookmark : Screen("bookmark")
    object Profile : Screen("profile")
    object ProfileMore : Screen("profile_more")
    object Privacy : Screen("privacy")
    object Settings : Screen("settings")
    object SourceSettings : Screen("settings_source")
    object SyncSettings : Screen("settings_sync")
    object MovieDetails : Screen("movie/{kinopoiskId}") {
        fun createRoute(id: Int) = "movie/$id"
    }
    object CollectionMovies : Screen("collection/{title}/{key}") {
        fun createRoute(key: String, title: String): String {
            // Кодируем title, чтобы пробелы не ломали навигацию
            val encodedTitle = java.net.URLEncoder.encode(title, "UTF-8")
            return "collection/$encodedTitle/$key"
        }
    }
    object ThemeSettings : Screen("theme_settings")
    object PlayerStyle : Screen("player_style")
    object About : Screen("about")
    object Update : Screen("update")
}
