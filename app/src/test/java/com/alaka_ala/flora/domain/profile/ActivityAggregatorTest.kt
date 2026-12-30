package com.alaka_ala.flora.domain.profile

import com.alaka_ala.flora.domain.profile.model.AppSession
import com.alaka_ala.flora.domain.profile.model.ChartPeriod
import com.alaka_ala.flora.domain.profile.model.StatsPeriod
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivityAggregatorTest {

    private val zone = ZoneOffset.UTC
    private val now = millis(2026, 12, 16, 12, 0) // среда

    @Test
    fun sessionAcrossMidnight_isSplitBetweenDaysWithoutLosingSeconds() {
        val start = millis(2026, 1, 1, 23, 59, 30)
        val session = AppSession(
            sessionId = "midnight",
            startedAt = start,
            endedAt = start + 60_000L,
            durationSeconds = 60L,
        )
        val daily = ActivityAggregator.dailySeconds(listOf(session), now = start + 60_000L, zone = zone)
        assertEquals(30L, daily[LocalDate.of(2026, 1, 1)])
        assertEquals(30L, daily[LocalDate.of(2026, 1, 2)])
        assertEquals(60L, daily.values.sum())
    }

    @Test
    fun statistics_respectPeriodsAverageSessionsFavoriteDayAndStreak() {
        val sessions = listOf(
            session("a", 2026, 12, 15, 10, 0, 600L), // вторник
            session("b", 2026, 12, 16, 9, 0, 1_200L), // среда
            session("c", 2026, 12, 10, 9, 0, 300L), // четверг, входит в месяц
            session("d", 2026, 11, 30, 9, 0, 300L), // понедельник, только всё время
        )

        val week = ActivityAggregator.statistics(sessions, StatsPeriod.WEEK, now, zone)
        assertEquals(1_800L, week.totalSeconds)
        assertEquals(2, week.sessionCount)
        assertEquals(900L, week.averageSessionSeconds)
        assertEquals(DayOfWeek.WEDNESDAY, week.favoriteWeekday)
        assertEquals(2, week.streakDays)
        assertTrue(week.hasData)

        val month = ActivityAggregator.statistics(sessions, StatsPeriod.MONTH, now, zone)
        assertEquals(2_100L, month.totalSeconds)
        assertEquals(3, month.sessionCount)
        assertEquals(700L, month.averageSessionSeconds)
        assertEquals(DayOfWeek.WEDNESDAY, month.favoriteWeekday)

        val all = ActivityAggregator.statistics(sessions, StatsPeriod.ALL_TIME, now, zone)
        assertEquals(2_400L, all.totalSeconds)
        assertEquals(4, all.sessionCount)
        assertEquals(600L, all.averageSessionSeconds)
        assertEquals(2, all.streakDays)
    }

    @Test
    fun streak_survivesUntilEndOfDay_andBreaksAfterMissedYesterday() {
        val yesterday = session("y", 2026, 12, 15, 20, 0, 120L)
        val stats = ActivityAggregator.statistics(listOf(yesterday), StatsPeriod.ALL_TIME, now, zone)
        assertEquals(1, stats.streakDays)

        val old = session("old", 2026, 12, 14, 20, 0, 120L)
        val broken = ActivityAggregator.statistics(listOf(old), StatsPeriod.ALL_TIME, now, zone)
        assertEquals(0, broken.streakDays)
    }

    @Test
    fun chart_returnsRequestedNumberOfDays_andFindsPeak() {
        val sessions = listOf(
            session("a", 2026, 12, 15, 10, 0, 600L),
            session("b", 2026, 12, 16, 9, 0, 1_200L),
            session("c", 2026, 12, 10, 9, 0, 300L),
            session("d", 2026, 11, 30, 9, 0, 300L),
        )
        val week = ActivityAggregator.chart(sessions, ChartPeriod.WEEK, now, zone)
        assertEquals(7, week.buckets.size)
        assertEquals(LocalDate.of(2026, 12, 10), week.buckets.first().date)
        assertEquals(LocalDate.of(2026, 12, 16), week.buckets.last().date)
        assertEquals(2_100L, week.totalSeconds)
        assertEquals(LocalDate.of(2026, 12, 16), week.peakDate)
        assertEquals(1_200L, week.peakSeconds)
        assertTrue(week.hasData)

        val month = ActivityAggregator.chart(sessions, ChartPeriod.MONTH, now, zone)
        assertEquals(30, month.buckets.size)
        assertEquals(LocalDate.of(2026, 11, 17), month.buckets.first().date)
        assertEquals(2_400L, month.totalSeconds)
        assertEquals(LocalDate.of(2026, 12, 16), month.peakDate)

        val all = ActivityAggregator.chart(sessions, ChartPeriod.ALL_TIME, now, zone)
        assertEquals(17, all.buckets.size)
        assertEquals(LocalDate.of(2026, 11, 30), all.buckets.first().date)
        assertEquals(LocalDate.of(2026, 12, 16), all.buckets.last().date)
        assertEquals(2_400L, all.totalSeconds)
    }

    @Test
    fun emptyData_hasNoPeakAndStillDrawsEmptyBuckets() {
        val week = ActivityAggregator.chart(emptyList(), ChartPeriod.WEEK, now, zone)
        assertEquals(7, week.buckets.size)
        assertFalse(week.hasData)
        assertNull(week.peakDate)
        assertEquals(0L, week.totalSeconds)

        val all = ActivityAggregator.chart(emptyList(), ChartPeriod.ALL_TIME, now, zone)
        assertEquals(1, all.buckets.size)
        assertEquals(LocalDate.of(2026, 12, 16), all.buckets.single().date)
        assertFalse(all.hasData)
    }

    @Test
    fun chart_staysEmptyWhileActivityIsShorterThanAMinute() {
        val brief = listOf(session("brief", 2026, 12, 16, 11, 59, 59L))
        val chart = ActivityAggregator.chart(brief, ChartPeriod.WEEK, now, zone)
        assertFalse(chart.hasData)
        assertNull(chart.peakDate)
        assertEquals(59L, chart.totalSeconds)

        val enough = listOf(session("enough", 2026, 12, 16, 11, 59, 60L))
        val ready = ActivityAggregator.chart(enough, ChartPeriod.WEEK, now, zone)
        assertTrue(ready.hasData)
        assertEquals(LocalDate.of(2026, 12, 16), ready.peakDate)
    }

    @Test
    fun openSession_isCountedUpToNow_andZeroDurationDoesNotCount() {
        val started = now - 120_000L
        val open = AppSession(
            sessionId = "open",
            startedAt = started,
            endedAt = null,
            durationSeconds = 30L,
        )
        assertEquals(120L, ActivityAggregator.effectiveDurationSeconds(open, now))
        val stats = ActivityAggregator.statistics(listOf(open), StatsPeriod.ALL_TIME, now, zone)
        assertEquals(120L, stats.totalSeconds)
        assertEquals(1, stats.sessionCount)
        assertEquals(DayOfWeek.WEDNESDAY, stats.favoriteWeekday)

        val zero = AppSession(
            sessionId = "zero",
            startedAt = now,
            endedAt = now,
            durationSeconds = 0L,
        )
        val empty = ActivityAggregator.statistics(listOf(zero), StatsPeriod.ALL_TIME, now, zone)
        assertFalse(empty.hasData)
        assertEquals(0, empty.sessionCount)
    }

    private fun session(
        id: String,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        durationSeconds: Long,
    ): AppSession {
        val start = millis(year, month, day, hour, minute)
        return AppSession(
            sessionId = id,
            startedAt = start,
            endedAt = start + durationSeconds * 1_000L,
            durationSeconds = durationSeconds,
        )
    }

    private fun millis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
    ): Long = LocalDateTime.of(year, month, day, hour, minute, second)
        .toInstant(ZoneOffset.UTC)
        .toEpochMilli()
}
