package com.alaka_ala.flora.ui.tv.screens.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.viewmodels.main.HomeSection
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.UiState
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.LocalExtendedColors

@Composable
fun TvMainScreen(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val state by viewModel.sections.collectAsState()

    when (val s = state) {
        is UiState.Loading -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = s.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadHomeData(true) }) {
                        Text("Повторить")
                    }
                }
            }
        }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(start = 24.dp, end = 48.dp, top = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(40.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            ) {
                items(s.data) { section ->
                    TvSection(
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
fun TvSection(
    section: HomeSection,
    onMovieClick: (Int) -> Unit,
    onMoreClick: () -> Unit
) {
    var isRowFocused by remember { mutableStateOf(false) }

    Column {
        Box(
            modifier = Modifier.padding(start = 16.dp, bottom = 16.dp)
        ) {
            Text(
                text = section.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isRowFocused) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onBackground
                    }
                )
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .onFocusChanged { isRowFocused = it.hasFocus }
        ) {
            items(section.movies) { movie ->
                TvMovieCard(movie) {
                    movie.kinopoiskId?.let(onMovieClick)
                }
            }

            // Кнопка «Больше» в конце списка
            item(key = "more_${section.title}") {
                TvMoreButton(
                    label = "Больше",
                    onClick = onMoreClick
                )
            }
        }
    }
}

@Composable
fun TvMoreButton(label: String, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(180),
        label = "moreScale"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
        },
        animationSpec = tween(180),
        label = "moreBorder"
    )

    val bgColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(180),
        label = "moreBg"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.onBackground
        },
        animationSpec = tween(180),
        label = "moreContent"
    )

    Box(
        modifier = Modifier
            .width(200.dp)
            .height(300.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(180.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .selectable(
                    selected = isFocused,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (isFocused) 16.dp else 6.dp,
                    shape = RoundedCornerShape(16.dp),
                    clip = false
                )
                .clip(RoundedCornerShape(16.dp))
                .background(bgColor)
                .border(
                    width = if (isFocused) 3.dp else 1.dp,
                    color = borderColor,
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "→",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = contentColor
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = contentColor
                )
            }
        }
    }
}

@Composable
fun TvMovieCard(movie: MovieDetailsData, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.10f else 1f,
        animationSpec = tween(180),
        label = "cardScale"
    )

    val shadowElevation by animateDpAsState(
        targetValue = if (isFocused) 16.dp else 8.dp,
        animationSpec = tween(180),
        label = "cardShadow"
    )

    Box(
        modifier = Modifier
            .width(224.dp)
            .height(340.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(200.dp)
                .height(300.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .selectable(
                    selected = isFocused,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(shadowElevation, RoundedCornerShape(12.dp), clip = false)
                .clip(RoundedCornerShape(12.dp))
        ) {
            val posterUrl = movie.posterUrlPreview ?: movie.posterUrl ?: movie.coverUrl

            AsyncImage(
                model = posterUrl,
                contentDescription = movie.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f))
                        )
                    )
            )

            if (isFocused) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 3.dp,
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(12.dp)
                        )
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 16.dp)
            ) {
                Text(
                    text = movie.nameRu ?: movie.nameOriginal ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = movie.year ?: "",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    movie.ratingKinopoisk?.let {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "★ %.1f".format(it),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = LocalExtendedColors.current.ratingGold
                        )
                    }
                }
            }
        }
    }
}