package com.trackmygymgains.ui.history

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class HistoryMonthGroupingTest {

    private fun item(id: Long, startedAt: String) = HistoryItem(
        sessionId = id,
        dayName = "FULL BODY",
        startedAt = Instant.parse(startedAt).toEpochMilli(),
        durationMillis = 0,
        doneSets = 0,
        plannedSets = null,
    )

    // Newest first, as the ViewModel delivers them: January 2027, two in December 2026, one in November 2026.
    private val newestFirst = listOf(
        item(1, "2027-01-05T10:00:00Z"),
        item(2, "2026-12-28T10:00:00Z"),
        item(3, "2026-12-03T10:00:00Z"),
        item(4, "2026-11-20T10:00:00Z"),
    )

    @Test
    fun groupsByMonthKeepingTheInputOrder() {
        val groups = groupByMonth(newestFirst, ZoneOffset.UTC)

        assertEquals(
            listOf(YearMonth.of(2027, 1), YearMonth.of(2026, 12), YearMonth.of(2026, 11)),
            groups.map { it.yearMonth },
        )
        assertEquals(listOf(1L), groups[0].items.map { it.sessionId })
        assertEquals(listOf(2L, 3L), groups[1].items.map { it.sessionId })
        assertEquals(listOf(4L), groups[2].items.map { it.sessionId })
    }

    @Test
    fun decemberAndJanuaryOfDifferentYearsAreSeparateGroups() {
        val groups = groupByMonth(
            listOf(item(1, "2027-01-02T09:00:00Z"), item(2, "2026-12-31T09:00:00Z")),
            ZoneOffset.UTC,
        )

        assertEquals(2, groups.size)
        assertEquals("Gennaio 2027", monthTitle(groups[0].yearMonth, Locale.ITALIAN))
        assertEquals("Dicembre 2026", monthTitle(groups[1].yearMonth, Locale.ITALIAN))
    }

    @Test
    fun monthIsTakenInTheGivenZone() {
        // 23:30 UTC on 31 December is already 1 January in Rome (UTC+1).
        val rome = java.time.ZoneId.of("Europe/Rome")
        val groups = groupByMonth(listOf(item(1, "2026-12-31T23:30:00Z")), rome)

        assertEquals(YearMonth.of(2027, 1), groups.single().yearMonth)
    }

    @Test
    fun emptyListHasNoGroups() {
        assertEquals(emptyList<HistoryMonth>(), groupByMonth(emptyList(), ZoneOffset.UTC))
    }

    @Test
    fun monthTitleIsCapitalisedItalian() {
        assertEquals("Dicembre 2026", monthTitle(YearMonth.of(2026, 12), Locale.ITALIAN))
        assertEquals("Novembre 2026", monthTitle(YearMonth.of(2026, 11), Locale.ITALIAN))
    }
}
