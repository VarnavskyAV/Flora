package com.alaka_ala.flora.ui.phone.screens.details

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import com.alaka_ala.flora.data.network.kinopoisk.models.SequelsApiResponse
import com.alaka_ala.flora.data.network.kinopoisk.models.SimilarItem
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.playback.PlaybackProgress
import com.alaka_ala.flora.domain.viewmodels.details.DetailsUiState
import com.alaka_ala.flora.domain.viewmodels.details.MovieDetailsViewModel
import com.alaka_ala.flora.domain.viewmodels.details.SectionState
import com.alaka_ala.flora.ui.common.FactsSection
import com.alaka_ala.flora.ui.common.MovieStrip
import com.alaka_ala.flora.ui.common.StripMovie
import com.alaka_ala.flora.ui.common.movieMetaLine
import com.alaka_ala.flora.ui.common.resumeLabel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.player.PlayerActivity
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
            val savedProgress by viewModel.playbackProgress.collectAsState()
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
                        PlayerActivity.intent(
                            context = context,
                            source = source,
                            movieId = id.toString(),
                            type = movie.type,
                            resume = point?.toResume(),
                            // Без явной точки «Смотреть» начинает с начала,
                            // а не подхватывает последнюю позицию из базы.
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
            val metaLine = movieMetaLine(movie)

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background)
            ) {
                // Мягкий размытый фон, который растворяется в цвет темы.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                ) {
                    AsyncImage(
                        model = movie.coverUrl ?: movie.posterUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(18.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        background.copy(alpha = 0.3f),
                                        Color.Transparent,
                                        background.copy(alpha = 0.72f),
                                        background
                                    )
                                )
                            )
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    // Оставляем воздух над постером, чтобы была видна обложка.
                    item { Spacer(Modifier.height(176.dp)) }

                    // Постер + название + метаданные + компактные действия.
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AsyncImage(
                                    model = movie.posterUrl ?: movie.posterUrlPreview,
                                    contentDescription = movie.nameRu,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .width(116.dp)
                                        .aspectRatio(2f / 3f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .align(Alignment.CenterVertically)
                                ) {
                                    Text(
                                        text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                                        ?: "—",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 23.sp,
                                            lineHeight = 27.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    movie.ratingKinopoisk?.let { rating ->
                                        PhoneRatingChip(rating = rating)
                                    }

                                    if (movie.ratingKinopoisk != null && metaLine.isNotEmpty()) {
                                        Spacer(Modifier.height(6.dp))
                                    }

                                    if (metaLine.isNotEmpty()) {
                                        Text(
                                            text = metaLine,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 13.sp,
                                            lineHeight = 18.sp,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(18.dp))

                            // Основное действие и избранное. Если фильм уже
                            // начинали, основным становится «Продолжить».
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    onClick = { launchMovie(resumePoint) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(56.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    shadowElevation = 8.dp
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (resumePoint != null) "Продолжить" else "Смотреть",
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1
                                        )
                                    }
                                }

                                if (resumePoint != null) {
                                    Surface(
                                        onClick = { launchMovie(null) },
                                        modifier = Modifier.size(56.dp),
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        ),
                                        shadowElevation = 2.dp
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Replay,
                                                contentDescription = "Смотреть сначала",
                                                modifier = Modifier.size(23.dp)
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = { viewModel.toggleBookmark(movie) },
                                    modifier = Modifier
                                        .size(56.dp)
                                        .semantics { selected = isBookmarked },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isBookmarked) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                                    },
                                    contentColor = if (isBookmarked) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isBookmarked) {
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        }
                                    ),
                                    shadowElevation = 2.dp
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isBookmarked) {
                                                Icons.Filled.Favorite
                                            } else {
                                                Icons.Outlined.FavoriteBorder
                                            },
                                            contentDescription = if (isBookmarked) {
                                                "Убрать из избранного"
                                            } else {
                                                "Добавить в избранное"
                                            },
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                            }

                            if (resumePoint != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = resumePoint.resumeLabel(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(7.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.72f)
                                            .height(3.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                            )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(resumePoint.progressFraction)
                                                .height(3.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Описание
                    if (description != null) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Text(
                                    text = "О фильме",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = description,
                                    fontSize = 15.sp,
                                    lineHeight = 23.sp,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                                    maxLines = 15,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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

                // Фиксированная кнопка возврата поверх прокручиваемого контента.
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .zIndex(1f)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    background.copy(alpha = 0.9f),
                                    background.copy(alpha = 0.45f),
                                    Color.Transparent
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp)
                ) {
                    Surface(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        ),
                        shadowElevation = 6.dp
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Назад",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneRatingChip(rating: Double) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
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
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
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
