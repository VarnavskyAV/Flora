package com.alaka_ala.flora.ui.tv.screens.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.ui.viewmodel.main.HomeSection
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.main.UiState
import com.alaka_ala.flora.ui.common.homeGreeting
import com.alaka_ala.flora.ui.common.movieMetaLine
import com.alaka_ala.flora.ui.common.resumeLabel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import com.alaka_ala.flora.ui.tv.screens.player.TvPlayerActivity

@Composable
fun TvMainScreen(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val state by viewModel.sections.collectAsState()
    val recentProgress by viewModel.recentProgress.collectAsState()
    val context = LocalContext.current
    val resources = LocalResources.current

    when (val s = state) {
        is UiState.Loading -> TvHomeLoading()

        is UiState.Error -> TvHomeError(
            message = stringResource(s.messageRes),
            onRetry = { viewModel.loadHomeData(true) }
        )

        is UiState.Success -> {
            val featured = s.data.firstOrNull()?.movies?.firstOrNull()
            val greeting = homeGreeting()
            val continueProgress = recentProgress.firstOrNull()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 44.dp,
                    top = 18.dp,
                    bottom = 44.dp
                ),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                item(key = "home_header", contentType = "header") {
                    TvHomeHeader(greeting = greeting)
                }

                if (continueProgress != null) {
                    item(
                        key = "home_continue_${continueProgress.movieId}",
                        contentType = "continue"
                    ) {
                        TvContinueWatching(
                            progress = continueProgress,
                            onClick = {
                                val source = PlayerSourceRegistry.find(
                                    PlayerSourceId(continueProgress.sourceId)
                                )?.id ?: PlayerSourceRegistry.default.id
                                context.startActivity(
                                    TvPlayerActivity.intent(
                                        context = context,
                                        source = source,
                                        movieId = continueProgress.movieId,
                                        type = continueProgress.type,
                                        resume = continueProgress.toResume(),
                                        title = continueProgress.title,
                                        posterUrl = continueProgress.posterUrl,
                                    )
                                )
                            },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                if (featured != null) {
                    item(key = "home_featured", contentType = "featured") {
                        TvHeroCard(
                            movie = featured,
                            onClick = {
                                featured.kinopoiskId?.let { id ->
                                    navController.navigate(Screen.MovieDetails.createRoute(id))
                                }
                            },
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }

                items(
                    items = s.data,
                    key = { it.id },
                    contentType = { "section" }
                ) { section ->
                    TvSection(
                        section = section,
                        onMovieClick = { id ->
                            navController.navigate(Screen.MovieDetails.createRoute(id))
                        },
                        onMoreClick = {
                            navController.navigate(
                                Screen.CollectionMovies.createRoute(
                                    section.id,
                                    resources.getString(section.titleRes),
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvContinueWatching(
    progress: PlaybackProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val resources = LocalResources.current

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(86.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = colors.surface.copy(alpha = 0.72f),
            contentColor = colors.onSurface,
            focusedContainerColor = colors.primary.copy(alpha = 0.2f),
            focusedContentColor = colors.onSurface,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.015f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.8f)),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = progress.posterUrl,
                contentDescription = progress.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 40.dp, height = 58.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceVariant)
            )

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.home_continue_watching),
                    color = colors.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = progress.title.ifBlank { stringResource(R.string.profile_film_untitled) },
                    color = colors.onBackground,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(16.dp))

            Text(
                text = progress.resumeLabel(resources),
                color = colors.onSurfaceVariant,
                fontSize = 14.sp,
                maxLines = 1
            )

            Spacer(Modifier.width(16.dp))

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun TvHomeLoading() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(46.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.home_loading_collections),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp
            )
        }
    }
}

@Composable
private fun TvHomeError(
    message: String,
    onRetry: () -> Unit
) {
    val shape = RoundedCornerShape(28.dp)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = shape
                )
                .padding(horizontal = 40.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.home_error_collections),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = onRetry
            ) {
                Text(
                    text = stringResource(R.string.action_retry),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun TvHomeHeader(greeting: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    ) {
        Text(
            text = greeting.uppercase(),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(5.dp))
        Text(
            text = stringResource(R.string.home_title_tv),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 32.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.home_subtitle_tv),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 15.sp
        )
    }
}

/**
 * Большой featured-баннер первого популярного фильма.
 * Вся карточка — одна фокусируемая цель: D-pad → «Подробнее» → карточка фильма.
 */
@Composable
private fun TvHeroCard(
    movie: MovieDetailsData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(28.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.012f else 1f,
        animationSpec = tween(200),
        label = "homeHeroScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (focused) 24.dp else 8.dp,
        animationSpec = tween(200),
        label = "homeHeroShadow"
    )

    val resources = LocalResources.current
    val metaLine = movieMetaLine(movie, resources)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(312.dp)
            .onFocusChanged { focused = it.isFocused }
            .selectable(
                selected = focused,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(shadowElevation, shape, clip = false)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = movie.coverUrl ?: movie.posterUrl ?: movie.posterUrlPreview,
            contentDescription = movie.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.86f),
                            Color.Black.copy(alpha = 0.48f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(24.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
                Text(
                    text = stringResource(R.string.home_choice_eyebrow),
                color = MaterialTheme.colorScheme.onPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.72f)
                .padding(start = 32.dp, end = 24.dp, bottom = 26.dp)
        ) {
            Text(
                text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn ?: "—",
                color = Color.White,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (movie.ratingKinopoisk != null || metaLine.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    movie.ratingKinopoisk?.let { rating ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "★",
                                color = LocalExtendedColors.current.ratingGold,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "%.1f".format(rating),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (metaLine.isNotEmpty()) {
                            Spacer(Modifier.width(12.dp))
                        }
                    }

                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.action_more),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }

        if (focused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = 0.04f))
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(3.dp, MaterialTheme.colorScheme.primary, shape)
            )
        }
    }
}

@Composable
fun TvSection(
    section: HomeSection,
    onMovieClick: (Int) -> Unit,
    onMoreClick: () -> Unit
) {
    var isRowFocused by remember { mutableStateOf(false) }
    val titleColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(180),
        label = "sectionTitleColor"
    )

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(24.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(section.titleRes),
                color = titleColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(14.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.onFocusChanged { isRowFocused = it.hasFocus }
        ) {
            items(section.movies) { movie ->
                TvMovieCard(movie) {
                    movie.kinopoiskId?.let(onMovieClick)
                }
            }

            item(key = "more_${section.id}") {
                TvMoreButton(
                    label = stringResource(R.string.action_watch_all),
                    onClick = onMoreClick
                )
            }
        }
    }
}

