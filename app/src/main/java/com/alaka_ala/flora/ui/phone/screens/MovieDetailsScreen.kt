package com.alaka_ala.flora.ui.phone.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.viewmodels.details.DetailsUiState
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.details.SectionState
import com.alaka_ala.flora.ui.common.MovieStrip
import com.alaka_ala.flora.ui.common.StripMovie
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.AccentYellow
import com.alaka_ala.flora.ui.theme.RatingGold
import com.alaka_ala.flora.ui.theme.TextSecondary

@Composable
fun MovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    navController: NavHostController
) {
    val details by viewModel.detailsState.collectAsState()
    val similar by viewModel.similar.collectAsState()
    val sequels by viewModel.sequels.collectAsState()
    val prequels by viewModel.prequels.collectAsState()

    when (val s = details) {
        DetailsUiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentYellow)
            }
        }
        is DetailsUiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is DetailsUiState.Success -> {
            val movie = s.movie

            val similarMovies: List<StripMovie> =
                (similar as? SectionState.Content)?.items
                    ?.mapNotNull { it.toStrip() } ?: emptyList()

            val sequelMovies: List<StripMovie> =
                (sequels as? SectionState.Content)?.items
                    ?.mapNotNull { it.toStrip() } ?: emptyList()

            val prequelMovies: List<StripMovie> =
                (prequels as? SectionState.Content)?.items
                    ?.mapNotNull { it.toStrip() } ?: emptyList()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Column(Modifier.padding(16.dp)) {
                        AsyncImage(
                            model = movie.posterUrl ?: movie.posterUrlPreview,
                            contentDescription = movie.nameRu,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn ?: "—",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp
                            )
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            movie.year?.let {
                                Text(it, color = TextSecondary)
                                Spacer(Modifier.width(12.dp))
                            }
                            movie.ratingKinopoisk?.let {
                                Text(
                                    "★ %.1f".format(it),
                                    color = RatingGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        movie.description?.let {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 10,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (similarMovies.isNotEmpty()) {
                    item {
                        MovieStrip(
                            title = "Похожие",
                            movies = similarMovies,
                            onMovieClick = { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
                        )
                    }
                }

                if (sequelMovies.isNotEmpty()) {
                    item {
                        MovieStrip(
                            title = "Сиквелы",
                            movies = sequelMovies,
                            onMovieClick = { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
                        )
                    }
                }

                if (prequelMovies.isNotEmpty()) {
                    item {
                        MovieStrip(
                            title = "Приквелы",
                            movies = prequelMovies,
                            onMovieClick = { id ->
                                navController.navigate(Screen.MovieDetails.createRoute(id))
                            }
                        )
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