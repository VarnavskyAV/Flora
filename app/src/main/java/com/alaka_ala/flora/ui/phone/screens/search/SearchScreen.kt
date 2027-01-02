package com.alaka_ala.flora.ui.phone.screens.search

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.enums.OrderParam
import com.alaka_ala.flora.data.network.kinopoisk.enums.TypeParam
import com.alaka_ala.flora.data.network.kinopoisk.models.FilteredFilmItem
import com.alaka_ala.flora.ui.viewmodel.search.FilterState
import com.alaka_ala.flora.ui.viewmodel.search.MAX_YEAR
import com.alaka_ala.flora.ui.viewmodel.search.MIN_YEAR
import com.alaka_ala.flora.ui.viewmodel.search.SearchUiState
import com.alaka_ala.flora.ui.viewmodel.search.SearchViewModel
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Поиск для телефона.
 *
 * Шапка (заголовок + строка поиска) сворачивается при прокрутке результатов и
 * возвращается при прокрутке вверх. Когда поле в фокусе, под ним показываются
 * подсказки из истории прошлых запросов. Фокус-обводка полю не добавляется:
 * на телефоне поле выглядит одинаково в любом состоянии.
 */
@Composable
fun SearchScreen(
    navController: NavHostController,
    viewModel: SearchViewModel
) {
    val query by viewModel.query.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val state by viewModel.state.collectAsState()
    val history by viewModel.history.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var showFilters by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val isFieldFocused = remember { mutableStateOf(false) }
    val headerVisible = remember { mutableStateOf(true) }
    val collapsedScroll = remember { mutableFloatStateOf(0f) }
    val collapseThreshold = with(LocalDensity.current) { 40.dp.toPx() }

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

    // Вернуть шапку, когда список доехал до начала.
    LaunchedEffect(listState) {
        snapshotFlow { listState.canScrollBackward }
            .collect { canScrollBackward ->
                if (!canScrollBackward) {
                    headerVisible.value = true
                    collapsedScroll.floatValue = 0f
                }
            }
    }

    val nestedScrollConnection = remember(collapseThreshold) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || isFieldFocused.value) {
                    return Offset.Zero
                }

                val dy = available.y
                if (dy < 0f && !listState.canScrollForward) return Offset.Zero
                if (dy > 0f && !listState.canScrollBackward) {
                    headerVisible.value = true
                    collapsedScroll.floatValue = 0f
                    return Offset.Zero
                }
                if (dy == 0f) return Offset.Zero

                val accumulated = collapsedScroll.floatValue
                if (accumulated != 0f && (accumulated > 0f) != (dy > 0f)) {
                    collapsedScroll.floatValue = 0f
                }
                collapsedScroll.floatValue += dy
                val total = collapsedScroll.floatValue

                if (headerVisible.value && total <= -collapseThreshold) {
                    headerVisible.value = false
                    collapsedScroll.floatValue = 0f
                } else if (!headerVisible.value && total >= collapseThreshold) {
                    headerVisible.value = true
                    collapsedScroll.floatValue = 0f
                }
                return Offset.Zero
            }
        }
    }

    val trimmedQuery = query.trim()
    val historySuggestions = remember(history, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            history
        } else {
            history.filter { it.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val showSuggestions = isFieldFocused.value &&
            (trimmedQuery.isNotEmpty() || history.isNotEmpty())

    BackHandler(enabled = showSuggestions) {
        keyboard?.hide()
        focusManager.clearFocus()
        isFieldFocused.value = false
    }

    val submitSearch: () -> Unit = {
        keyboard?.hide()
        focusManager.clearFocus()
        isFieldFocused.value = false
        scope.launch { listState.scrollToItem(0) }
        viewModel.searchNow()
    }

    val pickHistory: (String) -> Unit = { suggestion ->
        viewModel.onQueryChange(suggestion)
        submitSearch()
    }

    val openMovie: (Int) -> Unit = { movieId ->
        keyboard?.hide()
        focusManager.clearFocus()
        isFieldFocused.value = false
        navController.navigate(Screen.MovieDetails.createRoute(movieId))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(nestedScrollConnection)
    ) {
        // Мягкий градиент от самого верха экрана, включая область статус-бара.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f),
                            Color.Transparent
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            AnimatedVisibility(
                visible = headerVisible.value,
                enter = expandVertically(animationSpec = tween(200)) +
                        fadeIn(animationSpec = tween(160)),
                exit = shrinkVertically(animationSpec = tween(200)) +
                        fadeOut(animationSpec = tween(120))
            ) {
                SearchHeader(
                    query = query,
                    activeFiltersCount = filters.activeFiltersCount,
                    onQueryChange = viewModel::onQueryChange,
                    onSearch = submitSearch,
                    onClear = { viewModel.onQueryChange("") },
                    onOpenFilters = { showFilters = true },
                    onFocusChanged = { isFieldFocused.value = it }
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (showSuggestions) {
                    SearchSuggestions(
                        query = trimmedQuery,
                        suggestions = historySuggestions,
                        onSearchQuery = submitSearch,
                        onPickSuggestion = pickHistory,
                        onRemoveSuggestion = viewModel::removeHistoryQuery,
                        onClearHistory = viewModel::clearHistory
                    )
                } else {
                    SearchContent(
                        state = state,
                        listState = listState,
                        onRetry = submitSearch,
                        onMovieClick = openMovie
                    )
                }
            }
        }
    }

    if (showFilters) {
        FiltersBottomSheet(
            initial = filters,
            onDismiss = { showFilters = false },
            onApply = { newFilters ->
                viewModel.onFiltersChange(newFilters)
                showFilters = false
                submitSearch()
            },
            onReset = {
                viewModel.resetFilters()
                showFilters = false
                submitSearch()
            }
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Шапка с поиском
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SearchHeader(
    query: String,
    activeFiltersCount: Int,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onOpenFilters: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
    ) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold
            ),
            color = colors.onBackground
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = stringResource(R.string.search_subtitle),
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
            color = colors.onSurfaceVariant
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                onClear = onClear,
                onFocusChanged = onFocusChanged,
                modifier = Modifier.weight(1f)
            )
            FilterButton(
                activeFiltersCount = activeFiltersCount,
                onClick = onOpenFilters
            )
        }
    }
}

