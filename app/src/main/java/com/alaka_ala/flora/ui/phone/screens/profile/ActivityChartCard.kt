package com.alaka_ala.flora.ui.phone.screens.profile

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alaka_ala.flora.R
import com.alaka_ala.flora.domain.profile.model.ActivityBucket
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import java.time.Instant

@Composable
fun ActivityChartCard(
    chart: ActivityChart,
    onSelectPeriod: (ChartPeriod) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    var selectedEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }

    val firstDay = chart.buckets.firstOrNull()?.date?.toEpochDay()
    val lastDay = chart.buckets.lastOrNull()?.date?.toEpochDay()
    LaunchedEffect(chart.period, firstDay, lastDay) {
        selectedEpochDay = chart.peakDate?.toEpochDay()
    }
    LaunchedEffect(chart.peakDate) {
        if (selectedEpochDay == null) selectedEpochDay = chart.peakDate?.toEpochDay()
    }

    val selectedBucket = chart.buckets.firstOrNull { it.date.toEpochDay() == selectedEpochDay }
    val peak = chart.peakDate
    val periodText = chartPeriodLabel(resources, chart.period)

    ProfileCard(modifier = modifier) {
        Column(modifier = Modifier.padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 16.dp)) {
            Text(
                text = resources.getString(R.string.profile_activity_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
            )
            Spacer(Modifier.height(12.dp))
            ProfileSegmentedControl(
                options = ChartPeriod.entries,
                selected = chart.period,
                label = { chartPeriodLabel(resources, it) },
                onSelect = onSelectPeriod,
            )
            Spacer(Modifier.height(14.dp))

            if (!chart.hasData || peak == null) {
                EmptyActivityChart()
            } else {
                Text(
                    text = resources.getString(
                        R.string.profile_peak_day,
                        weekdayName(resources, peak.dayOfWeek),
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = colors.onSurface,
                )
                Spacer(Modifier.height(10.dp))
                SelectedBucketLabel(
                    bucket = selectedBucket ?: chart.buckets.firstOrNull { it.date == peak },
                    showYear = peak.year != Instant.now().atZone(java.time.ZoneId.systemDefault()).year,
                )
                Spacer(Modifier.height(10.dp))
                val chartDescription = resources.getString(
                    R.string.profile_chart_description,
                    periodText,
                    weekdayName(resources, peak.dayOfWeek),
                    formatDuration(resources, chart.peakSeconds),
                )
                ActivityBarChart(
                    chart = chart,
                    selectedEpochDay = selectedEpochDay,
                    onSelect = { selectedEpochDay = it },
                    modifier = Modifier.semantics { contentDescription = chartDescription },
                )
            }
        }
    }
}

@Composable
private fun SelectedBucketLabel(
    bucket: ActivityBucket?,
    showYear: Boolean,
) {
    if (bucket == null) return
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = colors.primary.copy(alpha = 0.12f),
        contentColor = colors.onSurface,
    ) {
        Text(
            text = resources.getString(
                R.string.profile_chart_selected,
                formatChartDate(bucket.date, showYear),
                formatDuration(resources, bucket.seconds),
            ),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
private fun EmptyActivityChart() {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(colors.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.BarChart,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.profile_chart_empty_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = androidx.compose.ui.res.stringResource(R.string.profile_chart_empty_body),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ActivityBarChart(
    chart: ActivityChart,
    selectedEpochDay: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val colors = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val peak = chart.peakDate
    val maxSeconds = chart.buckets.maxOfOrNull { it.seconds }?.coerceAtLeast(1L) ?: 1L
    val count = chart.buckets.size
    val scrollable = count > 7

    LaunchedEffect(chart.period, count, scrollState.maxValue) {
        if (scrollable) scrollState.scrollTo(scrollState.maxValue)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(182.dp),
    ) {
        val gap = 5.dp
        val slotWidth: Dp = if (!scrollable) {
            val raw = (maxWidth - gap * (count - 1)) / count
            raw.coerceAtLeast(28.dp)
        } else {
            30.dp
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.Bottom,
        ) {
            chart.buckets.forEachIndexed { index, bucket ->
                val epochDay = bucket.date.toEpochDay()
                val isSelected = epochDay == selectedEpochDay
                val isPeak = peak != null && bucket.date == peak
                val barHeight = if (bucket.seconds <= 0L) {
                    3.dp
                } else {
                    (146.dp * (bucket.seconds.toFloat() / maxSeconds.toFloat()))
                        .coerceAtLeast(4.dp)
                }
                val barColor = when {
                    isPeak -> colors.primary
                    isSelected -> colors.primary.copy(alpha = 0.86f)
                    bucket.seconds > 0L -> colors.primary.copy(alpha = 0.34f)
                    else -> colors.outlineVariant.copy(alpha = 0.55f)
                }
                val dateText = formatChartDate(bucket.date, showYear = true)
                val durationText = formatDuration(resources, bucket.seconds)
                val description = resources.getString(
                    if (isPeak) R.string.profile_chart_bar_peak_description
                    else R.string.profile_chart_bar_description,
                    dateText,
                    durationText,
                )
                val label = bucketLabel(bucket, count, isSelected)
                Column(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .semantics {
                            contentDescription = description
                            selected = isSelected
                        }
                        .clickable { onSelect(epochDay) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        val shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                        Box(
                            modifier = Modifier
                                .width((slotWidth * 0.42f).coerceIn(5.dp, 16.dp))
                                .height(barHeight)
                                .clip(shape)
                                .background(barColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            width = 1.5.dp,
                                            color = colors.onSurface.copy(alpha = 0.55f),
                                            shape = shape,
                                        )
                                    } else {
                                        Modifier
                                    }
                                ),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = label,
                        color = if (isSelected) colors.onSurface else colors.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private fun bucketLabel(
    bucket: ActivityBucket,
    count: Int,
    isSelected: Boolean,
): String = when {
    count <= 31 -> bucket.date.dayOfMonth.toString()
    bucket.date.dayOfMonth == 1 -> {
        formatChartMonth(bucket.date)
    }

    isSelected -> bucket.date.dayOfMonth.toString()
    else -> ""
}

private fun chartPeriodLabel(resources: Resources, period: ChartPeriod): String = when (period) {
    ChartPeriod.WEEK -> resources.getString(R.string.profile_period_short_week)
    ChartPeriod.MONTH -> resources.getString(R.string.profile_period_short_month)
    ChartPeriod.ALL_TIME -> resources.getString(R.string.profile_period_short_all)
}
