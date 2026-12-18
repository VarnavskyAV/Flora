package com.alaka_ala.flora.ui.phone.screens.main

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Scale
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.viewmodels.main.HomeSection
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.UiState
import com.alaka_ala.flora.ui.navigation.Screen

// Размер карточки — увеличиваем, чтобы на экране было меньше элементов
private val CardWidth = 120.dp
private val CardHeight = 220.dp // 220 * 3 / 2

// Ограничение количества фильмов в одной секции
private const val MAX_MOVIES_PER_SECTION = 15

@Composable
fun MainScreen(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val state by viewModel.sections.collectAsState()

    when (val s = state) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = s.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = { viewModel.loadHomeData(true) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text("Повторить")
                    }
                }
            }
        }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 120.dp, top = 16.dp, start = 0.dp, end = 0.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                items(
                    items = s.data,
                    key = { it.id },
                    contentType = { "section" }
                ) { section ->
                    SectionPhone(
                        section = section,
                        onMovieClick = { id ->
                            navController.navigate(Screen.MovieDetails.createRoute(id))
                        },
                        onMoreClick = {
                            navController.navigate(
                                Screen.CollectionMovies.createRoute(section.id, section.title)
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SectionPhone(
    section: HomeSection,
    onMovieClick: (Int) -> Unit,
    onMoreClick: () -> Unit
) {
    Column(modifier = Modifier.padding(top = 32.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onMoreClick() }
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Все →",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = section.movies.take(MAX_MOVIES_PER_SECTION),
                key = { it.kinopoiskId ?: it.hashCode() },
                contentType = { "movie" }
            ) { movie ->
                MovieCardPhone(movie) {
                    movie.kinopoiskId?.let(onMovieClick)
                }
            }

            item(key = "more_${section.id}") {
                MoreCardPhone(onClick = onMoreClick)
            }
        }
    }
}

@Composable
fun MoreCardPhone(onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(CardWidth)
            .clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "→",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Все",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Больше",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = " ",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun MovieCardPhone(movie: MovieDetailsData, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val widthPx = with(density) { CardWidth.roundToPx() }
    val heightPx = with(density) { CardHeight.roundToPx() }

    val imageRequest = remember(
        movie.posterUrlPreview,
        movie.posterUrl,
        widthPx,
        heightPx
    ) {
        ImageRequest.Builder(context)
            .data(movie.posterUrlPreview ?: movie.posterUrl)
            .size(widthPx, heightPx)
            // Уменьшаем качество — постерам хватает RGB_565
            .bitmapConfig(Bitmap.Config.RGB_565)
            // Явно указываем, что нам нужен кроп по центру
            .scale(Scale.FILL)
            .precision(Precision.EXACT)
            .crossfade(true)
            .build()
    }

    Column(
        modifier = Modifier
            .width(CardWidth)
            .clickable { onClick() }
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = movie.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn ?: "—",
            style = MaterialTheme.typography.bodyMedium,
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