@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(focused) {
        onFocusChanged(focused)
    }

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(
                stringResource(R.string.search_hint),
                color = colors.onSurfaceVariant
            )
        },
        leadingIcon = {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (query.isNotBlank()) {
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Default.Clear,
                        contentDescription = stringResource(R.string.action_clear),
                        tint = colors.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(22.dp),
        // Фокус на телефоне визуально не отличается от обычного состояния.
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface.copy(alpha = 0.86f),
            unfocusedContainerColor = colors.surface.copy(alpha = 0.86f),
            disabledContainerColor = colors.surface.copy(alpha = 0.86f),
            errorContainerColor = colors.surface.copy(alpha = 0.86f),
            focusedBorderColor = colors.outlineVariant.copy(alpha = 0.55f),
            unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.55f),
            disabledBorderColor = colors.outlineVariant.copy(alpha = 0.55f),
            errorBorderColor = colors.outlineVariant.copy(alpha = 0.55f),
            focusedTextColor = colors.onSurface,
            unfocusedTextColor = colors.onSurface,
            focusedPlaceholderColor = colors.onSurfaceVariant,
            unfocusedPlaceholderColor = colors.onSurfaceVariant,
            focusedLeadingIconColor = colors.onSurfaceVariant,
            unfocusedLeadingIconColor = colors.onSurfaceVariant,
            focusedTrailingIconColor = colors.onSurfaceVariant,
            unfocusedTrailingIconColor = colors.onSurfaceVariant,
            cursorColor = colors.primary
        ),
        interactionSource = interactionSource,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() })
    )
}

@Composable
private fun FilterButton(
    activeFiltersCount: Int,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val active = activeFiltersCount > 0

    BadgedBox(
        badge = {
            if (active) {
                Badge(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ) {
                    Text(activeFiltersCount.toString())
                }
            }
        }
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = if (active) {
                colors.primary.copy(alpha = 0.16f)
            } else {
                colors.surface.copy(alpha = 0.86f)
            },
            contentColor = if (active) colors.primary else colors.onSurfaceVariant,
            border = BorderStroke(
                width = 1.dp,
                color = if (active) {
                    colors.primary.copy(alpha = 0.35f)
                } else {
                    colors.outlineVariant.copy(alpha = 0.55f)
                }
            )
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.content_desc_filters),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Подсказки из истории поиска
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SearchSuggestions(
    query: String,
    suggestions: List<String>,
    onSearchQuery: () -> Unit,
    onPickSuggestion: (String) -> Unit,
    onRemoveSuggestion: (String) -> Unit,
    onClearHistory: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (query.isNotBlank()) {
            item(key = "search_current_query") {
                Surface(
                    onClick = onSearchQuery,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.primary,
                    border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.25f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.search_submit, query),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (suggestions.isNotEmpty()) {
            item(key = "history_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.search_recent),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = colors.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onClearHistory) {
                        Text(stringResource(R.string.action_clear))
                    }
                }
            }

            items(
                items = suggestions,
                key = { suggestion -> suggestion }
            ) { suggestion ->
                HistorySuggestionRow(
                    text = suggestion,
                    onClick = { onPickSuggestion(suggestion) },
                    onRemove = { onRemoveSuggestion(suggestion) }
                )
            }
        }
    }
}

