package com.alaka_ala.flora.ui.common.flora

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import java.util.Locale

/** Вкладки экрана Flora. Каталог использует те же фильтры, что и Flora API. */
internal enum class FloraTab(
    @param:StringRes val labelRes: Int,
    val filter: FloraFilmFilter?,
) {
    OVERVIEW(R.string.flora_catalog_tab_overview, null),
    ALL(R.string.flora_catalog_filter_all, FloraFilmFilter.ALL),
    MOVIE(R.string.flora_catalog_filter_movies, FloraFilmFilter.MOVIE),
    SERIES(R.string.flora_catalog_filter_series, FloraFilmFilter.SERIES),
}

internal enum class FloraActionStyle {
    PRIMARY,
    SECONDARY,
    QUIET,
}

/**
 * Единая кнопка экрана Flora: подпись + иконка или только иконка.
 * На ТВ фокус всегда виден рамкой, заливкой и лёгким увеличением.
 */
@Composable
internal fun FloraActionButton(
    label: String?,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    style: FloraActionStyle = FloraActionStyle.SECONDARY,
    isTv: Boolean = false,
    focusRequester: FocusRequester? = null,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    val height = if (isTv) 42.dp else 40.dp

    val containerTarget = when {
        focused && enabled && style != FloraActionStyle.QUIET -> colors.primary
        style == FloraActionStyle.PRIMARY -> colors.primary
        style == FloraActionStyle.QUIET -> Color.Transparent
        focused && enabled -> colors.surfaceVariant.copy(alpha = 0.62f)
        else -> colors.surface.copy(alpha = 0.62f)
    }
    val contentTarget = when {
        focused && enabled -> if (style == FloraActionStyle.QUIET) {
            colors.onBackground
        } else {
            colors.onPrimary
        }

        style == FloraActionStyle.PRIMARY -> colors.onPrimary
        style == FloraActionStyle.QUIET -> colors.primary
        else -> colors.onSurface
    }
    val borderTarget = when {
        focused && enabled -> if (style == FloraActionStyle.QUIET) {
            colors.primary
        } else {
            Color.White.copy(alpha = 0.88f)
        }

        style == FloraActionStyle.PRIMARY -> colors.primary
        style == FloraActionStyle.QUIET -> Color.Transparent
        else -> colors.outlineVariant.copy(alpha = 0.48f)
    }

    val container by animateColorAsState(containerTarget, tween(160), label = "floraActionContainer")
    val content by animateColorAsState(contentTarget, tween(160), label = "floraActionContent")
    val border by animateColorAsState(borderTarget, tween(160), label = "floraActionBorder")
    val scale by animateFloatAsState(
        targetValue = if (focused && enabled) 1.025f else 1f,
        animationSpec = tween(150),
        label = "floraActionScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (focused && enabled) 10.dp else 0.dp,
        animationSpec = tween(150),
        label = "floraActionElevation",
    )

    Row(
        modifier = modifier
            .height(height)
            .then(if (label == null) Modifier.width(height) else Modifier)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.5f
            }
            .shadow(elevation, shape, clip = false)
            .clip(shape)
            .background(container, shape)
            .border(if (focused && enabled) 2.dp else 1.dp, border, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                if (label.isNullOrBlank()) contentDescription = description
            }
            .padding(horizontal = if (label == null) 0.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(if (isTv) 18.dp else 17.dp),
            )
            if (label != null) Spacer(Modifier.width(7.dp))
        }
        if (label != null) {
            Text(
                text = label,
                color = content,
                fontSize = if (isTv) 14.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun FloraHeader(
    isTv: Boolean,
    isRefreshing: Boolean,
    isOffline: Boolean,
    showSurprise: Boolean,
    onSurprise: () -> Unit,
    onRefresh: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val surpriseLabel = stringResource(R.string.flora_catalog_surprise)
    val refreshLabel = stringResource(R.string.flora_catalog_refresh)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(if (isTv) 25.dp else 22.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.primary),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.flora_catalog_title),
                    color = colors.onBackground,
                    fontSize = if (isTv) 27.sp else 23.sp,
                    lineHeight = if (isTv) 32.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(
                    if (isOffline) R.string.flora_catalog_offline else R.string.flora_catalog_subtitle,
                ),
                color = if (isOffline) colors.tertiary else colors.onSurfaceVariant,
                fontSize = if (isTv) 12.5.sp else 12.sp,
                lineHeight = if (isTv) 16.sp else 16.sp,
                maxLines = if (isTv) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }

        Spacer(Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSurprise) {
                FloraActionButton(
                    label = if (isTv) surpriseLabel else null,
                    description = surpriseLabel,
                    icon = Icons.Outlined.Shuffle,
                    onClick = onSurprise,
                    isTv = isTv,
                    style = FloraActionStyle.SECONDARY,
                )
            }
            FloraActionButton(
                label = if (isTv) refreshLabel else null,
                description = refreshLabel,
                icon = Icons.Outlined.Refresh,
                // На ТВ не отбираем фокус у кнопки на время загрузки:
                // иначе D-pad после обновления прыгает на боковой рельс.
                onClick = { if (!isRefreshing) onRefresh() },
                enabled = if (isTv) true else !isRefreshing,
                isTv = isTv,
                style = FloraActionStyle.SECONDARY,
            )
        }
    }
}

