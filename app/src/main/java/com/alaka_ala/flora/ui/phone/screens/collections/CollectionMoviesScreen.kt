package com.alaka_ala.flora.ui.phone.screens.collections

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.ui.viewmodel.collections.CollectionMoviesViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import kotlinx.coroutines.flow.distinctUntilChanged

private val CardCorner = 14.dp
private val GridHorizontalPadding = 16.dp

/**
 * Экран коллекции оформлен в одном стиле со страницей «Закладки»:
 * мягкий градиент в шапке, крупный заголовок с подзаголовком-счётчиком
 * и сетка карточек 3×N без теней.
 */
@Composable
fun CollectionMoviesScreen(
    navController: NavHostController,
    viewModel: CollectionMoviesViewModel,
    key: String,
    title: String
) {
    val state by viewModel.state.collectAsState()
    val colors = MaterialTheme.colorScheme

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
                if (!s.isLoading && !s.isLoadingMore && !s.endReached && s.errorRes == null) {
                    viewModel.loadNextPage()
                }
            }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Мягкий градиент от самого верха экрана, включая область статус-бара.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.16f),
                            colors.secondary.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            CollectionHeader(
                title = state.title.ifBlank { title },
                count = state.movies.size,
                loading = state.isLoading && state.movies.isEmpty(),
                onBack = { navController.popBackStack() }
            )

            val errorText = state.errorRes?.let { stringResource(it) }

            when {
                state.isLoading && state.movies.isEmpty() -> {
                    CollectionLoading(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                errorText != null && state.movies.isEmpty() -> {
                    CollectionError(
                        message = errorText,
                        onRetry = { viewModel.retry() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                state.movies.isEmpty() -> {
                    CollectionEmpty(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }

                else -> {
                    CollectionGrid(
                        movies = state.movies,
                        gridState = gridState,
                        isLoadingMore = state.isLoadingMore,
                        error = errorText,
                        endReached = state.endReached,
                        onMovieClick = { id ->
                            navController.navigate(Screen.MovieDetails.createRoute(id))
                        },
                        onRetry = { viewModel.retry() },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun CollectionHeader(
    title: String,
    count: Int,
    loading: Boolean,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Кнопка возврата в стиле страницы «Оформление».
        Surface(
            onClick = onBack,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            color = colors.surfaceVariant.copy(alpha = 0.55f),
            contentColor = colors.onBackground,
            border = BorderStroke(
                width = 1.dp,
                color = colors.outlineVariant.copy(alpha = 0.55f)
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (loading) {
                    stringResource(R.string.collection_loading)
                } else {
                    collectionCountLabel(count)
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CollectionLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(14.dp))
        Text(
            text = stringResource(R.string.collection_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CollectionError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.error.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = colors.error,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.collection_error),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp
            ),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Surface(
            onClick = onRetry,
            shape = RoundedCornerShape(50),
            color = colors.primary,
            contentColor = colors.onPrimary
        ) {
            Text(
                text = stringResource(R.string.action_retry),
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CollectionEmpty(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Movie,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.collection_empty_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.collection_empty_desc),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp
            ),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun CollectionGrid(
    movies: List<MovieDetailsData>,
    gridState: LazyGridState,
    isLoadingMore: Boolean,
    error: String?,
    endReached: Boolean,
    onMovieClick: (Int) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = gridState,
        contentPadding = PaddingValues(
            start = GridHorizontalPadding,
            end = GridHorizontalPadding,
            top = 6.dp,
            bottom = 120.dp
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = modifier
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

        item(key = "footer", contentType = "footer", span = { GridItemSpan(maxLineSpan) }) {
            when {
                isLoadingMore -> Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp
                    )
                }

                error != null -> Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = onRetry) {
                        Text(
                            stringResource(R.string.action_retry),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                endReached -> Text(
                    text = stringResource(R.string.collection_end),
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
private fun CollectionMovieCard(movie: MovieDetailsData, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme

    // Ширина карточки ≈ (ширина экрана - 32.dp - 2*10.dp) / 3.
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
                .background(colors.surfaceVariant)
                .border(
                    width = 1.dp,
                    color = colors.outlineVariant.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(CardCorner)
                )
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                ?: stringResource(R.string.profile_value_empty),
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = colors.onBackground,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        movie.year?.let { year ->
            Spacer(Modifier.height(2.dp))
            Text(
                text = year,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun collectionCountLabel(count: Int): String {
    if (count == 0) return stringResource(R.string.collection_count_none)
    return pluralStringResource(R.plurals.collection_movie_count, count, count)
}
