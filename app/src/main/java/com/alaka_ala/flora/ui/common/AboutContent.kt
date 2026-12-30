package com.alaka_ala.flora.ui.common

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.alaka_ala.flora.R

data class AboutFeature(
    val icon: ImageVector,
    @param:StringRes val titleRes: Int,
    @param:StringRes val descriptionRes: Int,
)

val aboutFeatures = listOf(
    AboutFeature(
        icon = Icons.Outlined.Search,
        titleRes = R.string.about_feature_search_title,
        descriptionRes = R.string.about_feature_search_desc,
    ),
    AboutFeature(
        icon = Icons.Outlined.PlayCircleOutline,
        titleRes = R.string.about_feature_player_title,
        descriptionRes = R.string.about_feature_player_desc,
    ),
    AboutFeature(
        icon = Icons.Outlined.History,
        titleRes = R.string.about_feature_history_title,
        descriptionRes = R.string.about_feature_history_desc,
    ),
    AboutFeature(
        icon = Icons.Outlined.Person,
        titleRes = R.string.about_feature_profile_title,
        descriptionRes = R.string.about_feature_profile_desc,
    ),
    AboutFeature(
        icon = Icons.Outlined.Palette,
        titleRes = R.string.about_feature_appearance_title,
        descriptionRes = R.string.about_feature_appearance_desc,
    ),
)

val aboutTechnologyRes = listOf(
    R.string.about_tech_kotlin,
    R.string.about_tech_compose,
    R.string.about_tech_room,
    R.string.about_tech_media3,
)