/**
 * Верхняя навигация раздела. На ТВ перемещение между вкладками — D-pad влево/вправо,
 * выбор — центральная кнопка. На телефоне вкладки растянуты на всю ширину.
 */
@Composable
internal fun FloraTabBar(
    selectedTab: FloraTab,
    isTv: Boolean,
    onSelect: (FloraTab) -> Unit,
    selectedTabFocusRequester: FocusRequester,
    downFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val containerShape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .then(if (isTv) Modifier.wrapContentWidth() else Modifier.fillMaxWidth())
            .clip(containerShape)
            .background(colors.surface.copy(alpha = 0.56f))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.36f), containerShape)
            .padding(4.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FloraTab.entries.forEach { tab ->
            FloraTabItem(
                tab = tab,
                selected = tab == selectedTab,
                isTv = isTv,
                onClick = { onSelect(tab) },
                focusRequester = if (tab == selectedTab) selectedTabFocusRequester else null,
                downFocusRequester = downFocusRequester,
                modifier = if (isTv) Modifier.width(126.dp) else Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RowScope.FloraTabItem(
    tab: FloraTab,
    selected: Boolean,
    isTv: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester?,
    downFocusRequester: FocusRequester?,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    var focused by remember { mutableStateOf(false) }
    val indication: Indication? = if (isTv) null else LocalIndication.current

    val containerTarget = when {
        selected && focused -> colors.primary.copy(alpha = 0.30f)
        selected -> colors.primary.copy(alpha = 0.16f)
        focused -> colors.surfaceVariant.copy(alpha = 0.60f)
        else -> Color.Transparent
    }
    val contentTarget = when {
        selected -> colors.primary
        focused -> colors.onBackground
        else -> colors.onSurfaceVariant
    }
    val borderTarget = when {
        focused -> colors.primary
        selected -> colors.primary.copy(alpha = 0.35f)
        else -> Color.Transparent
    }
    val container by animateColorAsState(containerTarget, tween(160), label = "floraTabContainer")
    val content by animateColorAsState(contentTarget, tween(160), label = "floraTabContent")
    val border by animateColorAsState(borderTarget, tween(160), label = "floraTabBorder")

    Row(
        modifier = modifier
            .height(if (isTv) 38.dp else 36.dp)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .focusProperties { down = downFocusRequester ?: FocusRequester.Cancel }
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(container, shape)
            .border(if (focused) 2.dp else 1.dp, border, shape)
            .selectable(
                selected = selected,
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = indication,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(tab.labelRes),
            color = content,
            fontSize = if (isTv) 14.sp else 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Главная витрина обзора. Вся карточка — одна фокус-цель: D-pad вправо/влево
 * переключает на подборки и обратно, центральная кнопка открывает фильм.
 */
@Composable
internal fun FloraSpotlightCard(
    film: FloraCatalogFilm,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val ratingGold = LocalExtendedColors.current.ratingGold
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (isTv) 24.dp else 20.dp)

    val scale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = tween(170),
        label = "floraSpotlightScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (focused) 18.dp else 4.dp,
        animationSpec = tween(170),
        label = "floraSpotlightElevation",
    )
    val border by animateColorAsState(
        targetValue = if (focused) colors.primary else colors.outlineVariant.copy(alpha = 0.46f),
        animationSpec = tween(170),
        label = "floraSpotlightBorder",
    )
    val background = Brush.horizontalGradient(
        colors = listOf(
            colors.primary.copy(alpha = 0.28f),
            colors.surfaceVariant.copy(alpha = 0.78f),
            colors.surface.copy(alpha = 0.92f),
        ),
    )
    val title = film.title.ifBlank { stringResource(R.string.flora_catalog_untitled) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(elevation, shape, clip = false)
            .clip(shape)
            .background(background, shape)
            .border(if (focused) (if (isTv) 3.dp else 2.dp) else 1.dp, border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(if (isTv) 12.dp else 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FloraPoster(
                film = film,
                modifier = Modifier
                    .width(if (isTv) 104.dp else 88.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(if (isTv) 14.dp else 12.dp)),
            )
            Spacer(Modifier.width(if (isTv) 16.dp else 12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_choice_eyebrow),
                        color = colors.primary,
                        fontSize = if (isTv) 10.5.sp else 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.height(if (isTv) 6.dp else 4.dp))
                Text(
                    text = title,
                    color = colors.onBackground,
                    fontSize = if (isTv) 25.sp else 19.sp,
                    lineHeight = if (isTv) 30.sp else 23.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = if (isTv) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    film.rating?.let { rating ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(colors.primary.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "★",
                                color = ratingGold,
                                fontSize = if (isTv) 11.sp else 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = String.format(Locale.ROOT, "%.1f", rating),
                                color = colors.onBackground,
                                fontSize = if (isTv) 12.sp else 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = spotlightMeta(film),
                        color = colors.onSurfaceVariant,
                        fontSize = if (isTv) 13.sp else 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                film.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Spacer(Modifier.height(if (isTv) 7.dp else 5.dp))
                    Text(
                        text = description,
                        color = colors.onSurfaceVariant,
                        fontSize = if (isTv) 13.sp else 12.sp,
                        lineHeight = if (isTv) 18.sp else 16.sp,
                        maxLines = if (isTv) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(if (isTv) 9.dp else 7.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colors.primary)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.action_more),
                        color = colors.onPrimary,
                        fontSize = if (isTv) 13.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(if (isTv) 15.dp else 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun spotlightMeta(film: FloraCatalogFilm): String = buildList {
    film.year?.let { add(it.toString()) }
    add(floraTypeLabel(film.type))
    if (film.genres.isNotEmpty()) add(film.genres.take(2).joinToString(", "))
}.joinToString(" · ")

/**
 * Горизонтальная лента подборки. Вертикального вложенного скролла нет:
 * вверх/вниз переключают ленты, влево/вправо — фильмы внутри ленты.
 */
@Composable
internal fun FloraCollectionRail(
    collection: FloraCatalogCollection,
    isTv: Boolean,
    onFilmClick: (FloraCatalogFilm) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var rowFocused by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        targetValue = if (rowFocused) colors.primary else colors.onBackground,
        animationSpec = tween(160),
        label = "floraRailTitle",
    )
    val accentColor by animateColorAsState(
        targetValue = if (rowFocused) colors.primary else colors.primary.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "floraRailAccent",
    )
    val cardWidth: Dp = if (isTv) 142.dp else 116.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(if (isTv) 21.dp else 19.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = collection.title,
                color = titleColor,
                fontSize = if (isTv) 21.sp else 17.sp,
                lineHeight = if (isTv) 25.sp else 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.flora_catalog_collection_count, collection.films.size),
                color = colors.onSurfaceVariant,
                fontSize = if (isTv) 12.sp else 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        collection.description?.takeIf { it.isNotBlank() }?.let { description ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                color = colors.onSurfaceVariant,
                fontSize = if (isTv) 12.sp else 11.5.sp,
                lineHeight = if (isTv) 16.sp else 15.sp,
                maxLines = if (isTv) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Spacer(Modifier.height(if (isTv) 8.dp else 7.dp))
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { rowFocused = it.hasFocus },
            horizontalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 8.dp),
        ) {
            items(
                items = collection.films,
                key = { it.id },
                contentType = { "flora_film" },
            ) { film ->
                FloraFilmCard(
                    film = film,
                    isTv = isTv,
                    onClick = { onFilmClick(film) },
                    modifier = Modifier.width(cardWidth),
                )
            }
        }
    }
}

@Composable
internal fun FloraFilmCard(
    film: FloraCatalogFilm,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    focusUpRequester: FocusRequester? = null,
) {
    val colors = MaterialTheme.colorScheme
    val ratingGold = LocalExtendedColors.current.ratingGold
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(if (isTv) 15.dp else 13.dp)
    val scale by animateFloatAsState(
        targetValue = if (focused) (if (isTv) 1.055f else 1.03f) else 1f,
        animationSpec = tween(170),
        label = "floraPosterScale",
    )
    val elevation by animateDpAsState(
        targetValue = if (focused) 16.dp else 2.dp,
        animationSpec = tween(170),
        label = "floraPosterElevation",
    )
    val title = film.title.ifBlank { stringResource(R.string.flora_catalog_untitled) }
    val meta = buildList {
        film.year?.let { add(it.toString()) }
        film.genres.firstOrNull()?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")
    val focusBorder by animateColorAsState(
        targetValue = if (focused) colors.primary else Color.White.copy(alpha = 0.12f),
        animationSpec = tween(160),
        label = "floraPosterBorder",
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (isTv) 6.dp else 4.dp)
                .aspectRatio(2f / 3f)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .then(
                    if (focusUpRequester != null) {
                        Modifier.focusProperties { up = focusUpRequester }
                    } else {
                        Modifier
                    },
                )
                .onFocusChanged { focused = it.isFocused }
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(elevation, shape, clip = false)
                .clip(shape)
                .background(colors.surfaceVariant)
                .clickable(role = Role.Button, onClick = onClick),
        ) {
            FloraPoster(film = film, modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.48f to Color.Transparent,
                            0.74f to Color.Black.copy(alpha = 0.58f),
                            1f to Color.Black.copy(alpha = 0.94f),
                        ),
                    ),
            )

            film.rating?.let { rating ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(if (isTv) 8.dp else 6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "★",
                        color = ratingGold,
                        fontSize = if (isTv) 11.sp else 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = String.format(Locale.ROOT, "%.1f", rating),
                        color = Color.White,
                        fontSize = if (isTv) 12.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTv) 10.dp else 8.dp, vertical = if (isTv) 9.dp else 8.dp),
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = if (isTv) 14.5.sp else 13.sp,
                    lineHeight = if (isTv) 17.sp else 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = meta,
                    color = Color.White.copy(alpha = 0.74f),
                    fontSize = if (isTv) 11.5.sp else 10.5.sp,
                    lineHeight = if (isTv) 14.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .matchParentSize()
                    .border(
                        width = if (focused) (if (isTv) 3.dp else 2.dp) else 1.dp,
                        color = focusBorder,
                        shape = shape,
                    ),
            )
        }
    }
}

/** Постер с безопасной заглушкой, пока картинка грузится или отсутствует. */
@Composable
internal fun FloraPoster(
    film: FloraCatalogFilm,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val fallback = film.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "F"
    val placeholder = Brush.verticalGradient(
        colors = listOf(
            colors.primary.copy(alpha = 0.62f),
            colors.secondary.copy(alpha = 0.42f),
            colors.surfaceVariant,
        ),
    )

    Box(
        modifier = modifier.background(placeholder),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = fallback,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 34.sp,
            fontWeight = FontWeight.Black,
            maxLines = 1,
        )
        AsyncImage(
            model = film.cardPosterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Локализованная подпись типа фильма для витрины и карточки без Kinopoisk ID. */
@Composable
internal fun floraTypeLabel(type: String): String = stringResource(
    if (type.equals("series", ignoreCase = true)) {
        R.string.flora_catalog_type_series
    } else {
        R.string.flora_catalog_type_movie
    },
)

@Composable
internal fun FloraMessageCard(
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    isTv: Boolean,
    modifier: Modifier = Modifier,
    title: String? = null,
    primaryFocusRequester: FocusRequester? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (isTv) 24.dp else 20.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface.copy(alpha = 0.68f))
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.50f), shape)
            .padding(horizontal = if (isTv) 24.dp else 20.dp, vertical = if (isTv) 20.dp else 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            Text(
                text = title,
                color = colors.onBackground,
                fontSize = if (isTv) 20.sp else 18.sp,
                lineHeight = if (isTv) 25.sp else 23.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
        }
        Text(
            text = message,
            color = colors.onSurfaceVariant,
            fontSize = if (isTv) 14.sp else 13.sp,
            lineHeight = if (isTv) 19.sp else 18.sp,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(if (isTv) 16.dp else 14.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FloraActionButton(
                label = primaryLabel,
                description = primaryLabel,
                onClick = onPrimary,
                style = FloraActionStyle.PRIMARY,
                isTv = isTv,
                focusRequester = primaryFocusRequester,
            )
            if (secondaryLabel != null && onSecondary != null) {
                FloraActionButton(
                    label = secondaryLabel,
                    description = secondaryLabel,
                    onClick = onSecondary,
                    style = FloraActionStyle.SECONDARY,
                    isTv = isTv,
                )
            }
        }
    }
}

@Composable
internal fun FloraLoadingState(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    if (compact) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                color = colors.primary,
                strokeWidth = 2.2.dp,
                modifier = Modifier.size(22.dp),
            )
        }
    } else {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = colors.primary,
                    strokeWidth = 2.6.dp,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.flora_catalog_loading),
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
