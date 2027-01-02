package com.alaka_ala.flora.ui.common.flora

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.catalog.FloraCatalogFilm
import com.alaka_ala.flora.ui.common.theme.LocalExtendedColors
import kotlinx.coroutines.delay
import java.util.Locale

/** Обычное поле поиска для телефона/планшета. */
@Composable
internal fun FloraPhoneSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val keyboard = LocalSoftwareKeyboardController.current
    val searchLabel = stringResource(R.string.flora_catalog_search_label)
    val clearLabel = stringResource(R.string.flora_catalog_clear_search)

    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(
            color = colors.onSurface,
            fontSize = 15.sp,
        ),
        placeholder = {
            Text(
                text = searchLabel,
                color = colors.onSurfaceVariant,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = clearLabel,
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface.copy(alpha = 0.75f),
            unfocusedContainerColor = colors.surface.copy(alpha = 0.58f),
            focusedBorderColor = colors.primary,
            unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.50f),
            cursorColor = colors.primary,
            focusedTextColor = colors.onSurface,
            unfocusedTextColor = colors.onSurface,
            focusedLeadingIconColor = colors.primary,
            unfocusedLeadingIconColor = colors.onSurfaceVariant,
            focusedTrailingIconColor = colors.onSurfaceVariant,
            unfocusedTrailingIconColor = colors.onSurfaceVariant,
            focusedPlaceholderColor = colors.onSurfaceVariant,
            unfocusedPlaceholderColor = colors.onSurfaceVariant,
        ),
    )
}

/**
 * Поиск на ТВ — одна большая фокус-цель. Нажатие открывает отдельный диалог,
 * где поле и действия не конфликтуют с D-pad-навигацией по сетке.
 */
