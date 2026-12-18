package com.alaka_ala.flora.ui.tv.screens.main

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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.tv.material3.*
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.viewmodels.main.HomeSection
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.UiState
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.*

@Composable
fun TvMainScreen(
    navController: NavHostController,
    viewModel: MainViewModel
) {
    val state by viewModel.sections.collectAsState()

    when (val s = state) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AccentYellow)
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = s.message, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { viewModel.loadHomeData(true) }) { Text("Повторить") }
                }
            }
        }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(start = 24.dp, end = 48.dp, top = 24.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(40.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(s.data) { section ->
                    TvSection(section) { id ->
                        navController.navigate(Screen.MovieDetails.createRoute(id))
                    }
                }
            }
        }
    }
}

@Composable
fun TvSection(section: HomeSection, onMovieClick: (Int) -> Unit) {
    // Фокус строки отслеживаем на самом LazyRow, а не на заголовке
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
                    color = if (isRowFocused) AccentYellow else TextPrimary
                )
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                // hasFocus = true, если фокус у любого дочернего элемента
                .onFocusChanged { isRowFocused = it.hasFocus }
        ) {
            items(section.movies) { movie ->
                TvMovieCard(movie) {
                    movie.kinopoiskId?.let(onMovieClick)
                }
            }
        }
    }
}

@Composable
fun TvMovieCard(movie: MovieDetailsData, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }

    // Плавный scale всей карточки
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.10f else 1f,
        animationSpec = tween(180),
        label = "cardScale"
    )

    // Плавное усиление тени при фокусе
    val shadowElevation by animateDpAsState(
        targetValue = if (isFocused) 16.dp else 8.dp,
        animationSpec = tween(180),
        label = "cardShadow"
    )

    // Внешний Box резервирует место под увеличенную карточку,
    // чтобы соседи не прыгали при фокусе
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
                // 1) Сначала ловим фокус — ДО selectable/clickable
                .onFocusChanged { isFocused = it.isFocused }
                // 2) selectable сам делает элемент фокусируемым и обрабатывает
                //    Enter / D-pad center за ОДНО нажатие (без двойного клика)
                .selectable(
                    selected = isFocused,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                )
                // 3) Масштаб применяем ПОСЛЕ selectable,
                //    чтобы hit-area и фокус не «уезжали»
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(shadowElevation, RoundedCornerShape(12.dp), clip = false)
                .clip(RoundedCornerShape(12.dp))
        ) {
            val posterUrl = movie.coverUrl ?: movie.posterUrl ?: movie.posterUrlPreview

            AsyncImage(
                model = posterUrl,
                contentDescription = movie.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            // Лёгкое затемнение всего постера для читаемости нижнего текста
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

            // === ФОКУС-ИНДИКАТОР ===
            if (isFocused) {
                // Лёгкая белая подсветка
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.08f))
                )
                // Жёлтая рамка — заметный индикатор фокуса на TV
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 3.dp,
                            color = AccentYellow,
                            shape = RoundedCornerShape(12.dp)
                        )
                )
                // Жёлтая полоска-индикатор внизу
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(AccentYellow)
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
                        color = TextSecondary
                    )
                    movie.ratingKinopoisk?.let {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "★ %.1f".format(it),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = RatingGold
                        )
                    }
                }
            }
        }
    }
}