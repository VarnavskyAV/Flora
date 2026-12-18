package com.alaka_ala.flora.ui.tv.screens.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.graphics.TransformOrigin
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
    val keyboard = LocalSoftwareKeyboardController.current

    // TV overscan: держим контент чуть дальше от краёв
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 64.dp, vertical = 40.dp)
    ) {
        SearchBar(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            onSearch = {
                keyboard?.hide()
                viewModel.searchNow()
            }
        )

        Spacer(Modifier.height(28.dp))

        when (val s = state) {
            SearchUiState.Idle -> CenterHint(
                text = "Введите запрос и нажмите «Найти»",
                modifier = Modifier.weight(1f)
            )

            SearchUiState.Loading -> Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                Alignment.Center
            ) {
                CircularProgressIndicator(color = AccentYellow)
            }

            is SearchUiState.Error -> Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(s.message, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = viewModel::searchNow,
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Text("Повторить")
                }
            }

            is SearchUiState.Success -> {
                val films = s.response.films ?: emptyList()
                if (films.isEmpty()) {
                    CenterHint(
                        text = "Ничего не найдено",
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        items(
                            items = films,
                            key = { it.filmId ?: it.hashCode() }
                        ) { film ->
                            TvSearchCard(
                                film = film,
                                enabled = film.filmId != null,
                                onClick = {
                                    film.filmId?.let {
                                        navController.navigate(
                                            Screen.MovieDetails.createRoute(it)
                                        )
                                    }
                                }
                            )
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

    // Автофокус на поле при входе на экран — на TV это удобно для D-pad
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(560.dp)
                .height(60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    if (isFocused) Color.White.copy(alpha = 0.14f)
                    else Color.White.copy(alpha = 0.06f)
                )
                .border(
                    width = 2.dp,
                    color = if (isFocused) AccentYellow else Color.Transparent,
                    shape = RoundedCornerShape(30.dp)
                )
                .padding(horizontal = 22.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = if (isFocused) AccentYellow else TextSecondary
                )
                Spacer(Modifier.width(12.dp))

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
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused },
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Поиск фильмов…",
                                    color = TextSecondary,
                                    fontSize = 18.sp
                                )
                            }
                            innerTextField()
                        }
                    }
                )
            }
        }

        Spacer(Modifier.width(16.dp))

        TvActionButton(
            text = "Найти",
            onClick = {
                keyboard?.hide()
                onSearch()
            }
        )
    }
}

/**
 * Кнопка с явной TV-подсветкой фокуса (D-pad).
 */
@Composable
private fun TvActionButton(
    text: String,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = tween(150),
        label = "btnScale"
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        modifier = Modifier
            .height(60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .onFocusChanged { isFocused = it.isFocused }
            .then(
                if (isFocused) Modifier.border(
                    2.dp, AccentYellow, RoundedCornerShape(30.dp)
                ) else Modifier
            )
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------- Карточка ----------

@Composable
private fun TvSearchCard(
    film: SearchResponseMovieItem,
    enabled: Boolean,
    onClick: () -> Unit
) {
    var isFocused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1f,
        animationSpec = tween(160),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(
                    elevation = if (isFocused) 16.dp else 4.dp,
                    shape = RoundedCornerShape(10.dp),
                    clip = false
                )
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
        Spacer(Modifier.height(8.dp))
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
                Text(
                    it.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Spacer(Modifier.width(6.dp))
            }
        }
    }
}

@Composable
private fun CenterHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), Alignment.Center) {
        Text(text, color = TextSecondary, fontSize = 18.sp)
    }
}