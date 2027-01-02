package com.alaka_ala.flora.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.alaka_ala.flora.R
import com.alaka_ala.flora.data.network.kinopoisk.models.FactItem
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun TvFactsSection(
    facts: List<FactItem>,
    maxVisible: Int = 2
) {
    var expanded by remember { mutableStateOf(false) }
    val firstItemFocusRequester = remember { FocusRequester() }
    val expandButtonFocusRequester = remember { FocusRequester() }

    Column {
        // ===== Первые maxVisible фактов — показываются ВСЕГДА =====
        facts.take(maxVisible).forEachIndexed { index, fact ->
            FactRow(
                fact = fact,
                modifier = Modifier
                    .padding(horizontal = 56.dp, vertical = 6.dp)
                    .then(
                        if (index == 0 && !expanded) {
                            Modifier.focusRequester(firstItemFocusRequester)
                        } else Modifier
                    )
            )
        }

        // ===== Остальные факты — только при expanded =====
        if (expanded && facts.size > maxVisible) {
            facts.drop(maxVisible).forEachIndexed { i, fact ->
                FactRow(
                    fact = fact,
                    modifier = Modifier
                        .padding(horizontal = 56.dp, vertical = 6.dp)
                        .then(
                            if (i == 0) Modifier.focusRequester(firstItemFocusRequester)
                            else Modifier
                        )
                )
            }
        }

        // ===== Кнопка Раскрыть/Свернуть =====
        if (facts.size > maxVisible) {
            Surface(
                onClick = { expanded = !expanded },
                modifier = Modifier
                    .padding(horizontal = 56.dp, vertical = 8.dp)
                    .width(200.dp)
                    .height(48.dp)
                    .focusRequester(expandButtonFocusRequester),
                shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.primary,
                    focusedContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
                border = ClickableSurfaceDefaults.border(
                    border = Border.None,
                    focusedBorder = Border(
                        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(14.dp)
                    )
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (expanded) {
                            stringResource(R.string.facts_collapse)
                        } else {
                            stringResource(R.string.facts_show)
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // ===== При раскрытии — фокус на первый "раскрытый" факт =====
    LaunchedEffect(expanded) {
        if (expanded && facts.size > maxVisible) {
            delay(50.milliseconds)
            firstItemFocusRequester.requestFocus()
        }
    }
}

@Composable
private fun FactRow(
    fact: FactItem,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = { /* фокусируемость */ },
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
            focusedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            focusedContentColor = MaterialTheme.colorScheme.onBackground
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            )
        )
    ) {
        Text(
            text = fact.text.replace(Regex("<[^>]*>"), ""),
            fontSize = 16.sp,
            lineHeight = 24.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}
