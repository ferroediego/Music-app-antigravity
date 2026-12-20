package com.personal.musicapp.data.model

import com.personal.musicapp.data.local.PlayHistoryEntity
import com.personal.musicapp.data.local.TrackMetaEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class SmartPlaylistEvaluatorTest {

    private data class StubTrack(
        val id: Long,
        val title: String,
        val durationMs: Long,
        val dateAddedSec: Long,
        val dateModifiedSec: Long = dateAddedSec
    )

    private val zone = ZoneOffset.UTC
    private val nowMs = LocalDateTime.of(2026, 12, 20, 12, 0).toInstant(zone).toEpochMilli()
    private val nowSec = nowMs / 1000L
    private val daySec = 86_400L

    private fun eval(
        def: SmartPlaylistDefinition,
        tracks: List<StubTrack>,
        meta: Map<Long, TrackMetaEntity> = emptyMap(),
        history: List<PlayHistoryEntity> = emptyList(),
        moods: Map<Long, Set<MoodCategory>> = emptyMap(),
        currentMood: MoodCategory? = null
    ): List<Long> = SmartPlaylistEvaluator.evaluateByFields(
        definition = def,
        items = tracks,
        idOf = { it.id },
        titleOf = { it.title },
        durationMsOf = { it.durationMs },
        dateAddedSecOf = { it.dateAddedSec },
        dateModifiedSecOf = { it.dateModifiedSec },
        trackMetaMap = meta,
        allPlayHistory = history,
        trackMoods = moods,
        currentUserMood = currentMood,
        nowMs = nowMs,
        zoneId = zone
    ).map { it.id }

    private val sampleTracks = listOf(
        StubTrack(1L, "Alfa", 180_000L, dateAddedSec = nowSec - 2 * daySec),
        StubTrack(2L, "Beta", 240_000L, dateAddedSec = nowSec - 45 * daySec),
        StubTrack(3L, "Gama", 90_000L, dateAddedSec = nowSec - 10 * daySec),
        StubTrack(4L, "Delta", 300_000L, dateAddedSec = nowSec - 100 * daySec)
    )

    private val sampleMeta = mapOf(
        1L to TrackMetaEntity(1L, isFavorite = true, playCount = 4, lastPlayedAt = nowMs - 1_000L),
        2L to TrackMetaEntity(2L, isFavorite = true, playCount = 1, lastPlayedAt = nowMs - 50_000_000L),
        3L to TrackMetaEntity(3L, isFavorite = false, playCount = 0, lastPlayedAt = null),
        4L to TrackMetaEntity(4L, isFavorite = false, playCount = 7, lastPlayedAt = nowMs - 10_000L)
    )

    private val sampleHistory = listOf(
        PlayHistoryEntity(1L, 1L, "Alfa", "A", nowMs - 2_000L, 180_000L),
        PlayHistoryEntity(2L, 1L, "Alfa", "A", nowMs - 4_000L, 180_000L),
        PlayHistoryEntity(3L, 4L, "Delta", "D", nowMs - 6_000L, 300_000L),
        PlayHistoryEntity(4L, 2L, "Beta", "B", LocalDateTime.of(2026, 11, 10, 12, 0).toInstant(zone).toEpochMilli(), 240_000L)
    )

    private val sampleMoods = mapOf(
        1L to setOf(MoodCategory.FELIZ, MoodCategory.FOCO),
        2L to setOf(MoodCategory.RELAXADO),
        3L to setOf(MoodCategory.FOCO),
        4L to setOf(MoodCategory.HYPE, MoodCategory.FOCO)
    )

    @Test
    fun builtInDefaults_evaluateExpectedTracks() {
        val defaults = DefaultSmartPlaylists.all().associateBy { it.id }

        // 1. Mais tocadas do mês (Dec 2026): track 1 (2 plays) then track 4 (1 play)
        assertEquals(
            listOf(1L, 4L),
            eval(defaults.getValue(DefaultSmartPlaylists.ID_TOP_MONTH), sampleTracks, sampleMeta, sampleHistory, sampleMoods)
        )

        // 2. Favoritas: track 1 (recent) then track 2 (older)
        assertEquals(
            listOf(1L, 2L),
            eval(defaults.getValue(DefaultSmartPlaylists.ID_FAVORITES), sampleTracks, sampleMeta, sampleHistory, sampleMoods)
        )

        // 3. Adicionadas recentemente (30 days): track 1 (-2d), track 3 (-10d)
        assertEquals(
            listOf(1L, 3L),
            eval(defaults.getValue(DefaultSmartPlaylists.ID_RECENT_30D), sampleTracks, sampleMeta, sampleHistory, sampleMoods)
        )

        // 4. Nunca ouvidas: track 3 only
        assertEquals(
            listOf(3L),
            eval(defaults.getValue(DefaultSmartPlaylists.ID_NEVER_PLAYED), sampleTracks, sampleMeta, sampleHistory, sampleMoods)
        )

        // 5a. Vibe do Humor Atual without check-in -> empty
        assertTrue(
            eval(defaults.getValue(DefaultSmartPlaylists.ID_CURRENT_MOOD), sampleTracks, sampleMeta, sampleHistory, sampleMoods, currentMood = null).isEmpty()
        )

        // 5b. Vibe do Humor Atual = FOCO -> tracks 1, 3, 4 sorted by plays/default
        val focoIds = eval(defaults.getValue(DefaultSmartPlaylists.ID_CURRENT_MOOD), sampleTracks, sampleMeta, sampleHistory, sampleMoods, currentMood = MoodCategory.FOCO)
        assertEquals(setOf(1L, 3L, 4L), focoIds.toSet())
    }

    @Test
    fun customCombinedRule_filtersByMoodDurationMinPlaysAndLimit() {
        val custom = SmartPlaylistDefinition(
            id = "custom_focus_long",
            name = "Foco Longo",
            rule = SmartPlaylistRule(
                moodKey = MoodCategory.FOCO.key,
                minDurationMs = 150_000L,
                minPlays = 2,
                sortBy = SmartPlaylistSortOrder.MOST_PLAYED,
                limit = 1
            )
        )
        // Tracks matching mood=FOCO, dur>=150s, plays>=2 are 4 (7 plays) and 1 (4 plays); limit=1 -> [4]
        assertEquals(listOf(4L), eval(custom, sampleTracks, sampleMeta, sampleHistory, sampleMoods))
    }

    @Test
    fun smartPlaylistCodec_roundTripAndMalformedFallback() {
        val custom = SmartPlaylistDefinition(
            id = "custom_x",
            name = "Mix Zen",
            rule = SmartPlaylistRule(
                moodKey = "relaxado",
                addedWithinDays = 90,
                sortBy = SmartPlaylistSortOrder.DURATION_DESC,
                limit = 20
            )
        )
        val encoded = SmartPlaylistCodec.encode(DefaultSmartPlaylists.all() + custom)
        val decoded = SmartPlaylistCodec.decode(encoded)
        assertEquals(DefaultSmartPlaylists.all().size + 1, decoded.size)
        assertEquals("Mix Zen", decoded.last().name)
        assertEquals(90, decoded.last().rule.addedWithinDays)
        assertEquals(SmartPlaylistSortOrder.DURATION_DESC, decoded.last().rule.sortBy)

        // Malformed / blank falls back safely to defaults
        assertEquals(DefaultSmartPlaylists.all().size, SmartPlaylistCodec.decode("").size)
        assertEquals(DefaultSmartPlaylists.all().size, SmartPlaylistCodec.decode("corrupted!").size)
    }
}
