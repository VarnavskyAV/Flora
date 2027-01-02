package com.alaka_ala.flora.ui.tv.screens.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.alaka_ala.flora.ui.common.NumberInput
import com.alaka_ala.flora.ui.navigation.Screen
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors

@Composable
fun TvSearchScreen(
    navController: NavHostController,
    viewModel: SearchViewModel
) {
    val query by viewModel.query.collectAsState()
    val filters by viewModel.filters.collectAsState()
    val state by viewModel.state.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current

    var showFilters by remember { mutableStateOf(false) }
    val gridState = rememberLazyGridState()

    LaunchedEffect(gridState) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index }
            .collect { last ->
                val s = state
                if (last != null && s is SearchUiState.Success &&
                    last >= s.items.lastIndex - 4
                ) {
                    viewModel.loadNextPage()
                }
            }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 64.dp, vertical = 40.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SearchBar(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                onSearch = {
                    keyboard?.hide()
                    viewModel.searchNow()
                },
                modifier = Modifier.weight(1f)
            )

            Spacer(Modifier.width(16.dp))

            TvFiltersToggle(
                activeCount = filters.activeFiltersCount,
                expanded = showFilters,
                onClick = { showFilters = !showFilters }
            )

            Spacer(Modifier.width(16.dp))

            TvActionButton(
                text = stringResource(R.string.search_action_find),
                onClick = {
                    keyboard?.hide()
                    viewModel.searchNow()
                }
            )
        }

        AnimatedVisibility(
            visible = showFilters,
            enter = expandVertically(tween(220)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(180))
        ) {
            TvFiltersPanel(
                initial = filters,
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

        Spacer(Modifier.height(28.dp))

        when (val s = state) {
            SearchUiState.Idle -> CenterHint(
                text = stringResource(R.string.search_tv_idle),
                modifier = Modifier.weight(1f)
            )

            SearchUiState.Loading -> Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }

            is SearchUiState.Error -> Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(stringResource(s.messageRes), color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = viewModel::searchNow,
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Text(stringResource(R.string.action_retry))
                }
            }

            is SearchUiState.Success -> {
                if (s.items.isEmpty()) {
                    CenterHint(
                        text = stringResource(R.string.search_empty_title),
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(5),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 32.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        items(
                            items = s.items,
                            key = { it.kinopoiskId ?: it.hashCode() }
                        ) { film ->
                            TvSearchCard(
                                film = film,
                                enabled = film.kinopoiskId != null,
                                onClick = {
                                    film.kinopoiskId?.let {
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
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(
                if (isFocused) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
            )
            .border(
                width = 2.dp,
                color = if (isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                shape = RoundedCornerShape(30.dp)
            )
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Default.Search,
                contentDescription = null,
                tint = if (isFocused) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(Modifier.width(12.dp))

            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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
                                text = stringResource(R.string.search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 18.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
}

@Composable
private fun TvFiltersToggle(
    activeCount: Int,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = tween(150),
        label = "filtersScale"
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .clip(RoundedCornerShape(30.dp))
            .background(
                when {
                    expanded -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    isFocused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                }
            )
            .border(
                width = 2.dp,
                color = if (isFocused || expanded) {
                    MaterialTheme.colorScheme.primary
                } else {
                    Color.Transparent
                },
                shape = RoundedCornerShape(30.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 20.dp)
    ) {
        Icon(
            Icons.Default.FilterList,
            contentDescription = null,
            tint = if (isFocused || expanded) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (activeCount > 0) {
                stringResource(R.string.search_filters_active, activeCount)
            } else {
                stringResource(R.string.filter_title)
            },
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun TvActionButton(
    text: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.08f else 1f,
        animationSpec = tween(150),
        label = "btnScale"
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(30.dp),
        interactionSource = interactionSource,
        modifier = Modifier
            .height(60.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .then(
                if (isFocused) Modifier.border(
                    2.dp,
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(30.dp)
                ) else Modifier
            )
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TvFiltersPanel(
    initial: FilterState,
    onApply: (FilterState) -> Unit,
    onReset: () -> Unit
) {
    var local by remember(initial) { mutableStateOf(initial) }

    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 20.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        FilterRow(label = stringResource(R.string.filter_sort)) {
            OrderParam.entries.forEach { p ->
                TvFilterChip(
                    text = stringResource(p.labelRes),
                    selected = local.order == p,
                    onClick = { local = local.copy(order = p) }
                )
            }
        }

        FilterRow(label = stringResource(R.string.filter_type)) {
            TypeParam.entries.forEach { p ->
                TvFilterChip(
                    text = stringResource(p.labelRes),
                    selected = local.type == p,
                    onClick = { local = local.copy(type = p) }
                )
            }
        }

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            NumericRangeBlock(
                title = stringResource(R.string.filter_rating),
                from = local.ratingFrom,
                to = local.ratingTo,
                range = 0..10,
                onFrom = { local = local.copy(ratingFrom = it) },
                onTo = { local = local.copy(ratingTo = it) },
                modifier = Modifier.weight(1f)
            )
            NumericRangeBlock(
                title = stringResource(R.string.filter_year),
                from = local.yearFrom,
                to = local.yearTo,
                range = MIN_YEAR..MAX_YEAR,
                onFrom = { local = local.copy(yearFrom = it) },
                onTo = { local = local.copy(yearTo = it) },
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TvOutlinedButton(
                text = stringResource(R.string.action_reset),
                onClick = onReset
            )

            TvPrimaryButton(
                text = stringResource(R.string.action_apply),
                onClick = {
                    val fixed = local.copy(
                        ratingFrom = minOf(local.ratingFrom, local.ratingTo),
                        ratingTo = maxOf(local.ratingFrom, local.ratingTo),
                        yearFrom = minOf(local.yearFrom, local.yearTo),
                        yearTo = maxOf(local.yearFrom, local.yearTo)
                    )
                    onApply(fixed)
                }
            )
        }
    }
}

@Composable
private fun FilterRow(
    label: String,
    content: @Composable RowScope.() -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.width(130.dp)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
private fun TvFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(140),
        label = "chipScale"
    )

    Box(
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .clip(RoundedCornerShape(24.dp))
            .background(
                when {
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    isFocused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                }
            )
            .border(
                width = 2.dp,
                color = when {
                    isFocused -> MaterialTheme.colorScheme.primary
                    selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        Text(
            text = text,
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun NumericRangeBlock(
    title: String,
    from: Int,
    to: Int,
    range: IntRange,
    onFrom: (Int) -> Unit,
    onTo: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 14.sp
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NumberInput(
                value = from, label = stringResource(R.string.filter_from), range = range,
                onCommit = onFrom,
                modifier = Modifier
                    .width(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            )
            Text(
                "—",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 16.sp
            )
            NumberInput(
                value = to, label = stringResource(R.string.filter_to), range = range,
                onCommit = onTo,
                modifier = Modifier
                    .width(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
            )
        }
    }
}

@Composable
private fun TvPrimaryButton(
    text: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(140),
        label = "primaryBtnScale"
    )

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        interactionSource = interactionSource,
        modifier = Modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .then(
                if (isFocused) Modifier.border(
                    2.dp,
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(28.dp)
                ) else Modifier
            )
    ) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
private fun TvOutlinedButton(
    text: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.06f else 1f,
        animationSpec = tween(140),
        label = "outlinedBtnScale"
    )

    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        interactionSource = interactionSource,
        modifier = Modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
            .then(
                if (isFocused) Modifier.border(
                    2.dp,
                    MaterialTheme.colorScheme.primary,
                    RoundedCornerShape(28.dp)
                ) else Modifier
            )
    ) {
        Text(text, fontSize = 16.sp)
    }
}

@Composable
private fun TvSearchCard(
    film: FilteredFilmItem,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.07f else 1f,
        animationSpec = tween(160),
        label = "scale"
    )

    Column(
        modifier = Modifier
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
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
                        .border(
                            3.dp,
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(10.dp)
                        )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = film.nameRu ?: film.nameEn ?: film.nameOriginal ?: "—",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            minLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            film.year?.let {
                Text(
                    it.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(6.dp))
            }
            film.ratingKinopoisk?.let {
                Text(
                    "★ $it",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalExtendedColors.current.ratingGold
                )
            }
        }
    }
}

@Composable
private fun CenterHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), Alignment.Center) {
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 18.sp
        )
    }
}
