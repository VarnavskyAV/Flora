package com.alaka_ala.flora.ui.tv.screens.collections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.tv.material3.Button
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.ui.viewmodel.collections.CollectionMoviesViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TvCollectionMoviesScreen(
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

    LaunchedEffect(gridState) {
        snapshotFlow {
            gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                viewModel.saveScrollPosition(index, offset)
            }
    }

    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val totalMovies = (info.totalItemsCount - 1).coerceAtLeast(0)
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val lastVisibleMovies = if (lastVisible >= totalMovies) totalMovies - 1 else lastVisible
            lastVisibleMovies to totalMovies
        }
            .distinctUntilChanged()
            .collect { (lastVisibleMovies, totalMovies) ->
                if (totalMovies <= 0 || lastVisibleMovies < 0) return@collect
                if (lastVisibleMovies < totalMovies - 10) return@collect

                val s = viewModel.state.value
                if (!s.isLoading && !s.isLoadingMore && !s.endReached && s.errorRes == null) {
                    viewModel.loadNextPage()
                }
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Text(
            text = state.title.ifBlank { title },
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            ),
            modifier = Modifier.padding(start = 40.dp, top = 24.dp, bottom = 12.dp)
        )

        when {
            state.isLoading && state.movies.isEmpty() -> Box(
                Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }

            state.errorRes != null && state.movies.isEmpty() -> Box(
                Modifier.fillMaxSize(), contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        state.errorRes?.let { stringResource(it) }.orEmpty(),
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.retry() }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
            }

            else -> LazyVerticalGrid(
                columns = GridCells.Fixed(5),
                state = gridState,
                contentPadding = PaddingValues(start = 40.dp, end = 48.dp, top = 8.dp, bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = state.movies,
                    key = { movie -> movie.kinopoiskId ?: movie.hashCode() }
                ) { movie ->
                    TvCollectionCard(movie) {
                        movie.kinopoiskId?.let {
                            navController.navigate(Screen.MovieDetails.createRoute(it))
                        }
                    }
                }

                item {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        when {
                            state.isLoadingMore ->
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.dp
                                )
                            state.errorRes != null -> TextButton(onClick = { viewModel.retry() }) {
                                Text(
                                    stringResource(R.string.action_retry),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            state.endReached -> Text(
                                text = stringResource(R.string.collection_end),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvCollectionCard(movie: MovieDetailsData, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = tween(180), label = "cardScale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        animationSpec = tween(180), label = "cardBorder"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(2f / 3f)
            .onFocusChanged { isFocused = it.isFocused }
            .selectable(
                selected = isFocused,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .shadow(if (isFocused) 16.dp else 6.dp, RoundedCornerShape(12.dp), clip = false)
            .clip(RoundedCornerShape(12.dp))
    ) {
        AsyncImage(
            model = movie.coverUrl ?: movie.posterUrl ?: movie.posterUrlPreview,
            contentDescription = movie.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.45f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(if (isFocused) 3.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Text(
                text = movie.nameRu ?: movie.nameOriginal
                    ?: stringResource(R.string.profile_value_empty),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.sp, fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = movie.year ?: "",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                movie.ratingKinopoisk?.let {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "★ %.1f".format(it),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp, fontWeight = FontWeight.Bold
                        ),
                        color = LocalExtendedColors.current.ratingGold
                    )
                }
            }
        }
    }
}
