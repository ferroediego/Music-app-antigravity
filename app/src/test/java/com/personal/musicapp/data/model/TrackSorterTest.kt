package com.personal.musicapp.data.model

import com.personal.musicapp.data.scanner.TrackMetadataExtractor
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackSorterTest {

    private data class StubTrack(
        val id: Long,
        val title: String,
        val artist: String,
        val album: String,
        val dateAddedSec: Long,
        val durationMs: Long
    )

    private val sample = listOf(
        StubTrack(1L, "Beta", "Zeta", "Album B", 100L, 200_000L),
        StubTrack(2L, "Alpha", "Beta", "Album C", 300L, 120_000L),
        StubTrack(3L, "Gamma", "Alpha", "Album A", 200L, 310_000L)
    )

    private fun sort(order: TrackSortOrder, playCounts: Map<Long, Int> = emptyMap()): List<Long> {
        return TrackSorter.sortByFields(
            items = sample,
            order = order,
            idOf = { it.id },
            titleOf = { it.title },
            artistOf = { it.artist },
            albumOf = { it.album },
            dateAddedSecOf = { it.dateAddedSec },
            durationMsOf = { it.durationMs },
            playCounts = playCounts
        ).map { it.id }
    }

    @Test
    fun sortsByAllNineCriteriaCorrectly() {
        assertEquals(listOf(2L, 1L, 3L), sort(TrackSortOrder.NAME_ASC))
        assertEquals(listOf(3L, 1L, 2L), sort(TrackSortOrder.NAME_DESC))
        assertEquals(listOf(2L, 3L, 1L), sort(TrackSortOrder.DATE_ADDED_DESC))
        assertEquals(listOf(1L, 3L, 2L), sort(TrackSortOrder.DATE_ADDED_ASC))
        assertEquals(listOf(3L, 2L, 1L), sort(TrackSortOrder.ARTIST_ASC))
        assertEquals(listOf(3L, 1L, 2L), sort(TrackSortOrder.ALBUM_ASC))
        assertEquals(listOf(3L, 1L, 2L), sort(TrackSortOrder.DURATION_DESC))
        assertEquals(listOf(2L, 1L, 3L), sort(TrackSortOrder.DURATION_ASC))
        assertEquals(
            listOf(1L, 3L, 2L),
            sort(TrackSortOrder.MOST_PLAYED, playCounts = mapOf(1L to 12, 3L to 5, 2L to 1))
        )
    }

    @Test
    fun formatsChannelsSafelyAndLocationBreadcrumbCleanly() {
        assertEquals("[desconhecido]", TrackMetadataExtractor.formatChannelCount(-14))
        assertEquals("[desconhecido]", TrackMetadataExtractor.formatChannelCount(0))
        assertEquals("Mono (1)", TrackMetadataExtractor.formatChannelCount(1))
        assertEquals("Estéreo (2)", TrackMetadataExtractor.formatChannelCount(2))
        assertEquals("5.1 Surround (6)", TrackMetadataExtractor.formatChannelCount(6))

        assertEquals(
            "Armazenamento interno › Download › Midia › Audios › Music",
            TrackMetadataExtractor.formatLocationBreadcrumb("/storage/emulated/0/Download/Midia/Audios/Music/RELAX.m4a")
        )
    }
}
