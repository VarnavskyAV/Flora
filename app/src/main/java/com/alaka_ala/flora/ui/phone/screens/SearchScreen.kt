package com.alaka_ala.flora.ui.phone.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.SearchResponseMovieItem
import com.alaka_ala.flora.domain.viewmodels.search.SearchUiState
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.AccentYellow
import com.alaka_ala.flora.ui.theme.TextSecondary

@Composable
fun SearchScreen(
    navController: NavHostController,
    viewModel: SearchViewModel
) {
    val query by viewModel.query.collectAsState()
    val state by viewModel.state.collectAsState()

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            placeholder = { Text("Поиск фильмов…") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            trailingIcon = {
                if (query.isNotBlank()) {
                    TextButton(onClick = viewModel::searchNow) { Text("Найти") }
                }
            }
        )

        when (val s = state) {
            SearchUiState.Idle -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Введите запрос", color = TextSecondary)
                }
            }

            SearchUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentYellow)
                }
            }

            is SearchUiState.Error -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(s.message, color = MaterialTheme.colorScheme.error)
                }
            }

            is SearchUiState.Success -> {
                val films = s.response.films ?: emptyList()
                if (films.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Ничего не найдено", color = TextSecondary)
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(films) { film ->
                            SearchResultRowPhone(film) {
                                film.filmId?.let {
                                    navController.navigate(Screen.MovieDetails.createRoute(it))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRowPhone(
    film: SearchResponseMovieItem,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = film.posterUrlPreview ?: film.posterUrl,
            contentDescription = film.nameRu,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(width = 70.dp, height = 100.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = film.nameRu ?: film.nameEn ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                film.year?.let {
                    Text(it.toString(), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Spacer(Modifier.width(8.dp))
                }
            }
        }
    }
}