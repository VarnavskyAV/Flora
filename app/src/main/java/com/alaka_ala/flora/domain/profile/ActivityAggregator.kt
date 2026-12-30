package com.alaka_ala.flora.domain.profile

import com.alaka_ala.flora.domain.profile.model.ActivityBucket
import com.alaka_ala.flora.domain.profile.model.ActivityChart
import com.alaka_ala.flora.domain.profile.model.ActivityStatistics
import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor

/**
 * Чистый расчёт статистики по сессиям. Время каждой сессии распределяется по
 * календарным дням, поэтому сессия через полночь не потеряется и не удвоится.
 */
object ActivityAggregator {

    fun statistics(
        sessions: List<AppSession>,
        period: StatsPeriod,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): ActivityStatistics {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val daily = dailySeconds(sessions, now, zone)
        val from = when (period) {
            StatsPeriod.ALL_TIME -> null
            StatsPeriod.WEEK ->
                today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatsPeriod.MONTH -> today.withDayOfMonth(1)
        }

        val periodDaily = daily.filterKeys { date ->
            date <= today && (from == null || date >= from)
        }
        val total = periodDaily.values.sum()
        val countedSessions = sessions.count { session ->
            allocations(session, now, zone).any { (date, seconds) ->
                seconds > 0L && date <= today && (from == null || date >= from)
            }
        }

        val weekdayTotals = periodDaily.entries
            .groupBy { it.key.dayOfWeek }
            .mapValues { (_, entries) -> entries.sumOf { it.value } }
            .filterValues { it > 0L }
        val favorite = weekdayTotals.maxWithOrNull(
            compareBy<Map.Entry<DayOfWeek, Long>> { it.value }
                .thenBy { -it.key.value }
        )?.key

        return ActivityStatistics(
            period = period,
            totalSeconds = total,
            averageSessionSeconds = if (countedSessions > 0) total / countedSessions else 0L,
            sessionCount = countedSessions,
            favoriteWeekday = favorite,
            streakDays = streak(daily, today),
            hasData = total > 0L,
        )
    }

    fun chart(
        sessions: List<AppSession>,
        period: ChartPeriod,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): ActivityChart {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val daily = dailySeconds(sessions, now, zone).filterKeys { it <= today }
        val firstDate = when (period) {
            ChartPeriod.WEEK -> today.minusDays(6)
            ChartPeriod.MONTH -> today.minusDays(29)
            ChartPeriod.ALL_TIME -> daily.keys.minOrNull() ?: today
        }
        val lastDate = if (firstDate > today) today else today
        val dates = generateSequence(firstDate) { date ->
            date.plusDays(1).takeIf { it <= lastDate }
        }.toList()
        val buckets = dates.map { date ->
            ActivityBucket(date = date, seconds = daily[date] ?: 0L)
        }.ifEmpty {
            listOf(ActivityBucket(date = today, seconds = daily[today] ?: 0L))
        }
        val total = buckets.sumOf { it.seconds }
        // Несколько секунд — ещё не повод рисовать график: пользователь увидит
        // понятный empty-state, а первые столбцы появятся после минуты активности.
        val enoughData = total >= MIN_CHART_TOTAL_SECONDS
        val peak = if (enoughData) {
            buckets.maxByOrNull { it.seconds }?.takeIf { it.seconds > 0L }
        } else {
            null
        }
        return ActivityChart(
            period = period,
            buckets = buckets,
            peakDate = peak?.date,
            peakSeconds = peak?.seconds ?: 0L,
            totalSeconds = total,
            hasData = enoughData,
        )
    }

    fun dailySeconds(
        sessions: List<AppSession>,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Map<LocalDate, Long> {
        val totals = mutableMapOf<LocalDate, Long>()
        sessions.forEach { session ->
            allocations(session, now, zone).forEach { (date, seconds) ->
                if (seconds > 0L) totals[date] = (totals[date] ?: 0L) + seconds
            }
        }
        return totals
    }

    fun streak(daily: Map<LocalDate, Long>, today: LocalDate): Int {
        var cursor = if ((daily[today] ?: 0L) > 0L) today else today.minusDays(1)
        var count = 0
        while ((daily[cursor] ?: 0L) > 0L) {
            count++
            cursor = cursor.minusDays(1)
        }
        return count
    }

    /** Эффективная длительность: незакрытая сессия досчитывается до момента [now]. */
    fun effectiveDurationSeconds(session: AppSession, now: Long): Long {
        val stored = session.durationSeconds.coerceAtLeast(0L)
        if (session.endedAt != null) return stored
        val elapsed = ((now - session.startedAt).coerceAtLeast(0L)) / 1_000L
        return maxOf(stored, elapsed)
    }

    /**
     * Делит секунды сессии между днями пропорционально пересечению с каждым днём.
     * Остаток от деления раздаётся дням с наибольшей дробной частью.
     */
    private fun allocations(
        session: AppSession,
        now: Long,
        zone: ZoneId,
    ): List<Pair<LocalDate, Long>> {
        if (session.startedAt > now) return emptyList()
        val totalSeconds = effectiveDurationSeconds(session, now)
        if (totalSeconds <= 0L) return emptyList()

        val startMs = session.startedAt
        val endMs = startMs + totalSeconds * 1_000L
        val overlaps = mutableListOf<Pair<LocalDate, Long>>()
        var cursor = startMs
        while (cursor < endMs) {
            val date = Instant.ofEpochMilli(cursor).atZone(zone).toLocalDate()
            val nextMidnight = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val segmentEnd = minOf(endMs, nextMidnight)
            val length = (segmentEnd - cursor).coerceAtLeast(1L)
            overlaps += date to length
            cursor = segmentEnd
        }
        if (overlaps.isEmpty()) return emptyList()
        if (overlaps.size == 1) return listOf(overlaps.first().first to totalSeconds)

        val totalMs = endMs - startMs
        val base = LongArray(overlaps.size)
        val fractions = DoubleArray(overlaps.size)
        var assigned = 0L
        overlaps.forEachIndexed { index, (_, length) ->
            val exact = totalSeconds.toDouble() * length.toDouble() / totalMs.toDouble()
            base[index] = floor(exact).toLong()
            fractions[index] = exact - base[index]
            assigned += base[index]
        }
        var remainder = totalSeconds - assigned
        val order = overlaps.indices.sortedWith(
            compareByDescending<Int> { fractions[it] }.thenBy { it }
        )
        var index = 0
        while (remainder > 0L && order.isNotEmpty()) {
            base[order[index % order.size]]++
            remainder--
            index++
        }
        return overlaps.indices.map { overlaps[it].first to base[it] }
    }

    private const val MIN_CHART_TOTAL_SECONDS = 60L
}
