package com.alaka_ala.flora.ui.phone.screens.profile

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.model.FavoriteItem
import com.alaka_ala.flora.domain.profile.model.WatchHistory
import kotlin.math.roundToInt

@Composable
fun FavoritesCarousel(
    favorites: List<FavoriteItem>,
    onOpen: (FavoriteItem) -> Unit,
    onRemove: (FavoriteItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    ProfileCollectionSection(
        title = androidx.compose.ui.res.stringResource(R.string.profile_favorites_section),
        isEmpty = favorites.isEmpty(),
        emptyText = androidx.compose.ui.res.stringResource(R.string.profile_favorites_empty),
        emptyIcon = Icons.Outlined.FavoriteBorder,
        modifier = modifier,
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(favorites, key = { "${it.filmId}|${it.type}|${it.addedAt}" }) { item ->
                FavoritePosterCard(item = item, onClick = { onOpen(item) }, onLongClick = { onRemove(item) })
            }
        }
    }
}

@Composable
fun StartedCarousel(
    items: List<WatchHistory>,
    onOpen: (WatchHistory) -> Unit,
    onResume: (WatchHistory) -> Unit,
    onClear: (WatchHistory) -> Unit,
    modifier: Modifier = Modifier,
) {
    ProfileCollectionSection(
        title = androidx.compose.ui.res.stringResource(R.string.profile_started_section),
        isEmpty = items.isEmpty(),
        emptyText = androidx.compose.ui.res.stringResource(R.string.profile_started_empty),
        emptyIcon = Icons.Outlined.PlayCircleOutline,
        modifier = modifier,
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "${it.filmId}|${it.type}" }) { item ->
                StartedCard(
                    item = item,
                    onClick = { onOpen(item) },
                    onResume = { onResume(item) },
                    onLongClick = { onClear(item) },
                )
            }
        }
    }
}

@Composable
fun CompletedCarousel(
    items: List<WatchHistory>,
    onOpen: (WatchHistory) -> Unit,
    onClear: (WatchHistory) -> Unit,
    modifier: Modifier = Modifier,
) {
    ProfileCollectionSection(
        title = androidx.compose.ui.res.stringResource(R.string.profile_completed_section),
        isEmpty = items.isEmpty(),
        emptyText = androidx.compose.ui.res.stringResource(R.string.profile_completed_empty),
        emptyIcon = Icons.Filled.CheckCircle,
        modifier = modifier,
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { "${it.filmId}|${it.type}" }) { item ->
                CompletedCard(
                    item = item,
                    onClick = { onOpen(item) },
                    onLongClick = { onClear(item) },
                )
            }
        }
    }
}

@Composable
private fun ProfileCollectionSection(
    title: String,
    isEmpty: Boolean,
    emptyText: String,
    emptyIcon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ProfileSectionTitle(
            title = title,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(12.dp))
        if (isEmpty) {
            EmptyCollectionPanel(text = emptyText, icon = emptyIcon)
        } else {
            content()
        }
    }
}

@Composable
private fun EmptyCollectionPanel(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface.copy(alpha = 0.54f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.3f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FavoritePosterCard(
    item: FavoriteItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val title = item.title.ifBlank { resources.getString(R.string.profile_film_untitled) }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(122.dp)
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
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.32f), shape),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(colors.background.copy(alpha = 0.82f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = colors.onBackground,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartedCard(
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
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .width(296.dp)
            .clip(shape)
            .background(colors.surface.copy(alpha = 0.78f))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.32f), shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = resources.getString(R.string.profile_history_clear_hint),
            )
            .padding(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = resources.getString(R.string.profile_poster_description, title),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(68.dp)
                    .height(102.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(colors.surfaceVariant),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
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
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50))
                        .semantics {
                            contentDescription = resources.getString(
                                R.string.profile_progress_description,
                                percent,
                            )
                        },
                    color = colors.primary,
                    trackColor = colors.surfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.primary,
                    contentColor = colors.onPrimary,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = resources.getString(R.string.profile_continue),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompletedCard(
    item: WatchHistory,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val title = item.title.ifBlank { resources.getString(R.string.profile_film_untitled) }
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = Modifier
            .width(108.dp)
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
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.32f), shape),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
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
                    .size(21.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = colors.onBackground,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
