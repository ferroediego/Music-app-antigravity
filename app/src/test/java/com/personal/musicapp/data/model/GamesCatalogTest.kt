package com.personal.musicapp.data.model

import com.personal.musicapp.ui.games.GameBridgeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GamesCatalogTest {

    @Test
    fun allSixMoodCategoriesHaveRecommendedExperiences() {
        assertEquals(9, GamesCatalog.allExperiences.size)
        assertEquals(2, GamesCatalog.scenes3D.size)
        assertEquals(7, GamesCatalog.miniGames2D.size)
        assertTrue(GamesCatalog.findById("light_sequence") != null)
        assertTrue(GamesCatalog.findById("schulte_grid") != null)
        assertTrue(GamesCatalog.findById("stroop_focus") != null)

        MoodCategory.entries.forEach { mood ->
            val recs = GamesCatalog.recommendedForMood(mood)
            assertTrue("Expected >= 1 recommended experience for mood ${mood.key}", recs.isNotEmpty())
            assertTrue(
                "All recommendations for ${mood.key} must include ${mood.key}",
                recs.all { mood in it.recommendedMoods }
            )
        }
    }

    @Test
    fun filterByMoodNullReturnsAllAndKeepScreenOnIsRestrictedTo3DScenes() {
        assertEquals(GamesCatalog.allExperiences, GamesCatalog.filterByMood(null))

        val keepAwakeIds = GamesCatalog.allExperiences.filter { it.keepScreenOn }.map { it.id }.toSet()
        assertEquals(setOf("flower_field", "endless_road"), keepAwakeIds)

        val defaultRecs = GamesCatalog.recommendedForMood(null)
        assertEquals(4, defaultRecs.size)
    }

    @Test
    fun bridgeStateJsonEscapesSpecialCharactersSafely() {
        val state = GameBridgeState(
            fpsLimit = 30,
            graphicsQuality = "BALANCED",
            currentMood = "NOSTALGICO",
            accentColorHex = GameBridgeState.argbToHex(0xFF7C5CFFL),
            isDarkTheme = true,
            trackTitle = "Night \"Drive\" \\ Part 1\n<Remix>",
            trackArtist = "Artista\tEspecial",
            isPlaying = true,
            audioVolume = 0.75f,
            highScore = 42,
            safeTopDp = 38
        )

        val json = state.toJson()
        assertTrue(json.contains("\"fpsLimit\":30"))
        assertTrue(json.contains("\"graphicsQuality\":\"BALANCED\""))
        assertTrue(json.contains("\"accentColorHex\":\"#7C5CFF\""))
        assertTrue(json.contains("\"trackTitle\":\"Night \\\"Drive\\\" \\\\ Part 1\\n\\u003CRemix\\u003E\""))
        assertTrue(json.contains("\"trackArtist\":\"Artista\\tEspecial\""))
        assertTrue(json.contains("\"isPlaying\":true"))
        assertTrue(json.contains("\"highScore\":42"))
        assertTrue(json.contains("\"safeTopDp\":38"))
        // Ensure raw unescaped newlines or quotes cannot break JS injection
        assertFalse(json.contains("\n"))
    }

    @Test
    fun highScoresCodecRoundTripsAndIgnoresMalformedEntries() {
        val original = mapOf(
            "flappy" to 28,
            "zen_bubbles" to 140,
            "focus_orbit" to 19,
            "light_sequence" to 9,
            "schulte_grid" to 432,
            "stroop_focus" to 31
        )
        val encoded = GameHighScoresCodec.encode(original)
        val decoded = GameHighScoresCodec.decode(encoded)
        assertEquals(original, decoded)

        val resilient = GameHighScoresCodec.decode("flappy=12;broken;=5;neg=-4;constellations=7")
        assertEquals(mapOf("flappy" to 12, "constellations" to 7), resilient)
    }
}
