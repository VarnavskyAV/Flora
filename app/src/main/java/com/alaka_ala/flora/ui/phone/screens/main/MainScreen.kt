package com.alaka_ala.flora.ui.phone.screens.main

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.MovieDetailsData
import com.alaka_ala.flora.domain.viewmodels.main.HomeSection
import com.alaka_ala.flora.domain.viewmodels.main.MainViewModel
import com.alaka_ala.flora.domain.viewmodels.main.UiState
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.AccentYellow
import com.alaka_ala.flora.ui.theme.TextSecondary

@Composable
fun MainScreen(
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
                    Button(onClick = { viewModel.loadHomeData(true) }) {
                        Text("Повторить")
                    }
                }
            }
        }
        is UiState.Success -> {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(s.data) { section ->
                    SectionPhone(section) { id ->
                        navController.navigate(Screen.MovieDetails.createRoute(id))
                    }
                }
            }
        }
    }
}

@Composable
fun SectionPhone(section: HomeSection, onMovieClick: (Int) -> Unit) {
    Column(modifier = Modifier.padding(top = 32.dp)) {
        Text(
            text = section.title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(section.movies) { movie ->
                MovieCardPhone(movie) {
                    movie.kinopoiskId?.let(onMovieClick)
                }
            }
        }
    }
}

@Composable
fun MovieCardPhone(movie: MovieDetailsData, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(130.dp) // Фиксированная ширина
            .clickable { onClick() }
    ) {
        // Постер с фиксированным соотношением сторон
        AsyncImage(
            model = movie.posterUrlPreview ?: movie.posterUrl,
            contentDescription = movie.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f) // Стандартное соотношение постера
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )

        Spacer(Modifier.height(6.dp))

        // Название: строго 2 строки (или 1, если хочешь жёстче)
        Text(
            text = movie.nameRu ?: movie.nameOriginal ?: movie.nameEn ?: "—",
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2, // или 1
            minLines = 2, // ВАЖНО: резервирует 2 строки, даже если текст короткий
            overflow = TextOverflow.Ellipsis
        )

        // Год: фиксированная высота
        Text(
            text = movie.year ?: " ",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1
        )
    }
}