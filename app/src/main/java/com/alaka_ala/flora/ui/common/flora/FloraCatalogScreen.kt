package com.alaka_ala.flora.ui.common.flora

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.catalog.FloraCatalogCollection
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.domain.catalog.FloraFilmFilter
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.viewmodel.flora.FloraCatalogUiState
import com.alaka_ala.flora.ui.viewmodel.flora.FloraCatalogViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class FloraLandingTarget {
    SPOTLIGHT,
    OVERVIEW_ACTION,
    SEARCH,
}

/**
 * Дополнительный каталог Flora.
 *
 * Экран состоит из двух уровней:
 *  * «Обзор» — витрина и горизонтальные ленты подборок;
 *  * «Все / Фильмы / Сериалы» — поиск и адаптивная сетка каталога.
 *
 * На ТВ стартовый фокус ставится на витрину (или на поиск), а переключение
 * разделов идёт только по D-pad. Горизонтальные ленты не вложены в
 * вертикальный скролл, поэтому пульт не «проваливается» в раскрывающиеся блоки.
 */
@Composable
fun FloraCatalogScreen(
    navController: NavHostController,
    viewModel: FloraCatalogViewModel,
    isTv: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    var selectedTab by rememberSaveable { mutableStateOf(FloraTab.OVERVIEW) }
    var selectedFilm by remember { mutableStateOf<FloraCatalogFilm?>(null) }

    // Верхняя панель живёт отдельно от прокручиваемого контента, поэтому
    // направление скролла ловим через nested scroll, не меняя логику списков.
    val headerVisible = remember { mutableStateOf(true) }
    val headerHasFocus = remember { mutableStateOf(false) }
    val headerScrollAccumulator = remember { FloatArray(1) }
    val density = LocalDensity.current
    val hideThresholdPx = with(density) {
        if (isTv) 30.dp.toPx() else 40.dp.toPx()
    }
    val showThresholdPx = with(density) {
        if (isTv) 18.dp.toPx() else 24.dp.toPx()
    }
    val headerAutoHideConnection = remember(hideThresholdPx, showThresholdPx) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                // Не прячем панель, пока на ней стоит фокус с пульта.
                if (headerHasFocus.value) {
                    headerScrollAccumulator[0] = 0f
                    return Offset.Zero
                }

                val delta = consumed.y
                if (delta == 0f) return Offset.Zero

                // Отрицательная дельта — прокрутка к нижним карточкам,
                // положительная — обратно к началу списка.
                val wantsHide = headerVisible.value && delta < 0f
                val wantsShow = !headerVisible.value && delta > 0f
                if (!wantsHide && !wantsShow) {
                    headerScrollAccumulator[0] = 0f
                    return Offset.Zero
                }

                val accumulated = headerScrollAccumulator[0] + delta
                when {
                    wantsHide && accumulated <= -hideThresholdPx -> {
                        headerVisible.value = false
                        headerScrollAccumulator[0] = 0f
                    }

                    wantsShow && accumulated >= showThresholdPx -> {
                        headerVisible.value = true
                        headerScrollAccumulator[0] = 0f
                    }

                    else -> headerScrollAccumulator[0] = accumulated
                }
                return Offset.Zero
            }
        }
    }

    val openFilm: (FloraCatalogFilm) -> Unit = { film ->
        val kinopoiskId = film.kinopoiskId
        if (kinopoiskId != null && kinopoiskId > 0) {
            navController.navigate(Screen.MovieDetails.createRoute(kinopoiskId))
        } else {
            // Нет Kinopoisk ID — не отправляем в чужой экран деталей,
            // а показываем всё, что есть в карточке Flora.
            selectedFilm = film
        }
    }

    val selectTab: (FloraTab) -> Unit = { tab ->
        headerVisible.value = true
        headerScrollAccumulator[0] = 0f
        // Меняем фильтр до переключения вкладки, чтобы не мигнуть чужими данными.
        if (tab.filter != null && viewModel.state.value.filter != tab.filter) {
            viewModel.onFilterChange(tab.filter)
        }
        selectedTab = tab
    }

    // После восстановления процесса вкладка могла сохраниться, а фильтр во
    // ViewModel — ещё нет: синхронизируем их.
    LaunchedEffect(selectedTab) {
        selectedTab.filter?.let { target ->
            if (viewModel.state.value.filter != target) {
                viewModel.onFilterChange(target)
            }
        }
    }

    val collectionsWithFilms = remember(state.collections) {
        state.collections.filter { it.films.isNotEmpty() }
    }
    val spotlight = remember(state.collections, state.films) {
        pickSpotlight(state.collections, state.films)
    }
    val surprisePool = remember(state.collections, state.films) {
        (state.collections.flatMap { it.films } + state.films)
            .distinctBy { it.id }
            .filter { it.title.isNotBlank() }
    }
    val overviewIsLoading = spotlight == null &&
        collectionsWithFilms.isEmpty() &&
        (state.collectionsLoading || state.catalogLoading)
    val overviewNeedsAction = spotlight == null &&
        collectionsWithFilms.isEmpty() &&
        !overviewIsLoading

    val spotlightFocusRequester = remember { FocusRequester() }
    val overviewActionFocusRequester = remember { FocusRequester() }
    val searchFocusRequester = remember { FocusRequester() }
    val selectedTabFocusRequester = remember { FocusRequester() }

    // Фокус-цель, на которую нужно встать при входе на экран. Она не зависит от
    // последующих загрузок и перерисовок, поэтому поиск не «крадёт» фокус.
    val landingTarget = when {
        !isTv -> null
        selectedTab == FloraTab.OVERVIEW -> when {
            spotlight != null -> FloraLandingTarget.SPOTLIGHT
            overviewNeedsAction -> FloraLandingTarget.OVERVIEW_ACTION
            else -> null
        }

        else -> FloraLandingTarget.SEARCH
    }
    var landingPending by remember { mutableStateOf(isTv) }
    val tabDownFocusRequester: FocusRequester? = when (selectedTab) {
        FloraTab.OVERVIEW -> when {
            spotlight != null -> spotlightFocusRequester
            overviewNeedsAction -> overviewActionFocusRequester
            else -> null
        }

        else -> searchFocusRequester
    }

    val retryOverview: () -> Unit = {
        if (isTv) landingPending = true
        viewModel.refresh()
    }

    LaunchedEffect(isTv, landingPending, landingTarget) {
        if (!isTv || !landingPending || landingTarget == null) return@LaunchedEffect
        delay(90)
        val requester = when (landingTarget) {
            FloraLandingTarget.SPOTLIGHT -> spotlightFocusRequester
            FloraLandingTarget.OVERVIEW_ACTION -> overviewActionFocusRequester
            FloraLandingTarget.SEARCH -> searchFocusRequester
        }
        if (runCatching { requester.requestFocus() }.isSuccess) {
            landingPending = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(headerAutoHideConnection)
            .background(colors.background)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.02f),
                        radius = size.width * 0.64f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.secondary.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.08f, size.height * 0.98f),
                        radius = size.width * 0.55f,
                    ),
                )
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (isTv) Modifier else Modifier.statusBarsPadding())
                .padding(
                    start = if (isTv) 22.dp else 16.dp,
                    end = if (isTv) 22.dp else 16.dp,
                    top = if (isTv) 10.dp else 12.dp,
                ),
        ) {
            AnimatedVisibility(
                visible = headerVisible.value,
                enter = expandVertically(
                    animationSpec = tween(durationMillis = if (isTv) 180 else 160),
                    expandFrom = Alignment.Top,
                ) + fadeIn(animationSpec = tween(durationMillis = if (isTv) 140 else 120)),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = if (isTv) 160 else 140),
                    shrinkTowards = Alignment.Top,
                ) + fadeOut(animationSpec = tween(durationMillis = if (isTv) 90 else 80)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { headerHasFocus.value = it.hasFocus },
                ) {
                    FloraHeader(
                        isTv = isTv,
                        isRefreshing = state.collectionsLoading || state.catalogLoading,
                        isOffline = state.isOffline,
                        showSurprise = surprisePool.isNotEmpty(),
                        onSurprise = { surprisePool.randomOrNull()?.let(openFilm) },
                        onRefresh = viewModel::refresh,
                    )

                    Spacer(Modifier.height(if (isTv) 8.dp else 10.dp))
                }
            }

            FloraTabBar(
                selectedTab = selectedTab,
                isTv = isTv,
                onSelect = selectTab,
                selectedTabFocusRequester = selectedTabFocusRequester,
                downFocusRequester = tabDownFocusRequester,
            )

            Spacer(Modifier.height(if (isTv) 8.dp else 10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when (selectedTab) {
                    FloraTab.OVERVIEW -> FloraOverviewContent(
                        state = state,
                        spotlight = spotlight,
                        collections = collectionsWithFilms,
                        isTv = isTv,
                        onOpenFilm = openFilm,
                        onRefresh = retryOverview,
                        onRetryCollections = viewModel::retryCollections,
                        spotlightFocusRequester = spotlightFocusRequester,
                        actionFocusRequester = overviewActionFocusRequester,
                        selectedTabFocusRequester = selectedTabFocusRequester,
                    )

                    else -> FloraCatalogContent(
                        state = state,
                        selectedTab = selectedTab,
                        viewModel = viewModel,
                        isTv = isTv,
                        onOpenFilm = openFilm,
                        onShowAll = { selectTab(FloraTab.ALL) },
                        searchFocusRequester = searchFocusRequester,
                        selectedTabFocusRequester = selectedTabFocusRequester,
                    )
                }
            }
        }
    }

    selectedFilm?.let { film ->
        FloraFilmInfoDialog(
            film = film,
            isTv = isTv,
            onDismiss = { selectedFilm = null },
        )
    }
}

