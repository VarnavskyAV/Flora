package com.alaka_ala.flora.ui.tv.screens.profile

import android.content.res.Resources
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.model.ActivityBucket
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.viewmodels.profile.ProfileUiState
import com.alaka_ala.flora.ui.phone.screens.profile.formatChartDate
import com.alaka_ala.flora.ui.phone.screens.profile.formatChartMonth
import com.alaka_ala.flora.ui.phone.screens.profile.formatDuration
import com.alaka_ala.flora.ui.phone.screens.profile.weekdayName

@Composable
fun TvActivityTab(
    state: ProfileUiState,
    entryFocus: FocusRequester,
    onSelectPeriod: (ChartPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val chart = state.chart ?: ActivityChart(period = state.chartPeriod)
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }

    val firstDay = chart.buckets.firstOrNull()?.date?.toEpochDay()
    val lastDay = chart.buckets.lastOrNull()?.date?.toEpochDay()
    LaunchedEffect(chart.period, firstDay, lastDay) {
        selectedEpochDay = chart.peakDate?.toEpochDay()
    }
    LaunchedEffect(chart.peakDate) {
        if (selectedEpochDay == null) selectedEpochDay = chart.peakDate?.toEpochDay()
    }

    val peak = chart.peakDate
    val selectedBucket = chart.buckets.firstOrNull { it.date.toEpochDay() == selectedEpochDay }
    val selectedDate = selectedBucket?.date ?: peak

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resources.getString(R.string.profile_activity_title),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = colors.onBackground,
                )
                Text(
                    text = resources.getString(R.string.tv_profile_activity_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChartPeriod.entries.forEach { period ->
                    TvProfileChip(
                        text = chartPeriodLabel(resources, period),
                        selected = state.chartPeriod == period,
                        onClick = { onSelectPeriod(period) },
                        modifier = if (state.chartPeriod == period) {
                            Modifier.focusRequester(entryFocus)
                        } else {
                            Modifier
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        TvProfilePanel(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            if (!chart.hasData || peak == null) {
                TvChartEmpty(resources = resources)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 18.dp, top = 14.dp, end = 18.dp, bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = resources.getString(
                                    R.string.profile_peak_day,
                                    weekdayName(resources, peak.dayOfWeek),
                                ),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = resources.getString(
                                    R.string.profile_chart_selected,
                                    formatChartDate(peak, showYear = true),
                                    formatDuration(resources, chart.peakSeconds),
                                ),
                                fontSize = 12.sp,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = resources.getString(
                                R.string.tv_profile_activity_total,
                                formatDuration(resources, chart.totalSeconds),
                            ),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                    }

                    Spacer(Modifier.height(8.dp))
                    TvBarChart(
                        chart = chart,
                        selectedEpochDay = selectedEpochDay,
                        onSelect = { selectedEpochDay = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    if (selectedDate != null) {
                        Text(
                            text = resources.getString(
                                R.string.profile_chart_selected,
                                formatChartDate(selectedDate, showYear = true),
                                formatDuration(
                                    resources,
                                    selectedBucket?.seconds ?: 0L,
                                ),
                            ),
                            modifier = Modifier.padding(top = 4.dp),
                            fontSize = 11.sp,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvChartEmpty(resources: Resources) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = resources.getString(R.string.profile_chart_empty_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = resources.getString(R.string.profile_chart_empty_body),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TvBarChart(
    chart: ActivityChart,
    selectedEpochDay: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val listState = rememberLazyListState()
    val count = chart.buckets.size
    val peak = chart.peakDate
    val maxSeconds = chart.buckets.maxOfOrNull { it.seconds }?.coerceAtLeast(1L) ?: 1L

    LaunchedEffect(chart.period, count) {
        if (count > 0) {
            listState.scrollToItem(
                if (chart.period == ChartPeriod.ALL_TIME) count - 1 else 0
            )
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        itemsIndexed(
            items = chart.buckets,
            key = { _, bucket -> bucket.date.toEpochDay() },
        ) { _, bucket ->
            val epochDay = bucket.date.toEpochDay()
            val isSelected = epochDay == selectedEpochDay
            val isPeak = peak != null && bucket.date == peak
            val contentDescription = resources.getString(
                if (isPeak) R.string.profile_chart_bar_peak_description
                else R.string.profile_chart_bar_description,
                formatChartDate(bucket.date, showYear = true),
                formatDuration(resources, bucket.seconds),
            )
            TvChartBar(
                bucket = bucket,
                selected = isSelected,
                peak = isPeak,
                slotWidth = if (count <= 7) 58.dp else 30.dp,
                maxSeconds = maxSeconds,
                contentDescription = contentDescription,
                label = tvBucketLabel(bucket, count, isSelected),
                onFocused = { onSelect(epochDay) },
                modifier = Modifier
                    .fillMaxHeight()
                    .width(if (count <= 7) 58.dp else 30.dp),
            )
        }
    }
}

@Composable
private fun TvChartBar(
    bucket: ActivityBucket,
    selected: Boolean,
    peak: Boolean,
    slotWidth: androidx.compose.ui.unit.Dp,
    maxSeconds: Long,
    contentDescription: String,
    label: String,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused) 1.06f else 1f,
        label = "tvProfileBarFocus",
    )
    val ratio = (bucket.seconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        peak || selected -> colors.primary
        bucket.seconds > 0L -> colors.primary.copy(alpha = 0.36f)
        else -> colors.outlineVariant.copy(alpha = 0.55f)
    }
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .semantics {
                this.contentDescription = contentDescription
                this.selected = selected
            }
            .clickable(onClick = onFocused)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            val shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
            Box(
                modifier = Modifier
                    .width((slotWidth * 0.4f).coerceIn(6.dp, 18.dp))
                    .height((132.dp * ratio).coerceAtLeast(3.dp))
                    .clip(shape)
                    .background(barColor)
                    .then(
                        if (selected || focused) {
                            Modifier.border(
                                width = 2.dp,
                                color = if (focused) Color.White.copy(alpha = 0.9f)
                                else colors.onSurface.copy(alpha = 0.55f),
                                shape = shape,
                            )
                        } else {
                            Modifier
                        }
                    ),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            color = if (focused) colors.onBackground else colors.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

private fun tvBucketLabel(
    bucket: ActivityBucket,
    count: Int,
    isSelected: Boolean,
): String = when {
    count <= 31 -> bucket.date.dayOfMonth.toString()
    bucket.date.dayOfMonth == 1 -> formatChartMonth(bucket.date)
    isSelected -> bucket.date.dayOfMonth.toString()
    else -> ""
}

private fun chartPeriodLabel(resources: Resources, period: ChartPeriod): String = when (period) {
    ChartPeriod.WEEK -> resources.getString(R.string.profile_period_short_week)
    ChartPeriod.MONTH -> resources.getString(R.string.profile_period_short_month)
    ChartPeriod.ALL_TIME -> resources.getString(R.string.profile_period_short_all)
}