@Composable
private fun HistorySuggestionRow(
    text: String,
    onClick: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface.copy(alpha = 0.55f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.content_desc_remove_query),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Состояния выдачи
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun SearchContent(
    state: SearchUiState,
    listState: LazyListState,
    onRetry: () -> Unit,
    onMovieClick: (Int) -> Unit,
) {
    when (state) {
        SearchUiState.Idle -> SearchPlaceholder()
        SearchUiState.Loading -> SearchLoading()
        is SearchUiState.Error -> SearchError(
            message = stringResource(state.messageRes),
            onRetry = onRetry
        )
        is SearchUiState.Success -> {
            if (state.items.isEmpty()) {
                SearchEmpty()
            } else {
                SearchResults(
                    state = state,
                    listState = listState,
                    onMovieClick = onMovieClick
                )
            }
        }
    }
}

@Composable
private fun SearchPlaceholder() {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.search_idle_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.search_idle_desc),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp
            ),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchLoading() {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = colors.primary)
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.search_loading),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SearchError(
    message: String,
    onRetry: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.error,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            )
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
private fun SearchEmpty() {
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = colors.primary.copy(alpha = 0.8f),
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.search_empty_title),
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.search_empty_desc),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 20.sp
            ),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchResults(
    state: SearchUiState.Success,
    listState: LazyListState,
    onMovieClick: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 6.dp,
            bottom = 120.dp
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = state.items,
            key = { film -> film.kinopoiskId ?: film.hashCode() }
        ) { film ->
            FilteredFilmRow(
                film = film,
                enabled = film.kinopoiskId != null,
                onClick = {
                    film.kinopoiskId?.let(onMovieClick)
                }
            )
        }
        if (state.isLoadingMore) {
            item(key = "loading_more") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
        }
    }
}

@Composable
private fun FilteredFilmRow(
    film: FilteredFilmItem,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface.copy(alpha = 0.62f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = film.posterUrlPreview ?: film.posterUrl,
                contentDescription = film.nameRu,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 64.dp, height = 94.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceVariant)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = film.nameRu ?: film.nameEn ?: film.nameOriginal ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    film.year?.let {
                        Text(
                            text = it.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    film.ratingKinopoisk?.let {
                        Text(
                            text = "★",
                            style = MaterialTheme.typography.labelMedium,
                            color = LocalExtendedColors.current.ratingGold
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "%.1f".format(it),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = LocalExtendedColors.current.ratingGold
                        )
                    }
                }
                if (film.genres.isNotEmpty()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = film.genres.mapNotNull { it.genre }.joinToString(", "),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Фильтры
// ─────────────────────────────────────────────────────────────────────────────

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
                stringResource(R.string.filter_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Сортировка
            Text(
                stringResource(R.string.filter_sort),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OrderParam.entries.forEach { p ->
                    FilterChip(
                        selected = local.order == p,
                        onClick = { local = local.copy(order = p) },
                        label = { Text(stringResource(p.labelRes)) }
                    )
                }
            }

            // Тип
            Text(
                stringResource(R.string.filter_type),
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
                        label = { Text(stringResource(p.labelRes)) }
                    )
                }
            }

            // Рейтинг — RangeSlider 0..10 с шагом 1
            Text(
                stringResource(R.string.search_filter_rating_range, local.ratingFrom, local.ratingTo),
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
                stringResource(R.string.search_filter_year_range, local.yearFrom, local.yearTo),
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
                ) { Text(stringResource(R.string.action_reset)) }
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
                ) { Text(stringResource(R.string.action_apply)) }
            }
        }
    }
}
