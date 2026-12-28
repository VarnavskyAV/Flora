package com.alaka_ala.flora.ui.tv.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.viewmodels.details.DetailsUiState
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.details.SectionState
import com.alaka_ala.flora.ui.common.StripMovie
import com.alaka_ala.flora.ui.common.TvFactsSection
import com.alaka_ala.flora.ui.common.TvMovieStrip
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.LocalExtendedColors
import com.alaka_ala.flora.ui.tv.screens.player.TvPlayerActivity
import kotlinx.coroutines.delay

@Composable
fun TvMovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    navController: NavHostController
) {
    val context = LocalContext.current
    val state by viewModel.detailsState.collectAsState()
    val similar by viewModel.similar.collectAsState()
    val sequels by viewModel.sequels.collectAsState()
    val prequels by viewModel.prequels.collectAsState()
    val facts by viewModel.facts.collectAsState()
    val isBookmarked by viewModel.isBookmarked.collectAsState()

    val playFocusRequester = remember { FocusRequester() }
    val backFocusRequester = remember { FocusRequester() }

    var showTitle by remember { mutableStateOf(false) }
    var showRating by remember { mutableStateOf(false) }
    var showDescription by remember { mutableStateOf(false) }
    var showButton by remember { mutableStateOf(false) }

    BackHandler {
        navController.popBackStack()
    }

    LaunchedEffect(state) {
        when (state) {
            is DetailsUiState.Success -> {
                delay(80); showTitle = true
                delay(100); showRating = true
                delay(100); showDescription = true
                delay(100); showButton = true
                delay(50)
                playFocusRequester.requestFocus()
            }
            else -> {
                showTitle = false; showRating = false
                showDescription = false; showButton = false
            }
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
                    Text(text = s.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadAll(true) }) {
                        Text("Повторить")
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

            LaunchedEffect(movie.kinopoiskId) {
                movie.kinopoiskId?.let { viewModel.checkBookmark(it) }
            }

            val background = MaterialTheme.colorScheme.background

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
            ) {

                // ===== HERO BACKGROUND =====
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(520.dp)
                ) {
                    AsyncImage(
                        model = movie.coverUrl ?: movie.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.45f to Color.Transparent,
                                    1f to background
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to background.copy(alpha = 0.75f),
                                    0.5f to background.copy(alpha = 0.35f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                }

                // ===== SCROLLABLE CONTENT =====
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .focusRestorer(),
                    contentPadding = PaddingValues(bottom = 48.dp)
                ) {
                    // ===== HERO + BACK + BOOKMARK =====
                    item {
                        Box(modifier = Modifier.fillMaxWidth()) {

                            // Кнопка Назад
                            Surface(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier
                                    .padding(32.dp)
                                    .align(Alignment.TopStart)
                                    .size(48.dp)
                                    .shadow(6.dp, CircleShape)
                                    .onFocusChanged { /* no-op */ }
                                    .focusRequester(backFocusRequester),
                                shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    focusedContainerColor = MaterialTheme.colorScheme.primary,
                                    focusedContentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border.None,
                                    focusedBorder = Border(
                                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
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
                                        contentDescription = "Назад",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            // Кнопка Закладка
                            Surface(
                                onClick = { viewModel.toggleBookmark(movie) },
                                modifier = Modifier
                                    .padding(32.dp)
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                                    .shadow(6.dp, CircleShape),
                                shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                                colors = ClickableSurfaceDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    contentColor = if (isBookmarked) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    focusedContainerColor = MaterialTheme.colorScheme.primary,
                                    focusedContentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.15f),
                                border = ClickableSurfaceDefaults.border(
                                    border = Border.None,
                                    focusedBorder = Border(
                                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                        shape = CircleShape
                                    )
                                )
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.favorite),
                                        contentDescription = if (isBookmarked) {
                                            "Убрать из избранного"
                                        } else {
                                            "Добавить в избранное"
                                        },
                                        modifier = Modifier.size(24.dp),
                                        tint = if (isBookmarked) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .padding(start = 56.dp, end = 16.dp, top = 320.dp, bottom = 24.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AnimatedVisibility(
                                    visible = showTitle,
                                    enter = fadeIn(animationSpec = tween(350)) + slideInVertically(
                                        initialOffsetY = { it / 5 }, animationSpec = tween(350)
                                    ),
                                    exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(
                                        targetOffsetY = { it / 5 }, animationSpec = tween(150)
                                    )
                                ) {
                                    Text(
                                        text = movie.nameRu ?: movie.nameOriginal ?: "—",
                                        fontSize = 36.sp,
                                        lineHeight = 42.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }

                                AnimatedVisibility(
                                    visible = showRating,
                                    enter = fadeIn(animationSpec = tween(350)) + slideInVertically(
                                        initialOffsetY = { it / 5 }, animationSpec = tween(350)
                                    ),
                                    exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(
                                        targetOffsetY = { it / 5 }, animationSpec = tween(150)
                                    )
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        movie.year?.let {
                                            Text(
                                                it,
                                                fontSize = 16.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        movie.ratingKinopoisk?.let { rating ->
                                            Spacer(Modifier.width(16.dp))
                                            Box(
                                                modifier = Modifier
                                                    .background(
                                                        MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f),
                                                        RoundedCornerShape(6.dp)
                                                    )
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    "★ %.1f".format(rating),
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = LocalExtendedColors.current.ratingGold
                                                )
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(
                                    visible = showDescription,
                                    enter = fadeIn(animationSpec = tween(350)) + slideInVertically(
                                        initialOffsetY = { it / 5 }, animationSpec = tween(350)
                                    ),
                                    exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(
                                        targetOffsetY = { it / 5 }, animationSpec = tween(150)
                                    )
                                ) {
                                    Text(
                                        text = movie.description?.takeIf { it.isNotBlank() }
                                            ?: movie.shortDescription?.takeIf { it.isNotBlank() }
                                            ?: "Описание отсутствует",
                                        fontSize = 16.sp,
                                        lineHeight = 24.sp,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(Modifier.height(8.dp))

                                AnimatedVisibility(
                                    visible = showButton,
                                    enter = fadeIn(animationSpec = tween(350)) + slideInVertically(
                                        initialOffsetY = { it / 3 }, animationSpec = tween(350)
                                    ),
                                    exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(
                                        targetOffsetY = { it / 3 }, animationSpec = tween(150)
                                    )
                                ) {
                                    Surface(
                                        onClick = {
                                            movie.kinopoiskId?.let { id ->
                                                context.startActivity(
                                                    TvPlayerActivity.intent(
                                                        context = context,
                                                        source = PlayerSourceId.COLLAPSE,
                                                        movieId = id.toString(),
                                                        type = movie.type,
                                                    )
                                                )
                                            }
                                        },
                                        modifier = Modifier
                                            .width(200.dp)
                                            .height(56.dp)
                                            .shadow(8.dp, RoundedCornerShape(14.dp))
                                            .focusRequester(playFocusRequester),
                                        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
                                        colors = ClickableSurfaceDefaults.colors(
                                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            focusedContainerColor = MaterialTheme.colorScheme.primary,
                                            focusedContentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                                        border = ClickableSurfaceDefaults.border(
                                            border = Border.None,
                                            focusedBorder = Border(
                                                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "Смотреть",
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold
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
                                title = "Похожие",
                                movies = similarMovies
                            ) { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
                        }
                    }

                    // ===== СИКВЕЛЫ =====
                    if (sequelMovies.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvMovieStrip(
                                title = "Сиквелы",
                                movies = sequelMovies
                            ) { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
                        }
                    }

                    // ===== ПРИКВЕЛЫ =====
                    if (prequelMovies.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(24.dp))
                            TvMovieStrip(
                                title = "Приквелы",
                                movies = prequelMovies
                            ) { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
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