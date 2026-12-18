package com.alaka_ala.flora.ui.phone.screens.collections

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.viewmodels.collections.CollectionMoviesViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import kotlinx.coroutines.flow.distinctUntilChanged

// Размер карточки в сетке 3 колонки: ширина ≈ (экран - 32 - 2*12) / 3.
// Берём с запасом под xxhdpi; точное значение посчитается через Density в карточке.
private val CardCorner = 8.dp
private val CardSpacing = 12.dp
private val GridHorizontalPadding = 16.dp
private val GridVerticalSpacing = 16.dp
private val HeaderHeight = 56.dp
private val HeaderFadeExtra = 40.dp

@Composable
fun CollectionMoviesScreen(
    navController: NavHostController,
    viewModel: CollectionMoviesViewModel,
    key: String,
    title: String
) {
    val state by viewModel.state.collectAsState()

    val gridState = remember {
        LazyGridState(
            firstVisibleItemIndex = viewModel.state.value.scrollIndex,
            firstVisibleItemScrollOffset = viewModel.state.value.scrollOffset
        )
    }

    LaunchedEffect(key) {
        viewModel.load(key = key, title = title)
    }

    // Один snapshotFlow вместо двух: скролл + пагинация
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val totalMovies = (info.totalItemsCount - 1).coerceAtLeast(0)
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val lastVisibleMovies = if (lastVisible >= totalMovies) totalMovies - 1 else lastVisible

            Triple(
                gridState.firstVisibleItemIndex,
                gridState.firstVisibleItemScrollOffset,
                lastVisibleMovies to totalMovies
            )
        }
            .distinctUntilChanged()
            .collect { (index, offset, pair) ->
                viewModel.saveScrollPosition(index, offset)

                val (lastVisibleMovies, totalMovies) = pair
                if (totalMovies <= 0 || lastVisibleMovies < 0) return@collect
                if (lastVisibleMovies < totalMovies - 6) return@collect

                val s = viewModel.state.value
                if (!s.isLoading && !s.isLoadingMore && !s.endReached && s.error == null) {
                    viewModel.loadNextPage()
                }
            }
    }

    val density = LocalDensity.current
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues()
    val statusBarHeightDp = with(density) {
        statusBarPadding.calculateTopPadding()
    }
    val headerHeightDp = remember(statusBarHeightDp) { statusBarHeightDp + HeaderHeight }
    val fadeHeightDp = remember(headerHeightDp) { headerHeightDp + HeaderFadeExtra }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        // ==== Контент идёт от самого верха, под шапку ====
        when {
            state.isLoading && state.movies.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            state.error != null && state.movies.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error!!, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.retry() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) { Text("Повторить") }
                    }
                }
            }

            else -> {
                CollectionGrid(
                    movies = state.movies,
                    gridState = gridState,
                    contentTopPadding = headerHeightDp + 8.dp,
                    isLoadingMore = state.isLoadingMore,
                    error = state.error,
                    endReached = state.endReached,
                    onMovieClick = { id ->
                        navController.navigate(Screen.MovieDetails.createRoute(id))
                    },
                    onRetry = { viewModel.retry() }
                )
            }
        }

        // ==== Градиентная шапка ====
        HeaderGradient(
            headerHeightDp = headerHeightDp,
            fadeHeightDp = fadeHeightDp
        )

        // ==== Шапка поверх градиента ====
        CollectionHeader(
            title = state.title.ifBlank { title },
            onBack = { navController.popBackStack() }
        )
    }
}

@Composable
private fun CollectionGrid(
    movies: List<MovieDetailsData>,
    gridState: LazyGridState,
    contentTopPadding: Dp,
    isLoadingMore: Boolean,
    error: String?,
    endReached: Boolean,
    onMovieClick: (Int) -> Unit,
    onRetry: () -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        contentPadding = PaddingValues(
            start = GridHorizontalPadding,
            end = GridHorizontalPadding,
            top = contentTopPadding,
            bottom = 8.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(CardSpacing),
        verticalArrangement = Arrangement.spacedBy(GridVerticalSpacing),
        modifier = Modifier.fillMaxSize()
    ) {
        items(
            items = movies,
            key = { movie -> movie.kinopoiskId ?: movie.hashCode() },
            contentType = { "movie" }
        ) { movie ->
            CollectionMovieCard(movie) {
                movie.kinopoiskId?.let(onMovieClick)
            }
        }

        item(key = "footer", contentType = "footer") {
            when {
                isLoadingMore -> Box(
                    Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                }

                error != null -> Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRetry) {
                        Text(
                            "Повторить",
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                endReached -> Text(
                    text = "Это всё",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun HeaderGradient(
    headerHeightDp: Dp,
    fadeHeightDp: Dp
) {
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(fadeHeightDp)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to background,
                        (headerHeightDp / fadeHeightDp).coerceIn(0f, 1f) to background,
                        1.0f to Color.Transparent
                    )
                )
            )
    )
}

@Composable
private fun CollectionHeader(
    title: String,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(HeaderHeight)
            .padding(horizontal = GridHorizontalPadding)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(48.dp)
                .background(
                    MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
                    RoundedCornerShape(50)
                )
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Назад",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center)
        )
    }
}

@Composable
private fun CollectionMovieCard(movie: MovieDetailsData, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current

    // Ширина карточки ≈ (ширина экрана - 32.dp - 2*12.dp) / 3.
    // Берём с запасом, чтобы Coil не декодировал больше нужного.
    val cardWidthPx = remember(density) {
        with(density) { 110.dp.roundToPx() }
    }
    val cardHeightPx = remember(density) {
        with(density) { 165.dp.roundToPx() }
    }

    val imageRequest = remember(
        movie.posterUrlPreview,
        movie.posterUrl,
        cardWidthPx,
        cardHeightPx
    ) {
        ImageRequest.Builder(context)
            .data(movie.posterUrlPreview ?: movie.posterUrl)
            .size(cardWidthPx, cardHeightPx)
            .bitmapConfig(Bitmap.Config.RGB_565)
            .scale(Scale.FILL)
            .precision(Precision.EXACT)
            .crossfade(true)
            .build()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = movie.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(CardCorner))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn ?: "—",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = movie.year ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}