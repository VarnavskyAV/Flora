package com.alaka_ala.flora.ui.phone.screens.details

import android.content.Intent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.viewmodels.details.DetailsUiState
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.details.SectionState
import com.alaka_ala.flora.ui.common.FactsSection
import com.alaka_ala.flora.ui.common.MovieStrip
import com.alaka_ala.flora.ui.common.StripMovie
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.player.PlayerCollapseActivity
import com.alaka_ala.flora.ui.phone.screens.player.PlayerHDVBActivity
import com.alaka_ala.flora.ui.theme.LocalExtendedColors

@Composable
fun MovieDetailsScreen(
    viewModel: MovieDetailsViewModel,
    navController: NavHostController
) {
    val context = LocalContext.current
    val details by viewModel.detailsState.collectAsState()
    val similar by viewModel.similar.collectAsState()
    val sequels by viewModel.sequels.collectAsState()
    val prequels by viewModel.prequels.collectAsState()
    val facts by viewModel.facts.collectAsState()

    when (val s = details) {
        DetailsUiState.Loading -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        is DetailsUiState.Error -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
            }
        }

        is DetailsUiState.Success -> {
            val movie = s.movie

            val similarMovies: List<StripMovie> =
                (similar as? SectionState.Content)?.items?.mapNotNull { it.toStrip() }
                    ?: emptyList()
            val sequelMovies: List<StripMovie> =
                (sequels as? SectionState.Content)?.items?.mapNotNull { it.toStrip() }
                    ?: emptyList()
            val prequelMovies: List<StripMovie> =
                (prequels as? SectionState.Content)?.items?.mapNotNull { it.toStrip() }
                    ?: emptyList()
            val factItems: List<FactItem> =
                (facts as? SectionState.Content)?.items ?: emptyList()

            val isBookmarked by viewModel.isBookmarked.collectAsState()

            // Проверяем закладку при смене фильма
            LaunchedEffect(movie.kinopoiskId) {
                movie.kinopoiskId?.let { viewModel.checkBookmark(it) }
            }

            val background = MaterialTheme.colorScheme.background

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
            ) {

                // ==== ФОНОВЫЙ ПОСТЕР С БЛЮРОМ ====
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
                ) {
                    AsyncImage(
                        model = movie.coverUrl ?: movie.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(24.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        background.copy(alpha = 0.8f),
                                        background
                                    )
                                )
                            )
                    )
                }

                // ==== Шапка: кнопка "Назад" + кнопка "Избранное" ====
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(56.dp)
                        .padding(horizontal = 16.dp)
                        .zIndex(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
                                RoundedCornerShape(50)
                            )
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    IconButton(
                        onClick = { viewModel.toggleBookmark(movie) },
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                MaterialTheme.colorScheme.scrim.copy(alpha = 0.5f),
                                RoundedCornerShape(50)
                            )
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.favorite),
                            contentDescription = if (isBookmarked) "Убрать из избранного" else "Добавить в избранное",
                            tint = if (isBookmarked) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onBackground
                            }
                        )
                    }
                }

                // ==== ОСНОВНОЙ КОНТЕНТ ====
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Верхний отступ, чтобы контент начинался ниже фона
                    item { Spacer(Modifier.height(200.dp)) }

                    // Постер + Инфо
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AsyncImage(
                                model = movie.posterUrl ?: movie.posterUrlPreview,
                                contentDescription = movie.nameRu,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(120.dp)
                                    .aspectRatio(2f / 3f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                                    ?: "—",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp,
                                        lineHeight = 26.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    movie.year?.let {
                                        Text(
                                            it,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 14.sp
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    movie.ratingKinopoisk?.let {
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                "★ %.1f".format(it),
                                                color = LocalExtendedColors.current.ratingGold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }



                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(16.dp))
                        Button(onClick = {
                            /*val intent = Intent(context, PlayerHDVBActivity::class.java).apply {
                                putExtra("movieId", movie.kinopoiskId.toString())
                                putExtra("type", movie.type)
                                putExtra("startTranslation", 0)
                                putExtra("startSeason", 0)
                                putExtra("startEpisode", 0)
                            }
                            context.startActivity(intent)*/

                            val intent = Intent(context, PlayerCollapseActivity::class.java).apply {
                                putExtra("movieId", movie.kinopoiskId.toString())
                                putExtra("type", movie.type)
                                putExtra("startTranslation", 0)
                                putExtra("startSeason", 0)
                                putExtra("startEpisode", 0)
                            }
                            context.startActivity(intent)


                        }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp)) {

                            Icon(Icons.Default.PlayArrow, contentDescription = "Смотреть", modifier = Modifier.size(16.dp))
                            Text("Смотреть")

                        }
                    }

                    // Описание
                    movie.description?.let {
                        item {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                lineHeight = 22.sp,
                                maxLines = 15,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    // Секции (Похожие, Сиквелы, Приквелы)
                    if (similarMovies.isNotEmpty()) {
                        item {
                            MovieStrip(
                                title = "Похожие",
                                movies = similarMovies,
                                onMovieClick = { id ->
                                    navController.navigate(
                                        Screen.MovieDetails.createRoute(id)
                                    )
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
                                    navController.navigate(
                                        Screen.MovieDetails.createRoute(id)
                                    )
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
                                    navController.navigate(
                                        Screen.MovieDetails.createRoute(id)
                                    )
                                }
                            )
                        }
                    }

                    // Факты
                    if (factItems.isNotEmpty()) {
                        item {
                            FactsSection(
                                facts = factItems,
                                maxVisible = 3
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