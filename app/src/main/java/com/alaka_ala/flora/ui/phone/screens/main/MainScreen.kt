package com.alaka_ala.flora.ui.phone.screens.main

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.alaka_ala.flora.domain.player.PlayerSourceId
import com.alaka_ala.flora.domain.player.PlayerSourceRegistry
import com.alaka_ala.flora.domain.profile.playback.PlaybackProgress
import com.alaka_ala.flora.ui.viewmodel.main.HomeSection
import com.alaka_ala.flora.ui.viewmodel.main.MainViewModel
import com.alaka_ala.flora.ui.viewmodel.main.UiState
import com.alaka_ala.flora.ui.common.homeGreeting
import com.alaka_ala.flora.ui.common.movieMetaLine
import com.alaka_ala.flora.ui.common.resumeLabel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.phone.screens.player.PlayerActivity
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors

// Чуть крупнее прежних — постеры стали главным визуальным акцентом главной.
private val CardWidth = 128.dp
private val CardHeight = 192.dp // 128 * 3 / 2

// Ограничение количества фильмов в одной секции.
private const val MAX_MOVIES_PER_SECTION = 15

@Composable
fun MainScreen(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val state by viewModel.sections.collectAsState()
    val recentProgress by viewModel.recentProgress.collectAsState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val resources = LocalResources.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Мягкий цветовой ореол в верхней части экрана.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        when (val s = state) {
            is UiState.Loading -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }

            is UiState.Error -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = stringResource(s.messageRes), color = colors.error)
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { viewModel.loadHomeData(true) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            )
                        ) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
            }

            is UiState.Success -> {
                val featured = s.data.firstOrNull()?.movies?.firstOrNull()
                val greeting = homeGreeting()
                val continueProgress = recentProgress.firstOrNull()

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                    contentPadding = PaddingValues(top = 14.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp)
                ) {
                    item(key = "home_header", contentType = "header") {
                        HomeHeader(greeting = greeting)
                    }

                    if (continueProgress != null) {
                        item(
                            key = "home_continue_${continueProgress.movieId}",
                            contentType = "continue"
                        ) {
                            ContinueWatchingPhone(
                                progress = continueProgress,
                                onClick = {
                                    val source = PlayerSourceRegistry.find(
                                        PlayerSourceId(continueProgress.sourceId)
                                    )?.id ?: PlayerSourceRegistry.default.id
                                    context.startActivity(
                                        PlayerActivity.intent(
                                            context = context,
                                            source = source,
                                            movieId = continueProgress.movieId,
                                            type = continueProgress.type,
                                            resume = continueProgress.toResume(),
                                            title = continueProgress.title,
                                            posterUrl = continueProgress.posterUrl,
                                        )
                                    )
                                },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

                    if (featured != null) {
                        item(key = "home_featured", contentType = "featured") {
                            HomeHeroCard(
                                movie = featured,
                                onClick = {
                                    featured.kinopoiskId?.let { id ->
                                        navController.navigate(
                                            Screen.MovieDetails.createRoute(id)
                                        )
                                    }
                                },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }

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
                                    Screen.CollectionMovies.createRoute(
                                        section.id,
                                        resources.getString(section.titleRes),
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingPhone(
    progress: PlaybackProgress,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    val resources = LocalResources.current

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.clip(shape)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, top = 8.dp, end = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = progress.posterUrl,
                    contentDescription = progress.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 32.dp, height = 44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceVariant)
                )

                Spacer(Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.profile_continue),
                        color = colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = progress.title.ifBlank { stringResource(R.string.profile_film_untitled) },
                        color = colors.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = progress.resumeLabel(resources),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.home_continue_watching),
                        tint = colors.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (progress.progressFraction > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.primary.copy(alpha = 0.12f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.progressFraction)
                            .fillMaxHeight()
                            .background(colors.primary.copy(alpha = 0.7f))
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(greeting: String) {
    val colors = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = greeting.uppercase(),
                color = colors.primary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.8.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_title_phone),
                color = colors.onBackground,
                fontSize = 26.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_subtitle_phone),
                color = colors.onSurfaceVariant,
                fontSize = 13.sp
            )
        }

        Spacer(Modifier.width(12.dp))

        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(colors.primary, colors.secondary)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "F",
                color = colors.onPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black
            )
        }
    }
}

@Composable
private fun HomeHeroCard(
    movie: MovieDetailsData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val resources = LocalResources.current
    val metaLine = movieMetaLine(movie, resources)

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(236.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 10.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
        ) {
            AsyncImage(
                model = movie.coverUrl ?: movie.posterUrl ?: movie.posterUrlPreview,
                contentDescription = movie.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.58f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.36f to Color.Transparent,
                            0.72f to Color.Black.copy(alpha = 0.55f),
                            1f to Color.Black.copy(alpha = 0.93f)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.home_choice_eyebrow),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, bottom = 16.dp)
            ) {
                Text(
                    text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                        ?: stringResource(R.string.profile_value_empty),
                    color = Color.White,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (movie.ratingKinopoisk != null || metaLine.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        movie.ratingKinopoisk?.let { rating ->
                            Text(
                                text = "★",
                                color = LocalExtendedColors.current.ratingGold,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "%.1f".format(rating),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (metaLine.isNotEmpty()) {
                                Spacer(Modifier.width(10.dp))
                            }
                        }

                        if (metaLine.isNotEmpty()) {
                            Text(
                                text = metaLine,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 15.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.action_more),
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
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
    val colors = MaterialTheme.colorScheme

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onMoreClick() }
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.primary)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(section.titleRes),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = colors.surfaceVariant.copy(alpha = 0.55f),
                contentColor = colors.primary,
                border = BorderStroke(
                    width = 1.dp,
                    color = colors.outlineVariant.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.action_all),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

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
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(CardWidth)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.2f),
                            colors.surfaceVariant.copy(alpha = 0.55f)
                        )
                    )
                )
                .border(1.dp, colors.primary.copy(alpha = 0.25f), shape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(23.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.action_watch_all),
                    color = colors.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(R.string.home_more),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 17.sp
            ),
            color = colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = stringResource(R.string.home_in_collection),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
            color = colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
fun MovieCardPhone(movie: MovieDetailsData, onClick: () -> Unit) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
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
                .shadow(6.dp, RoundedCornerShape(14.dp), clip = false)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceVariant)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn
                ?: stringResource(R.string.profile_value_empty),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onBackground,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(3.dp))

        Row(
            modifier = Modifier.height(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            movie.year?.let { year ->
                Text(
                    text = year,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
            }
            movie.ratingKinopoisk?.let { rating ->
                if (movie.year != null) {
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = "★ %.1f".format(rating),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = LocalExtendedColors.current.ratingGold,
                    maxLines = 1
                )
            }
        }
    }
}