@Composable
private fun FloraOverviewContent(
    state: FloraCatalogUiState,
    spotlight: FloraCatalogFilm?,
    collections: List<FloraCatalogCollection>,
    isTv: Boolean,
    onOpenFilm: (FloraCatalogFilm) -> Unit,
    onRefresh: () -> Unit,
    onRetryCollections: () -> Unit,
    spotlightFocusRequester: FocusRequester,
    actionFocusRequester: FocusRequester,
    selectedTabFocusRequester: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    val isLoading = spotlight == null &&
        collections.isEmpty() &&
        (state.collectionsLoading || state.catalogLoading)

    when {
        isLoading -> {
            FloraLoadingState(modifier = Modifier.fillMaxSize())
        }

        spotlight == null && collections.isEmpty() -> {
            val hasError = state.collectionsError || state.catalogError
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                FloraMessageCard(
                    title = stringResource(
                        if (hasError) R.string.flora_catalog_error_title
                        else R.string.flora_catalog_overview_empty_title,
                    ),
                    message = stringResource(
                        if (hasError) R.string.flora_catalog_error
                        else R.string.flora_catalog_overview_empty,
                    ),
                    primaryLabel = stringResource(
                        if (hasError) R.string.action_retry else R.string.flora_catalog_refresh,
                    ),
                    onPrimary = onRefresh,
                    isTv = isTv,
                    modifier = if (isTv) Modifier.widthIn(max = 580.dp) else Modifier.fillMaxWidth(),
                    primaryFocusRequester = actionFocusRequester,
                )
            }
        }

        else -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = 4.dp,
                    bottom = if (isTv) 16.dp else 108.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(if (isTv) 18.dp else 20.dp),
            ) {
                spotlight?.let { film ->
                    item(key = "flora_spotlight", contentType = "spotlight") {
                        FloraSpotlightCard(
                            film = film,
                            isTv = isTv,
                            onClick = { onOpenFilm(film) },
                            modifier = Modifier
                                .focusRequester(spotlightFocusRequester)
                                .focusProperties { up = selectedTabFocusRequester },
                        )
                    }
                }

                when {
                    collections.isNotEmpty() -> {
                        item(key = "flora_collections_heading", contentType = "heading") {
                            Text(
                                text = stringResource(R.string.flora_catalog_collections_title),
                                color = colors.onBackground,
                                fontSize = if (isTv) 19.sp else 16.sp,
                                lineHeight = if (isTv) 23.sp else 21.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        lazyItems(
                            items = collections,
                            key = { "flora_collection_${it.id}" },
                            contentType = { "collection" },
                        ) { collection ->
                            FloraCollectionRail(
                                collection = collection,
                                isTv = isTv,
                                onFilmClick = onOpenFilm,
                            )
                        }
                    }

                    state.collectionsLoading -> {
                        item(key = "flora_collections_loading") {
                            FloraLoadingState(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 18.dp),
                            )
                        }
                    }

                    state.collectionsError -> {
                        item(key = "flora_collections_error") {
                            FloraMessageCard(
                                message = stringResource(R.string.flora_catalog_collections_error),
                                primaryLabel = stringResource(R.string.action_retry),
                                onPrimary = onRetryCollections,
                                isTv = isTv,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    else -> {
                        item(key = "flora_collections_empty") {
                            Text(
                                text = stringResource(R.string.flora_catalog_collections_empty),
                                color = colors.onSurfaceVariant,
                                fontSize = 13.sp,
                                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloraCatalogContent(
    state: FloraCatalogUiState,
    selectedTab: FloraTab,
    viewModel: FloraCatalogViewModel,
    isTv: Boolean,
    onOpenFilm: (FloraCatalogFilm) -> Unit,
    onShowAll: () -> Unit,
    searchFocusRequester: FocusRequester,
    selectedTabFocusRequester: FocusRequester,
) {
    val colors = MaterialTheme.colorScheme
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    var searchSheetOpen by remember { mutableStateOf(false) }
    val contentFocusRequester = remember { FocusRequester() }

    val filterOutOfSync = selectedTab.filter != null && selectedTab.filter != state.filter
    val isLoading = state.catalogLoading || filterOutOfSync
    val canAutoLoad = !isLoading &&
        !state.catalogLoadingMore &&
        !state.catalogError &&
        state.films.isNotEmpty() &&
        state.page < state.pages

    // Автоподгрузка при подходе к концу сетки. Ошибка не запускает повторный
    // запрос сама по себе — для неё есть отдельная кнопка «Повторить».
    LaunchedEffect(canAutoLoad, state.films.size, state.page) {
        if (!canAutoLoad) return@LaunchedEffect
        val threshold = (state.films.lastIndex - 3).coerceAtLeast(0)
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { lastVisibleIndex ->
                if (lastVisibleIndex >= threshold) {
                    viewModel.loadNextPage()
                }
            }
    }

    val closeSearch: () -> Unit = {
        searchSheetOpen = false
        scope.launch {
            delay(80)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }
    // Действия в пустом/ошибочном состоянии меняют composition и убирают
    // нажатую кнопку. Возвращаем фокус на строку поиска, чтобы он не улетел
    // на вкладку «Обзор».
    val refocusSearchAfter: (() -> Unit) -> Unit = { action ->
        action()
        if (isTv) {
            scope.launch {
                delay(70)
                runCatching { searchFocusRequester.requestFocus() }
            }
        }
    }

    val suggestions = remember(state.query, state.collections, state.films) {
        buildSuggestions(state.query, state.collections, state.films)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isTv) {
            FloraTvSearchTrigger(
                query = state.query,
                onClick = { searchSheetOpen = true },
                modifier = Modifier
                    .focusRequester(searchFocusRequester)
                    // Широкая строка поиска иначе уводит D-pad на боковой рельс.
                    // Явно ведём «вниз» к первому результату или действию.
                    .focusProperties {
                        up = selectedTabFocusRequester
                        down = if (isLoading) {
                            FocusRequester.Cancel
                        } else {
                            contentFocusRequester
                        }
                    },
            )
        } else {
            FloraPhoneSearchField(
                query = state.query,
                onQueryChange = viewModel::onQueryChange,
                onClear = viewModel::clearQuery,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(if (isTv) 6.dp else 8.dp))

        if (!isLoading && state.films.isNotEmpty() && state.total > 0) {
            val summary = if (state.films.size >= state.total) {
                stringResource(R.string.flora_catalog_found_count, state.total)
            } else {
                stringResource(R.string.flora_catalog_loaded_count, state.films.size, state.total)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = summary,
                    color = colors.onSurfaceVariant,
                    fontSize = if (isTv) 12.sp else 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                isLoading -> {
                    FloraLoadingState(modifier = Modifier.fillMaxSize())
                }

                state.catalogError && state.films.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        FloraMessageCard(
                            title = stringResource(R.string.flora_catalog_error_title),
                            message = stringResource(R.string.flora_catalog_error),
                            primaryLabel = stringResource(R.string.action_retry),
                            onPrimary = { refocusSearchAfter(viewModel::retryCatalog) },
                            isTv = isTv,
                            modifier = if (isTv) Modifier.widthIn(max = 580.dp) else Modifier.fillMaxWidth(),
                            primaryFocusRequester = contentFocusRequester,
                        )
                    }
                }

                state.films.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        FloraEmptyCatalogCard(
                            state = state,
                            isTv = isTv,
                            onClearQuery = { refocusSearchAfter(viewModel::clearQuery) },
                            onShowAll = { refocusSearchAfter(onShowAll) },
                            onRefresh = { refocusSearchAfter(viewModel::retryCatalog) },
                            primaryFocusRequester = contentFocusRequester,
                        )
                    }
                }

                else -> {
                    val cellSpacing = if (isTv) 12.dp else 8.dp
                    val cellMinWidth = if (isTv) 150.dp else 112.dp
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columnCount = ((maxWidth + cellSpacing) / (cellMinWidth + cellSpacing))
                            .toInt()
                            .coerceAtLeast(1)
                        LazyVerticalGrid(
                            state = gridState,
                            columns = GridCells.Adaptive(cellMinWidth),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                top = 2.dp,
                                bottom = if (isTv) 16.dp else 108.dp,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(cellSpacing),
                            verticalArrangement = Arrangement.spacedBy(if (isTv) 10.dp else 12.dp),
                        ) {
                            gridItemsIndexed(
                                items = state.films,
                                key = { _, film -> film.id },
                                contentType = { _, _ -> "film" },
                            ) { index, film ->
                                FloraFilmCard(
                                    film = film,
                                    isTv = isTv,
                                    onClick = { onOpenFilm(film) },
                                    modifier = Modifier.fillMaxWidth(),
                                    focusRequester = if (isTv && index == 0) {
                                        contentFocusRequester
                                    } else {
                                        null
                                    },
                                    focusUpRequester = if (isTv && index < columnCount) {
                                        searchFocusRequester
                                    } else {
                                        null
                                    },
                                )
                            }

                            if (state.catalogError || state.page < state.pages) {
                                item(
                                    key = "flora_catalog_footer",
                                    span = { GridItemSpan(maxLineSpan) },
                                    contentType = "footer",
                                ) {
                                    when {
                                        state.catalogError -> {
                                            FloraMessageCard(
                                                message = stringResource(R.string.flora_catalog_error),
                                                primaryLabel = stringResource(R.string.action_retry),
                                                onPrimary = { refocusSearchAfter(viewModel::retryCatalog) },
                                                isTv = isTv,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp),
                                            )
                                        }

                                        state.catalogLoadingMore -> {
                                            FloraLoadingState(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 16.dp),
                                                compact = true,
                                            )
                                        }

                                        else -> {
                                            // На ТВ следующая страница приходит сама,
                                            // когда D-pad доходит до последних карточек.
                                            if (!isTv) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 8.dp, bottom = 4.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    val loadMore = stringResource(R.string.flora_catalog_load_more)
                                                    FloraActionButton(
                                                        label = loadMore,
                                                        description = loadMore,
                                                        icon = Icons.Outlined.KeyboardArrowDown,
                                                        onClick = viewModel::loadNextPage,
                                                        isTv = false,
                                                        style = FloraActionStyle.SECONDARY,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isTv && searchSheetOpen) {
        FloraTvSearchDialog(
            query = state.query,
            suggestions = suggestions,
            onQueryChange = viewModel::onQueryChange,
            onSuggestionSelected = { suggestion ->
                viewModel.onQueryChange(suggestion)
                closeSearch()
            },
            onDismiss = closeSearch,
            onClear = {
                viewModel.clearQuery()
                closeSearch()
            },
        )
    }
}

@Composable
private fun FloraEmptyCatalogCard(
    state: FloraCatalogUiState,
    isTv: Boolean,
    onClearQuery: () -> Unit,
    onShowAll: () -> Unit,
    onRefresh: () -> Unit,
    primaryFocusRequester: FocusRequester?,
) {
    val hasQuery = state.query.isNotBlank()
    val hasFilter = state.filter != FloraFilmFilter.ALL
    val showAllAfterClear = hasQuery && hasFilter

    val primaryLabel: String
    val onPrimary: () -> Unit
    val secondaryLabel: String?
    val onSecondary: (() -> Unit)?

    when {
        hasQuery -> {
            primaryLabel = stringResource(R.string.flora_catalog_clear_search)
            onPrimary = onClearQuery
            secondaryLabel = if (showAllAfterClear) stringResource(R.string.flora_catalog_show_all) else null
            onSecondary = if (showAllAfterClear) onShowAll else null
        }

        hasFilter -> {
            primaryLabel = stringResource(R.string.flora_catalog_show_all)
            onPrimary = onShowAll
            secondaryLabel = null
            onSecondary = null
        }

        else -> {
            primaryLabel = stringResource(R.string.flora_catalog_refresh)
            onPrimary = onRefresh
            secondaryLabel = null
            onSecondary = null
        }
    }

    val message = when {
        hasQuery -> stringResource(R.string.flora_catalog_empty_query, state.query.trim())
        hasFilter -> stringResource(R.string.flora_catalog_empty)
        else -> stringResource(R.string.flora_catalog_empty_catalog)
    }

    FloraMessageCard(
        title = if (hasQuery || hasFilter) stringResource(R.string.flora_catalog_empty_title) else null,
        message = message,
        primaryLabel = primaryLabel,
        onPrimary = onPrimary,
        secondaryLabel = secondaryLabel,
        onSecondary = onSecondary,
        isTv = isTv,
        modifier = if (isTv) Modifier.widthIn(max = 580.dp) else Modifier.fillMaxWidth(),
        primaryFocusRequester = primaryFocusRequester,
    )
}

private fun pickSpotlight(
    collections: List<FloraCatalogCollection>,
    films: List<FloraCatalogFilm>,
): FloraCatalogFilm? {
    val collectionFilms = collections.flatMap { it.films }
    return collectionFilms.firstOrNull { it.title.isNotBlank() }
        ?: collectionFilms.firstOrNull()
        ?: films.firstOrNull { it.title.isNotBlank() }
        ?: films.firstOrNull()
}

private fun buildSuggestions(
    query: String,
    collections: List<FloraCatalogCollection>,
    films: List<FloraCatalogFilm>,
    limit: Int = 4,
): List<String> {
    val titles = buildList {
        collections.forEach { collection ->
            collection.films.forEach { add(it.title.trim()) }
        }
        films.forEach { add(it.title.trim()) }
    }.filter { it.isNotEmpty() }.distinct()

    val normalizedQuery = query.trim()
    if (normalizedQuery.isEmpty()) return titles.take(limit)
    return titles.filter { it.contains(normalizedQuery, ignoreCase = true) }.take(limit)
}
