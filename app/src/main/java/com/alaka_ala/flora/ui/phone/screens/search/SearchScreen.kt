package com.alaka_ala.flora.ui.phone.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.data.network.kinopoisk.enums.OrderParam
import com.alaka_ala.flora.data.network.kinopoisk.enums.TypeParam
import com.alaka_ala.flora.data.network.kinopoisk.models.FilteredFilmItem
import com.alaka_ala.flora.domain.viewmodels.search.FilterState
import com.alaka_ala.flora.domain.viewmodels.search.MAX_YEAR
import com.alaka_ala.flora.domain.viewmodels.search.MIN_YEAR
import com.alaka_ala.flora.domain.viewmodels.search.SearchUiState
import com.alaka_ala.flora.domain.viewmodels.search.SearchViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.theme.LocalExtendedColors
import kotlin.math.roundToInt


@Composable
fun SearchScreen(
    navController: NavHostController,
    viewModel: SearchViewModel
) {
    val query by viewModel.query.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val state by viewModel.state.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current

    var showFilters by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    // Автоподгрузка следующей страницы
    LaunchedEffect(listState) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { last ->
                val s = state
                if (last != null && s is SearchUiState.Success &&
                    last >= s.items.lastIndex - 3
                ) {
                    viewModel.loadNextPage()
                }
            }
    }

    // Высота шапки (статус-бар + 56.dp) + зона затухания
    val density = LocalDensity.current
    val statusBarHeightDp = with(density) {
        WindowInsets.statusBars.getTop(this).toDp()
    }
    val headerHeightDp = statusBarHeightDp + 56.dp
    val fadeHeightDp = headerHeightDp + 40.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // ==== Контент идёт от самого верха, под шапку ====
        when (val s = state) {
            SearchUiState.Idle -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Введите запрос или задайте фильтры",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SearchUiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            is SearchUiState.Error -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(12.dp))
                        TextButton(onClick = viewModel::searchNow) {
                            Text(
                                "Повторить",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            is SearchUiState.Success -> {
                if (s.items.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Ничего не найдено",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        // top padding = высота шапки, чтобы первые результаты не прятались под ней
                        contentPadding = PaddingValues(
                            top = headerHeightDp + 8.dp,
                            bottom = 120.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(
                            items = s.items,
                            key = { it.kinopoiskId ?: it.hashCode() }
                        ) { film ->
                            FilteredFilmRow(
                                film = film,
                                enabled = film.kinopoiskId != null,
                                onClick = {
                                    film.kinopoiskId?.let {
                                        keyboard?.hide()
                                        navController.navigate(
                                            Screen.MovieDetails.createRoute(it)
                                        )
                                    }
                                }
                            )
                        }
                        if (s.isLoadingMore) {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // ==== Градиентная шапка (непрозрачная сверху → прозрачная снизу) ====
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(fadeHeightDp)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to MaterialTheme.colorScheme.background,
                            (headerHeightDp / fadeHeightDp).coerceIn(0f, 1f)
                                    to MaterialTheme.colorScheme.background,
                            1.0f to Color.Transparent
                        )
                    )
                )
        )

        // ==== Шапка поверх градиента: кнопка + поле поиска ====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .height(56.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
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

            SearchBar(
                query = query,
                activeFiltersCount = filters.activeFiltersCount,
                onQueryChange = viewModel::onQueryChange,
                onSearch = {
                    keyboard?.hide()
                    viewModel.searchNow()
                },
                onClear = { viewModel.onQueryChange("") },
                onOpenFilters = { showFilters = true },
                modifier = Modifier.weight(1f)
            )
        }
    }

    if (showFilters) {
        FiltersBottomSheet(
            initial = filters,
            onDismiss = { showFilters = false },
            onApply = { newFilters ->
                viewModel.onFiltersChange(newFilters)
                showFilters = false
                keyboard?.hide()
                viewModel.searchNow()
            },
            onReset = {
                viewModel.resetFilters()
                showFilters = false
                viewModel.searchNow()
            }
        )
    }
}

