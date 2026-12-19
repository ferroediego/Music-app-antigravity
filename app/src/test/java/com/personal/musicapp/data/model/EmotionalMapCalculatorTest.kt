package com.personal.musicapp.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class EmotionalMapCalculatorTest {

    private data class TestPoint(val id: Long, val valence: Float, val arousal: Float)

    @Test
    fun computesCentroidForMultiMoodTrack() {
        assertNull(EmotionalMapCalculator.computeTrackCoordinates(emptyList()))

        val coords = EmotionalMapCalculator.computeTrackCoordinates(
            listOf(MoodCategory.FELIZ, MoodCategory.TRISTE)
        )
        assertNotNull(coords)
        assertEquals(0.0f, coords!!.first, 0.001f)
        assertEquals(-0.025f, coords.second, 0.001f)
    }

    @Test
    fun ranksTracksByEuclideanDistanceOn2DMap() {
        val points = listOf(
            TestPoint(1L, MoodCategory.FELIZ.valence, MoodCategory.FELIZ.arousal),
            TestPoint(2L, MoodCategory.TRISTE.valence, MoodCategory.TRISTE.arousal),
            TestPoint(3L, MoodCategory.HYPE.valence, MoodCategory.HYPE.arousal)
        )

        // Query near Triste (-0.80, -0.50)
        val nearSad = EmotionalMapCalculator.rankByDistance(
            items = points,
            valenceOf = { it.valence },
            arousalOf = { it.arousal },
            targetValence = -0.75f,
            targetArousal = -0.45f
        )
        assertEquals(3, nearSad.size)
        assertEquals(2L, nearSad.first().first.id)

        // Query near Hype (+0.65, +0.90)
        val nearHype = EmotionalMapCalculator.rankByDistance(
            items = points,
            valenceOf = { it.valence },
            arousalOf = { it.arousal },
            targetValence = 0.60f,
            targetArousal = 0.95f
        )
        assertEquals(3L, nearHype.first().first.id)

        assertEquals(MoodCategory.RELAXADO, EmotionalMapCalculator.nearestMoodCategory(0.35f, -0.85f))
    }
}
