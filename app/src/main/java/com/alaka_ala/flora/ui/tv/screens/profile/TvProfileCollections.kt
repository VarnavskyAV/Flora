package com.alaka_ala.flora.ui.tv.screens.profile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileUiState
import com.alaka_ala.flora.ui.phone.screens.profile.formatDuration
import kotlin.math.roundToInt

enum class TvCollectionSection {
    FAVORITES,
    STARTED,
    COMPLETED,
}

@Composable
fun TvFavoritesTab(
    state: ProfileUiState,
    section: TvCollectionSection,
    onSelectSection: (TvCollectionSection) -> Unit,
    entryFocus: androidx.compose.ui.focus.FocusRequester,
    onOpenFavorite: (FavoriteItem) -> Unit,
    onRemoveFavorite: (FavoriteItem) -> Unit,
    onOpenHistory: (WatchHistory) -> Unit,
    onResumeHistory: (WatchHistory) -> Unit,
    onClearHistory: (WatchHistory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = resources.getString(R.string.profile_favorites_title),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TvProfileChip(
                    text = resources.getString(
                        R.string.tv_profile_collection_title,
                        resources.getString(R.string.profile_favorites_section),
                        state.favorites.size,
                    ),
                    selected = section == TvCollectionSection.FAVORITES,
                    onClick = { onSelectSection(TvCollectionSection.FAVORITES) },
                    modifier = if (section == TvCollectionSection.FAVORITES) {
                        Modifier.focusRequester(entryFocus)
                    } else {
                        Modifier
                    },
                )
                TvProfileChip(
                    text = resources.getString(
                        R.string.tv_profile_collection_title,
                        resources.getString(R.string.profile_started_section),
                        state.started.size,
                    ),
                    selected = section == TvCollectionSection.STARTED,
                    onClick = { onSelectSection(TvCollectionSection.STARTED) },
                    modifier = if (section == TvCollectionSection.STARTED) {
                        Modifier.focusRequester(entryFocus)
                    } else {
                        Modifier
                    },
                )
                TvProfileChip(
                    text = resources.getString(
                        R.string.tv_profile_collection_title,
                        resources.getString(R.string.profile_completed_section),
                        state.completed.size,
                    ),
                    selected = section == TvCollectionSection.COMPLETED,
                    onClick = { onSelectSection(TvCollectionSection.COMPLETED) },
                    modifier = if (section == TvCollectionSection.COMPLETED) {
                        Modifier.focusRequester(entryFocus)
                    } else {
                        Modifier
                    },
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (section) {
                TvCollectionSection.FAVORITES -> {
                    if (state.favorites.isEmpty()) {
                        TvCollectionEmpty(
                            icon = Icons.Outlined.FavoriteBorder,
                            title = resources.getString(R.string.tv_profile_empty_favorites),
                            body = resources.getString(R.string.profile_favorites_empty),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 138.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.favorites, key = { "${it.filmId}|${it.type}" }) { item ->
                                TvFavoriteCard(
                                    item = item,
                                    onClick = { onOpenFavorite(item) },
                                    onLongClick = { onRemoveFavorite(item) },
                                )
                            }
                        }
                    }
                }

                TvCollectionSection.STARTED -> {
                    if (state.started.isEmpty()) {
                        TvCollectionEmpty(
                            icon = Icons.Outlined.PlayCircleOutline,
                            title = resources.getString(R.string.tv_profile_empty_started),
                            body = resources.getString(R.string.profile_started_empty),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.started, key = { "${it.filmId}|${it.type}" }) { item ->
                                TvStartedCard(
                                    item = item,
                                    onClick = { onOpenHistory(item) },
                                    onResume = { onResumeHistory(item) },
                                    onLongClick = { onClearHistory(item) },
                                )
                            }
                        }
                    }
                }

                TvCollectionSection.COMPLETED -> {
                    if (state.completed.isEmpty()) {
                        TvCollectionEmpty(
                            icon = Icons.Filled.CheckCircle,
                            title = resources.getString(R.string.tv_profile_empty_completed),
                            body = resources.getString(R.string.profile_completed_empty),
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 138.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            items(state.completed, key = { "${it.filmId}|${it.type}" }) { item ->
                                TvCompletedCard(
                                    item = item,
                                    onClick = { onOpenHistory(item) },
                                    onLongClick = { onClearHistory(item) },
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = resources.getString(
                if (section == TvCollectionSection.FAVORITES) R.string.tv_profile_hint_favorite
                else R.string.tv_profile_hint_history
            ),
            modifier = Modifier.padding(top = 8.dp, start = 4.dp),
            fontSize = 11.sp,
            color = colors.onSurfaceVariant.copy(alpha = 0.8f),
        )
    }
}

@Composable
private fun TvCollectionEmpty(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(27.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = body,
            fontSize = 13.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvFavoriteCard(
    item: FavoriteItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val title = item.title.ifBlank { resources.getString(R.string.profile_film_untitled) }
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        label = "tvFavoriteFocus",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onFocusChanged { focused = it.isFocused }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = resources.getString(R.string.profile_favorite_remove_hint),
                ),
        ) {
            Box {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = resources.getString(R.string.profile_poster_description, title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(shape)
                        .background(colors.surfaceVariant)
                        .border(
                            width = if (focused) 3.dp else 1.dp,
                            color = if (focused) Color.White else colors.outlineVariant.copy(alpha = 0.32f),
                            shape = shape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.background.copy(alpha = 0.82f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = title,
                color = colors.onBackground,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        TvProfileSmallButton(
            text = resources.getString(R.string.tv_profile_action_remove),
            onClick = onLongClick,
            modifier = Modifier.fillMaxWidth(),
            contentDescription = resources.getString(R.string.profile_favorite_remove_hint),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvCompletedCard(
    item: WatchHistory,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val title = item.title.ifBlank { resources.getString(R.string.profile_film_untitled) }
    val shape = RoundedCornerShape(16.dp)
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.055f else 1f,
        label = "tvCompletedFocus",
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .onFocusChanged { focused = it.isFocused }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onLongClickLabel = resources.getString(R.string.profile_history_clear_hint),
                ),
        ) {
            Box {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = resources.getString(R.string.profile_poster_description, title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f)
                        .clip(shape)
                        .background(colors.surfaceVariant)
                        .border(
                            width = if (focused) 3.dp else 1.dp,
                            color = if (focused) Color.White else colors.outlineVariant.copy(alpha = 0.32f),
                            shape = shape,
                        ),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(shape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, colors.background.copy(alpha = 0.78f))
                            )
                        ),
                )
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .size(20.dp),
                )
            }
            Spacer(Modifier.height(7.dp))
            Text(
                text = title,
                color = colors.onBackground,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(6.dp))
        TvProfileSmallButton(
            text = resources.getString(R.string.tv_profile_action_clear),
            onClick = onLongClick,
            modifier = Modifier.fillMaxWidth(),
            contentDescription = resources.getString(R.string.profile_history_clear_hint),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TvStartedCard(
    item: WatchHistory,
    onClick: () -> Unit,
    onResume: () -> Unit,
    onLongClick: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val title = item.title.ifBlank { resources.getString(R.string.profile_film_untitled) }
    val fraction = item.progressFraction.coerceIn(0f, 1f)
    val percent = (fraction * 100f).roundToInt().coerceIn(0, 100)
    val shape = RoundedCornerShape(20.dp)
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.025f else 1f,
        label = "tvStartedFocus",
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface.copy(alpha = 0.76f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            colors.outlineVariant.copy(alpha = 0.35f),
        ),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .onFocusChanged { focused = it.isFocused }
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (focused) colors.primary.copy(alpha = 0.16f) else Color.Transparent)
                    .border(
                        width = if (focused) 2.dp else 1.dp,
                        color = if (focused) Color.White.copy(alpha = 0.88f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp),
                    )
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = onLongClick,
                        onLongClickLabel = resources.getString(R.string.profile_history_clear_hint),
                    )
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AsyncImage(
                    model = item.posterUrl,
                    contentDescription = resources.getString(R.string.profile_poster_description, title),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(58.dp)
                        .height(86.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surfaceVariant),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = colors.onSurface,
                        fontSize = 15.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(7.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = resources.getString(R.string.profile_progress_percent, percent),
                            color = colors.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatDuration(resources, item.progressSeconds),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colors.surfaceVariant)
                            .semantics {
                                contentDescription = resources.getString(
                                    R.string.profile_progress_description,
                                    percent,
                                )
                            },
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .background(colors.primary),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TvProfileButton(
                    text = resources.getString(R.string.profile_continue),
                    onClick = onResume,
                    modifier = Modifier.weight(1f),
                    icon = Icons.Filled.PlayArrow,
                )
                TvProfileButton(
                    text = resources.getString(R.string.tv_profile_action_clear),
                    onClick = onLongClick,
                    modifier = Modifier.width(118.dp),
                    primary = false,
                )
            }
        }
    }
}