@Composable
private fun SearchBar(
    query: String,
    activeFiltersCount: Int,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                "Поиск фильмов…",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        singleLine = true,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            cursorColor = MaterialTheme.colorScheme.primary
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (query.isNotBlank()) {
                    IconButton(onClick = onClear) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = "Очистить",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                BadgedBox(
                    badge = {
                        if (activeFiltersCount > 0) {
                            Badge {
                                Text(activeFiltersCount.toString())
                            }
                        }
                    }
                ) {
                    IconButton(onClick = onOpenFilters) {
                        Icon(
                            Icons.Default.FilterList,
                            contentDescription = "Фильтры",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    )
}

@Composable
private fun FilteredFilmRow(
    film: FilteredFilmItem,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onClick() }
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
                text = film.nameRu ?: film.nameEn ?: film.nameOriginal ?: "—",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                film.year?.let {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(8.dp))
                }
                film.ratingKinopoisk?.let {
                    Text(
                        text = "★ $it",
                        style = MaterialTheme.typography.labelMedium,
                        color = LocalExtendedColors.current.ratingGold
                    )
                }
            }
            if (film.genres.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = film.genres.mapNotNull { it.genre }.joinToString(", "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FiltersBottomSheet(
    initial: FilterState,
    onDismiss: () -> Unit,
    onApply: (FilterState) -> Unit,
    onReset: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var local by remember(initial) { mutableStateOf(initial) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        )
        {
            Text(
                "Фильтры",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Сортировка
            Text(
                "Сортировка",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrderParam.entries.forEach { p ->
                    FilterChip(
                        selected = local.order == p,
                        onClick = { local = local.copy(order = p) },
                        label = { Text(p.label) }
                    )
                }
            }

            // Тип
            Text(
                "Тип",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                TypeParam.entries.forEach { p ->
                    FilterChip(
                        selected = local.type == p,
                        onClick = { local = local.copy(type = p) },
                        label = { Text(p.label) }
                    )
                }
            }

            // Рейтинг — RangeSlider 0..10 с шагом 1
            Text(
                "Рейтинг: ${local.ratingFrom} — ${local.ratingTo}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            RangeSlider(
                value = local.ratingFrom.toFloat()..local.ratingTo.toFloat(),
                onValueChange = { r ->
                    val from = r.start.roundToInt().coerceIn(0, 10)
                    val to = r.endInclusive.roundToInt().coerceIn(0, 10)
                    local = local.copy(ratingFrom = from, ratingTo = to)
                },
                valueRange = 0f..10f,
                steps = 9, // промежуточные значения 1..9 → шаг 1
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            // Год — RangeSlider MIN_YEAR..MAX_YEAR с шагом 1
            Text(
                "Год: ${local.yearFrom} — ${local.yearTo}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            RangeSlider(
                value = local.yearFrom.toFloat()..local.yearTo.toFloat(),
                onValueChange = { r ->
                    val from = r.start.roundToInt().coerceIn(MIN_YEAR, MAX_YEAR)
                    val to = r.endInclusive.roundToInt().coerceIn(MIN_YEAR, MAX_YEAR)
                    local = local.copy(yearFrom = from, yearTo = to)
                },
                valueRange = MIN_YEAR.toFloat()..MAX_YEAR.toFloat(),
                steps = 0, // слишком много значений для пошагового режима
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f)
                ) { Text("Сбросить") }
                Button(
                    onClick = {
                        val fixed = local.copy(
                            ratingFrom = minOf(local.ratingFrom, local.ratingTo),
                            ratingTo = maxOf(local.ratingFrom, local.ratingTo),
                            yearFrom = minOf(local.yearFrom, local.yearTo),
                            yearTo = maxOf(local.yearFrom, local.yearTo)
                        )
                        onApply(fixed)
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Применить") }
            }
        }
    }
}