@Composable
fun TvMoreButton(label: String, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(180),
        label = "moreScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isFocused) 18.dp else 5.dp,
        animationSpec = tween(180),
        label = "moreShadow"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        animationSpec = tween(180),
        label = "moreContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(180),
        label = "moreContent"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            Color.White.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
        },
        animationSpec = tween(180),
        label = "moreBorder"
    )

    Box(
        modifier = Modifier
            .width(208.dp)
            .height(328.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(196.dp)
                .height(294.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .selectable(
                    selected = isFocused,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(shadowElevation, shape, clip = false)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(containerColor, containerColor.copy(alpha = 0.82f))
                    )
                )
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = borderColor,
                    shape = shape
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(
                            if (isFocused) {
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = label,
                    color = contentColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_open_collection),
                    color = contentColor.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun TvMovieCard(movie: MovieDetailsData, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(170),
        label = "cardScale"
    )
    val shadowElevation by animateDpAsState(
        targetValue = if (isFocused) 18.dp else 5.dp,
        animationSpec = tween(170),
        label = "cardShadow"
    )

    Box(
        modifier = Modifier
            .width(208.dp)
            .height(328.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(196.dp)
                .height(294.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .selectable(
                    selected = isFocused,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(shadowElevation, shape, clip = false)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            AsyncImage(
                model = movie.posterUrlPreview ?: movie.posterUrl ?: movie.coverUrl,
                contentDescription = movie.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.64f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.95f))
                        )
                    )
            )

            movie.ratingKinopoisk?.let { rating ->
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "★",
                        color = LocalExtendedColors.current.ratingGold,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "%.1f".format(rating),
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 16.dp)
            ) {
                Text(
                    text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                        ?: stringResource(R.string.profile_value_empty),
                    color = Color.White,
                    fontSize = 16.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = movie.year ?: "",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 13.sp,
                    maxLines = 1
                )
            }

            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.04f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(3.dp, MaterialTheme.colorScheme.primary, shape)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }
    }
}
