package com.alaka_ala.flora.ui.phone.screens.details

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.alaka_ala.flora.ui.theme.AccentYellow
import com.alaka_ala.flora.ui.theme.MatteBlack
import com.alaka_ala.flora.ui.theme.RatingGold
import com.alaka_ala.flora.ui.theme.TextSecondary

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

            Box(modifier = Modifier
                .fillMaxSize()
                .background(MatteBlack)) {

                // ==== ФОНОВЫЙ ПОСТЕР С БЛЮРОМ ====
                Box(modifier = Modifier
                    .fillMaxWidth()
                    .height(400.dp)) {
                    AsyncImage(
                        model = movie.coverUrl ?: movie.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(24.dp) // Размытие фона
                    )
                    // Градиент, чтобы плавно переходило в черный фон
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MatteBlack.copy(alpha = 0.8f),
                                        MatteBlack
                                    )
                                )
                            )
                    )
                }

                // Кнопка Назад (плавающая)
                IconButton(
                    onClick = { navController.popBackStack() },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .statusBarsPadding() // ✅ Кнопка будет под иконками (не наезжая на них)
                        .padding(top = 8.dp, start = 16.dp) // Небольшой отступ от статус-бара
                        .zIndex(1f)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = Color.White
                    )
                }



                val isBookmarked by viewModel.isBookmarked.collectAsState()

                // внутри Success, когда movie уже есть:
                LaunchedEffect(movie.kinopoiskId) {
                    movie.kinopoiskId?.let { viewModel.checkBookmark(it) }
                }

                // кнопка:
                IconButton(
                    onClick = { viewModel.toggleBookmark(movie) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 8.dp, end = 16.dp)
                        .zIndex(1f)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.favorite),
                        contentDescription = if (isBookmarked) "Убрать из избранного" else "Добавить в избранное",
                        tint = if (isBookmarked) AccentYellow else Color.White
                    )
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
                            // Постер слева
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

                            // Инфо справа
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
                                    color = Color.White
                                )

                                Spacer(Modifier.height(8.dp))

                                // Год и рейтинг
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    movie.year?.let {
                                        Text(it, color = TextSecondary, fontSize = 14.sp)
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    movie.ratingKinopoisk?.let {
                                        Box(
                                            modifier = Modifier
                                                .background(
                                                    Color.White.copy(alpha = 0.1f),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                "★ %.1f".format(it),
                                                color = RatingGold,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Описание
                    movie.description?.let {
                        item {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f),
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
                                        Screen.MovieDetails.createRoute(
                                            id
                                        )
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
                                        Screen.MovieDetails.createRoute(
                                            id
                                        )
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
                                        Screen.MovieDetails.createRoute(
                                            id
                                        )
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
                                maxVisible = 3 // На телефоне 3 факта за глаза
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