@Composable
internal fun FloraTvSearchTrigger(
    query: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.flora_catalog_search_label)
    val description = if (query.isBlank()) label else "$label: $query"
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .onFocusChanged { focused = it.isFocused }
            .graphicsLayer {
                val scale = if (focused) 1.006f else 1f
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(
                if (focused) colors.surfaceVariant.copy(alpha = 0.72f)
                else colors.surface.copy(alpha = 0.58f),
                shape,
            )
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) colors.primary else colors.outlineVariant.copy(alpha = 0.50f),
                shape = shape,
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = null,
            tint = if (focused) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(21.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = query.ifBlank { label },
            color = if (query.isNotBlank()) colors.onSurface else colors.onSurfaceVariant,
            fontSize = 15.sp,
            fontWeight = if (query.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}

/**
 * D-pad-диалог поиска: поле сверху, ниже — действия, затем подсказки из уже
 * загруженных названий. Закрывается по Back/Отмена, запрос применяется сразу.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FloraTvSearchDialog(
    query: String,
    suggestions: List<String>,
    onQueryChange: (String) -> Unit,
    onSuggestionSelected: (String) -> Unit,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fieldFocusRequester = remember { FocusRequester() }
    val doneFocusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val shape = RoundedCornerShape(28.dp)
    val searchLabel = stringResource(R.string.flora_catalog_search_label)
    val doneLabel = stringResource(R.string.flora_catalog_search_done)
    val clearLabel = stringResource(R.string.flora_catalog_clear)
    val cancelLabel = stringResource(R.string.flora_catalog_search_cancel)
    val suggestionsTitle = stringResource(R.string.flora_catalog_suggestions_title)

    LaunchedEffect(Unit) {
        delay(160)
        runCatching { fieldFocusRequester.requestFocus() }
        delay(100)
        runCatching { keyboard?.show() }
    }

    Dialog(
        onDismissRequest = {
            keyboard?.hide()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surface.copy(alpha = 0.99f),
                                colors.background.copy(alpha = 0.99f),
                            ),
                        ),
                        shape,
                    )
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.55f), shape)
                    .padding(24.dp),
            ) {
                Text(
                    text = stringResource(R.string.flora_catalog_search_dialog_title),
                    color = colors.onBackground,
                    fontSize = 24.sp,
                    lineHeight = 29.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocusRequester)
                        // Текстовое поле на ТВ забирает D-pad вверх/вниз.
                        // Когда экранная клавиатура скрыта, явно уводим фокус
                        // на кнопку «Готово», иначе из поля не выбраться.
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    runCatching { doneFocusRequester.requestFocus() }
                                    true
                                }

                                Key.DirectionCenter, Key.Enter -> {
                                    keyboard?.show()
                                    true
                                }

                                else -> false
                            }
                        },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = colors.onSurface,
                        fontSize = 16.sp,
                    ),
                    placeholder = {
                        Text(
                            text = searchLabel,
                            color = colors.onSurfaceVariant,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.surface.copy(alpha = 0.9f),
                        unfocusedContainerColor = colors.surface.copy(alpha = 0.72f),
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outlineVariant.copy(alpha = 0.55f),
                        cursorColor = colors.primary,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        focusedLeadingIconColor = colors.primary,
                        unfocusedLeadingIconColor = colors.onSurfaceVariant,
                        focusedPlaceholderColor = colors.onSurfaceVariant,
                        unfocusedPlaceholderColor = colors.onSurfaceVariant,
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FloraActionButton(
                        label = doneLabel,
                        description = doneLabel,
                        onClick = {
                            keyboard?.hide()
                            onDismiss()
                        },
                        style = FloraActionStyle.PRIMARY,
                        isTv = true,
                        focusRequester = doneFocusRequester,
                    )
                    FloraActionButton(
                        label = clearLabel,
                        description = clearLabel,
                        icon = Icons.Outlined.Close,
                        onClick = {
                            keyboard?.hide()
                            onClear()
                        },
                        enabled = query.isNotEmpty(),
                        style = FloraActionStyle.SECONDARY,
                        isTv = true,
                    )
                    Spacer(Modifier.weight(1f))
                    FloraActionButton(
                        label = cancelLabel,
                        description = cancelLabel,
                        onClick = {
                            keyboard?.hide()
                            onDismiss()
                        },
                        style = FloraActionStyle.QUIET,
                        isTv = true,
                    )
                }

                if (suggestions.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = suggestionsTitle,
                        color = colors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        suggestions.forEach { suggestion ->
                            FloraActionButton(
                                label = suggestion,
                                description = suggestion,
                                icon = Icons.Outlined.Search,
                                onClick = {
                                    keyboard?.hide()
                                    onSuggestionSelected(suggestion)
                                },
                                style = FloraActionStyle.SECONDARY,
                                isTv = true,
                                modifier = Modifier.widthIn(max = 300.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Карточка фильма Flora без Kinopoisk ID. Полноценный диалог вместо системного
 * AlertDialog: закрытие — отдельная фокус-цель, Back тоже работает.
 */
@Composable
internal fun FloraFilmInfoDialog(
    film: FloraCatalogFilm,
    isTv: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val ratingGold = LocalExtendedColors.current.ratingGold
    val closeFocusRequester = remember { FocusRequester() }
    val shape = RoundedCornerShape(if (isTv) 28.dp else 22.dp)
    val title = film.title.ifBlank { stringResource(R.string.flora_catalog_untitled) }
    val closeLabel = stringResource(R.string.flora_catalog_close)
    val noteLabel = stringResource(R.string.flora_catalog_no_kinopoisk_note)
    val meta = buildList {
        film.year?.let { add(it.toString()) }
        add(floraTypeLabel(film.type))
        if (film.genres.isNotEmpty()) add(film.genres.joinToString(", "))
        if (film.countries.isNotEmpty()) add(film.countries.joinToString(", "))
    }.joinToString(" · ")

    LaunchedEffect(Unit) {
        delay(140)
        runCatching { closeFocusRequester.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isTv) 32.dp else 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = if (isTv) 640.dp else 420.dp)
                    .fillMaxWidth()
                    .heightIn(max = if (isTv) 476.dp else 620.dp)
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colors.surface.copy(alpha = 0.99f),
                                colors.background.copy(alpha = 0.99f),
                            ),
                        ),
                        shape,
                    )
                    .border(1.dp, colors.outlineVariant.copy(alpha = 0.55f), shape)
                    .verticalScroll(rememberScrollState())
                    .padding(if (isTv) 22.dp else 20.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    FloraPoster(
                        film = film,
                        modifier = Modifier
                            .width(if (isTv) 96.dp else 84.dp)
                            .aspectRatio(2f / 3f)
                            .clip(RoundedCornerShape(if (isTv) 14.dp else 12.dp)),
                    )
                    Spacer(Modifier.width(if (isTv) 16.dp else 13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = colors.onBackground,
                            fontSize = if (isTv) 23.sp else 19.sp,
                            lineHeight = if (isTv) 28.sp else 24.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            film.rating?.let { rating ->
                                Text(
                                    text = "★ " + String.format(Locale.ROOT, "%.1f", rating),
                                    color = ratingGold,
                                    fontSize = if (isTv) 13.sp else 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(
                                text = meta,
                                color = colors.onSurfaceVariant,
                                fontSize = if (isTv) 13.sp else 12.sp,
                                lineHeight = if (isTv) 17.sp else 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                film.description?.takeIf { it.isNotBlank() }?.let { description ->
                    Spacer(Modifier.height(if (isTv) 14.dp else 12.dp))
                    Text(
                        text = description,
                        color = colors.onSurface,
                        fontSize = if (isTv) 14.sp else 13.sp,
                        lineHeight = if (isTv) 19.sp else 18.sp,
                        maxLines = if (isTv) 5 else 7,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(if (isTv) 12.dp else 10.dp))
                Text(
                    text = noteLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = if (isTv) 11.5.sp else 11.sp,
                    lineHeight = if (isTv) 16.sp else 15.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(if (isTv) 16.dp else 14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    FloraActionButton(
                        label = closeLabel,
                        description = closeLabel,
                        onClick = onDismiss,
                        style = FloraActionStyle.PRIMARY,
                        isTv = isTv,
                        focusRequester = closeFocusRequester,
                    )
                }
            }
        }
    }
}
