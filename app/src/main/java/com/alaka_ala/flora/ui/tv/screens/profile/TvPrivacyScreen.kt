package com.alaka_ala.flora.ui.tv.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R

/**
 * Полноэкранное объяснение приватности для ТВ. Карточки не выполняют действий,
 * но получают фокус: так пульт может прокручивать длинный список и озвучивать
 * каждый раздел.
 */
@Composable
fun TvPrivacyScreen(onBack: () -> Unit) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val backFocus = remember { FocusRequester() }
    val sections = listOf(
        R.string.privacy_profile_title to R.string.privacy_profile_body,
        R.string.privacy_favorites_title to R.string.privacy_favorites_body,
        R.string.privacy_history_title to R.string.privacy_history_body,
        R.string.privacy_sessions_title to R.string.privacy_sessions_body,
        R.string.privacy_events_title to R.string.privacy_events_body,
        R.string.privacy_settings_title to R.string.privacy_settings_body,
        R.string.privacy_search_title to R.string.privacy_search_body,
        R.string.privacy_theme_title to R.string.privacy_theme_body,
        R.string.privacy_export_title to R.string.privacy_export_body,
        R.string.privacy_control_title to R.string.privacy_control_body,
        R.string.privacy_flora_account_title to R.string.privacy_flora_account_body,
    )
    val cards = sections.map { (title, body) ->
        resources.getString(title) to resources.getString(body)
    }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        runCatching { backFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.16f),
                            colors.secondary.copy(alpha = 0.05f),
                            Color.Transparent,
                        )
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 28.dp, top = 15.dp, end = 32.dp, bottom = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvProfileButton(
                    text = resources.getString(R.string.profile_back),
                    onClick = onBack,
                    modifier = Modifier.focusRequester(backFocus),
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    primary = false,
                )
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = resources.getString(R.string.privacy_title),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 30.sp,
                        ),
                        color = colors.onBackground,
                    )
                    Text(
                        text = resources.getString(R.string.privacy_intro),
                        modifier = Modifier.padding(top = 4.dp),
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp).size(24.dp),
                )
            }

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(cards, key = { it.first }) { (title, body) ->
                    TvPrivacyCard(title = title, body = body)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = resources.getString(R.string.privacy_footer),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TvPrivacyCard(
    title: String,
    body: String,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) Color.White.copy(alpha = 0.86f)
                else colors.outlineVariant.copy(alpha = 0.32f),
                shape = shape,
            ),
        shape = shape,
        color = if (focused) colors.surfaceVariant.copy(alpha = 0.85f)
        else colors.surface.copy(alpha = 0.68f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(
                text = title,
                fontSize = 15.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = body,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
