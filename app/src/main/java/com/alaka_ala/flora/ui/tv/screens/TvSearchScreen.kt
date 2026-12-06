package com.alaka_ala.flora.ui.tv.screens.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.tv.material3.*
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.models.SearchResponseMovieItem
import com.alaka_ala.flora.domain.viewmodels.search.SearchUiState
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.AccentYellow
import com.alaka_ala.flora.ui.theme.TextPrimary
import com.alaka_ala.flora.ui.theme.TextSecondary

@Composable
fun TvSearchScreen(
    navController: NavHostController,
    viewModel: SearchViewModel
) {
    val query by viewModel.query.collectAsState()
    val state by viewModel.state.collectAsState()

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black) // или MaterialTheme.colorScheme.background
            .imePadding()            // чтобы клавиатура не перекрывала поле
            .padding(horizontal = 48.dp, vertical = 32.dp)
    ) {
        SearchBar(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            onSearch = { viewModel.searchNow() }
        )

        Spacer(Modifier.height(28.dp))

        when (val s = state) {
            SearchUiState.Idle -> CenterHint("Введите запрос и нажмите «Найти»")
            SearchUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                CircularProgressIndicator(color = AccentYellow)
            }
            is SearchUiState.Error -> CenterHint(s.message)
            is SearchUiState.Success -> {
                val films = s.response.films ?: emptyList()
                if (films.isEmpty()) {
                    CenterHint("Ничего не найдено")
                } else {
                    // Компактный грид: фиксированное число колонок под TV
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        items(films) { film ->
                            TvSearchCard(film) {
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

// ---------- Строка поиска ----------

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(520.dp)
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(if (isFocused) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.06f))
                .border(
                    width = 2.dp,
                    color = if (isFocused) AccentYellow else Color.Transparent,
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isFocused) AccentYellow else TextSecondary
                )
                Spacer(Modifier.width(12.dp))

                Box(Modifier.weight(1f)) {
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = TextStyle(
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(AccentYellow),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            onSearch()
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .onFocusChanged {
                                isFocused = it.isFocused
                                if (it.isFocused) {
                                    // на TV показываем клавиатуру только когда реально фокус
                                    keyboard?.show()
                                }
                            }
                    )
                    if (query.isBlank()) {
                        Text("Поиск фильмов…", color = TextSecondary, fontSize = 18.sp)
                    }
                }
            }
        }

        Spacer(Modifier.width(16.dp))

        // Явная кнопка «Найти» — надёжнее debounce на TV
        Button(
            onClick = {
                keyboard?.hide()
                onSearch()
            },
            shape = RoundedCornerShape(28.dp)
        ) {
            Text("Найти")
        }
    }
}

// ---------- Карточка ----------

@Composable
private fun TvSearchCard(film: SearchResponseMovieItem, onClick: () -> Unit) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(160),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(if (isFocused) 14.dp else 4.dp, RoundedCornerShape(10.dp), clip = false)
                .clip(RoundedCornerShape(10.dp))
        ) {
            AsyncImage(
                model = film.posterUrlPreview ?: film.posterUrl,
                contentDescription = film.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isFocused) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .border(3.dp, AccentYellow, RoundedCornerShape(10.dp))
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = film.nameRu ?: film.nameEn ?: "—",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = TextPrimary,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            film.year?.let {
                Text(it.toString(), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun CenterHint(text: String) {
    Box(Modifier.fillMaxSize(), Alignment.Center) {
        Text(text, color = TextSecondary)
    }
}