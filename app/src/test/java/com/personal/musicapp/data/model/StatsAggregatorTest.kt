package com.personal.musicapp.data.model

import com.personal.musicapp.data.local.MoodCheckInEntity
import com.personal.musicapp.data.local.PlayHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsAggregatorTest {

    private val zone = ZoneOffset.UTC
    private val now = LocalDate.of(2026, 12, 19) // Saturday Dec 19, 2026

    private fun epochAt(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(zone).toInstant().toEpochMilli() + 3_600_000L

    @Test
    fun aggregatesWeekMonthYearAndAllTimeWithPastNavigation() {
        val history = listOf(
            // Current week (Mon Dec 14 .. Sun Dec 20)
            PlayHistoryEntity(1, 101L, "Track A", "Artist One", epochAt(2026, 12, 18), 120_000L),
            PlayHistoryEntity(2, 101L, "Track A", "Artist One", epochAt(2026, 12, 16), 120_000L),
            PlayHistoryEntity(3, 102L, "Track B", "Artist Two", epochAt(2026, 12, 15), 180_000L),
            // Earlier in Dec 2026 (outside current week)
            PlayHistoryEntity(4, 102L, "Track B", "Artist Two", epochAt(2026, 12, 3), 180_000L),
            // Previous month (Nov 2026)
            PlayHistoryEntity(5, 103L, "Track C", "Artist Three", epochAt(2026, 11, 20), 200_000L),
            // Previous year (2025)
            PlayHistoryEntity(6, 104L, "Track D", "Artist Four", epochAt(2025, 6, 10), 240_000L)
        )

        val checkIns = listOf(
            MoodCheckInEntity(1, epochAt(2026, 12, 17), MoodCategory.HYPE.valence, MoodCategory.HYPE.arousal, "Hype")
        )

        // Current week: 3 plays, 2 distinct tracks, top track 101 (2 plays), dominant mood HYPE
        val week = StatsAggregator.aggregate(
            allHistory = history,
            tracksById = emptyMap(),
            trackMoods = emptyMap(),
            checkIns = checkIns,
            periodType = StatsPeriodType.WEEK,
            periodOffset = 0,
            nowDate = now,
            zoneId = zone
        )
        assertEquals(3, week.totalPlayCount)
        assertEquals(2, week.distinctTrackCount)
        assertEquals(101L, week.rankedTracks.first().trackId)
        assertEquals(2, week.rankedTracks.first().playCount)
        assertEquals(MoodCategory.HYPE, week.dominantMood)
        assertEquals(67, week.rankedArtists.first().percentage)

        // Current month (Dec 2026): 4 plays
        val dec = StatsAggregator.aggregate(
            allHistory = history,
            tracksById = emptyMap(),
            trackMoods = emptyMap(),
            checkIns = checkIns,
            periodType = StatsPeriodType.MONTH,
            periodOffset = 0,
            nowDate = now,
            zoneId = zone
        )
        assertEquals(4, dec.totalPlayCount)
        assertEquals("dezembro 2026", dec.range.navLabel)

        // Previous month navigation (Nov 2026, offset = -1): 1 play (Track C)
        val nov = StatsAggregator.aggregate(
            allHistory = history,
            tracksById = emptyMap(),
            trackMoods = emptyMap(),
            checkIns = emptyList(),
            periodType = StatsPeriodType.MONTH,
            periodOffset = -1,
            nowDate = now,
            zoneId = zone
        )
        assertEquals(1, nov.totalPlayCount)
        assertEquals(103L, nov.rankedTracks.first().trackId)
        assertEquals("novembro 2026", nov.range.navLabel)

        // Year 2026: 5 plays; Previous year 2025 (offset = -1): 1 play; All time: 6 plays
        val y2026 = StatsAggregator.aggregate(history, emptyMap(), emptyMap(), emptyList(), StatsPeriodType.YEAR, 0, now, zone)
        val y2025 = StatsAggregator.aggregate(history, emptyMap(), emptyMap(), emptyList(), StatsPeriodType.YEAR, -1, now, zone)
        val all = StatsAggregator.aggregate(history, emptyMap(), emptyMap(), emptyList(), StatsPeriodType.ALL_TIME, 0, now, zone)

        assertEquals(5, y2026.totalPlayCount)
        assertEquals(1, y2025.totalPlayCount)
        assertEquals(6, all.totalPlayCount)
        assertEquals("0:17:20", StatsAggregator.formatTotalTimeHms(all.totalListenedMs))
    }
}
