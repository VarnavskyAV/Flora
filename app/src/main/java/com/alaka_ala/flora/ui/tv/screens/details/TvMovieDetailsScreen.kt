package com.alaka_ala.flora.ui.tv.screens.details

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.ui.viewmodel.details.DetailsUiState
import com.alaka_ala.flora.ui.viewmodel.details.MovieDetailsViewModel
import com.alaka_ala.flora.ui.viewmodel.details.SectionState
import com.alaka_ala.flora.ui.common.StripMovie
import com.alaka_ala.flora.ui.common.ResumeProgress
import com.alaka_ala.flora.ui.common.TvFactsSection
import com.alaka_ala.flora.ui.common.TvMovieStrip
import com.alaka_ala.flora.ui.common.movieMetaLine
import com.alaka_ala.flora.ui.common.resumeLabel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import com.alaka_ala.flora.ui.tv.screens.player.TvPlayerActivity
import kotlinx.coroutines.delay

@Composable
fun TvMovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    navController: NavHostController
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val state by viewModel.detailsState.collectAsState()
    val similar by viewModel.similar.collectAsState()
    val sequels by viewModel.sequels.collectAsState()
    val prequels by viewModel.prequels.collectAsState()
    val facts by viewModel.facts.collectAsState()
    val isBookmarked by viewModel.isBookmarked.collectAsState()
    val savedProgress by viewModel.playbackProgress.collectAsState()

    val playFocusRequester = remember { FocusRequester() }
    var showHero by remember { mutableStateOf(false) }

    BackHandler {
        navController.popBackStack()
    }

    LaunchedEffect(state) {
        if (state is DetailsUiState.Success) {
            showHero = true
            // Даём hero-блоку появиться в дереве фокуса и ставим фокус на «Смотреть».
            delay(160)
            runCatching { playFocusRequester.requestFocus() }
        } else {
            showHero = false
        }
    }

    when (val s = state) {
        is DetailsUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is DetailsUiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(text = stringResource(s.messageRes), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadAll(true) }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }
        }

        is DetailsUiState.Success -> {
            val movie = s.movie

            val similarMovies: List<StripMovie> =
                (similar as? SectionState.Content)?.items?.mapNotNull { it.toStrip() } ?: emptyList()
            val sequelMovies: List<StripMovie> =
                (sequels as? SectionState.Content)?.items?.mapNotNull { it.toStrip() } ?: emptyList()
            val prequelMovies: List<StripMovie> =
                (prequels as? SectionState.Content)?.items?.mapNotNull { it.toStrip() } ?: emptyList()
            val factItems: List<FactItem> =
                (facts as? SectionState.Content)?.items ?: emptyList()
            val resumePoint = savedProgress?.takeIf {
                !it.isFinished && it.movieId == movie.kinopoiskId?.toString()
            }

            LaunchedEffect(movie.kinopoiskId) {
                movie.kinopoiskId?.let { viewModel.checkBookmark(it) }
            }

            val launchMovie: (PlaybackProgress?) -> Unit = { point ->
                movie.kinopoiskId?.let { id ->
                    val source = point?.let {
                        PlayerSourceRegistry.find(PlayerSourceId(it.sourceId))?.id
                    } ?: PlayerSourceRegistry.default.id
                    context.startActivity(
                        TvPlayerActivity.intent(
                            context = context,
                            source = source,
                            movieId = id.toString(),
                            type = movie.type,
                            resume = point?.toResume(),
                            // Без явной точки запускаем с начала.
                            restoreProgress = false,
                            title = movie.nameRu,
                            posterUrl = movie.posterUrl ?: movie.posterUrlPreview,
                        )
                    )
                }
            }

            val background = MaterialTheme.colorScheme.background
            val description = movie.description?.takeIf { it.isNotBlank() }
                ?: movie.shortDescription?.takeIf { it.isNotBlank() }
            val metaLine = movieMetaLine(movie, resources)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
            ) {
                // ===== HERO BACKGROUND =====
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(500.dp)
                ) {
                    AsyncImage(
                        model = movie.coverUrl ?: movie.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Затемняем левую часть, чтобы текст и кнопки всегда читались.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to background.copy(alpha = 0.94f),
                                    0.35f to background.copy(alpha = 0.78f),
                                    0.64f to background.copy(alpha = 0.32f),
                                    0.88f to Color.Transparent,
                                    1f to Color.Transparent
                                )
                            )
                    )

                    // Плавно растворяем постер в фоне страницы.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.42f to Color.Transparent,
                                    0.72f to background.copy(alpha = 0.72f),
                                    1f to background
                                )
                            )
                    )
                }

                // ===== HERO: НАЗАД + ИНФОРМАЦИЯ + КОМПАКТНЫЕ ДЕЙСТВИЯ =====
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRestorer(),
                    contentPadding = PaddingValues(bottom = 48.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 500.dp)
                        ) {
                            Surface(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier
                                    .padding(32.dp)
                                    .align(Alignment.TopStart)
                                    .size(48.dp)
                                    .shadow(6.dp, CircleShape),
                                shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    focusedContainerColor = MaterialTheme.colorScheme.primary,
                                    focusedContentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border(
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        ),
                                        shape = CircleShape
                                    ),
                                    focusedBorder = Border(
                                        border = BorderStroke(2.dp, Color.White.copy(alpha = 0.78f)),
                                        shape = CircleShape
                                    )
                                )
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.action_back),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .padding(start = 56.dp, end = 24.dp, top = 112.dp, bottom = 28.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = showHero,
                                    enter = fadeIn(animationSpec = tween(320)) + slideInVertically(
                                        animationSpec = tween(320),
                                        initialOffsetY = { it / 14 }
                                    ),
                                    exit = fadeOut(animationSpec = tween(150))
                                ) {
                                    Column {
                                        Text(
                                            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                                            ?: "—",
                                            fontSize = 40.sp,
                                            lineHeight = 46.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (movie.ratingKinopoisk != null || metaLine.isNotEmpty()) {
                                            Spacer(Modifier.height(14.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                movie.ratingKinopoisk?.let { rating ->
                                                    TvRatingChip(rating = rating)
                                                }
                                                if (movie.ratingKinopoisk != null && metaLine.isNotEmpty()) {
                                                    Spacer(Modifier.width(14.dp))
                                                }
                                                if (metaLine.isNotEmpty()) {
                                                    Text(
                                                        text = metaLine,
                                                        fontSize = 16.sp,
                                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.72f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        Spacer(Modifier.height(22.dp))

                                        // «Продолжить», «Сначала» и избранное.
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (resumePoint != null) {
                                                TvWatchButton(
                                                    onClick = { launchMovie(resumePoint) },
                                                    label = stringResource(R.string.action_continue),
                                                    icon = Icons.Filled.PlayArrow,
                                                    modifier = Modifier.focusRequester(playFocusRequester)
                                                )
                                                TvIconButton(
                                                    icon = Icons.Filled.Replay,
                                                    contentDescription = stringResource(R.string.action_start_over),
                                                    onClick = { launchMovie(null) },
                                                )
                                            } else {
                                                TvWatchButton(
                                                    onClick = { launchMovie(null) },
                                                    modifier = Modifier.focusRequester(playFocusRequester)
                                                )
                                            }

                                            TvIconButton(
                                                icon = if (isBookmarked) {
                                                    Icons.Filled.Favorite
                                                } else {
                                                    Icons.Outlined.FavoriteBorder
                                                },
                                                contentDescription = if (isBookmarked) {
                                                    stringResource(R.string.action_remove_favorite)
                                                } else {
                                                    stringResource(R.string.action_add_favorite)
                                                },
                                                active = isBookmarked,
                                                onClick = { viewModel.toggleBookmark(movie) },
                                            )
                                        }

                                        if (resumePoint != null) {
                                            Spacer(Modifier.height(16.dp))
                                            ResumeProgress(
                                                label = resumePoint.resumeLabel(resources),
                                                progress = resumePoint.progressFraction,
                                                modifier = Modifier.widthIn(max = 420.dp)
                                            )
                                        }

                                        if (description != null) {
                                            Spacer(Modifier.height(20.dp))
                                            Text(
                                                text = description,
                                                fontSize = 16.sp,
                                                lineHeight = 24.sp,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                                                maxLines = 5,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ===== ПОХОЖИЕ =====
                    if (similarMovies.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvMovieStrip(
                                title = stringResource(R.string.details_similar),
                                movies = similarMovies,
                                onMovieClick = { id ->
                                    navController.navigate(Screen.MovieDetails.createRoute(id))
                                },
                                horizontalPadding = 56
                            )
                        }
                    }

                    // ===== СИКВЕЛЫ =====
                    if (sequelMovies.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvMovieStrip(
                                title = stringResource(R.string.details_sequels),
                                movies = sequelMovies,
                                onMovieClick = { id ->
                                    navController.navigate(Screen.MovieDetails.createRoute(id))
                                },
                                horizontalPadding = 56
                            )
                        }
                    }

                    // ===== ПРИКВЕЛЫ =====
                    if (prequelMovies.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvMovieStrip(
                                title = stringResource(R.string.details_prequels),
                                movies = prequelMovies,
                                onMovieClick = { id ->
                                    navController.navigate(Screen.MovieDetails.createRoute(id))
                                },
                                horizontalPadding = 56
                            )
                        }
                    }

                    // ===== ФАКТЫ =====
                    if (factItems.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvFactsSection(
                                facts = factItems
                            )
                        }
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// HERO-КОМПОНЕНТЫ
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun TvRatingChip(rating: Double) {
    Row(
        modifier = Modifier
            .background(
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "★",
            color = LocalExtendedColors.current.ratingGold,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = "%.1f".format(rating),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun TvWatchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    icon: ImageVector = Icons.Filled.PlayArrow,
) {
    val shape = RoundedCornerShape(16.dp)
    val buttonLabel = label ?: stringResource(R.string.action_watch)

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(220.dp)
            .height(56.dp)
            .shadow(8.dp, shape),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.8f)),
                shape = shape
            )
        )
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = buttonLabel,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val shape = RoundedCornerShape(16.dp)

    Surface(
        onClick = onClick,
        modifier = modifier
            .size(56.dp),
        shape = ClickableSurfaceDefaults.shape(shape = shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
            contentColor = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            focusedContainerColor = MaterialTheme.colorScheme.primary,
            focusedContentColor = MaterialTheme.colorScheme.onPrimary
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                border = BorderStroke(
                    1.dp,
                    if (active) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    }
                ),
                shape = shape
            ),
            focusedBorder = Border(
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.8f)),
                shape = shape
            )
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

private fun SimilarItem.toStrip(): StripMovie? {
    val id = filmId ?: return null
    return StripMovie(
        kinopoiskId = id,
        title = nameRu ?: nameEn ?: nameOriginal ?: "—",
        posterUrl = posterUrlPreview ?: posterUrl
    )
}

private fun SequelsApiResponse.toStrip(): StripMovie? {
    val id = filmId ?: return null
    return StripMovie(
        kinopoiskId = id,
        title = nameRu ?: nameEn ?: nameOriginal ?: "—",
        posterUrl = posterUrlPreview ?: posterUrl
    )
}
