package com.personal.musicapp.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DspPresetAndFadeTest {

    @Test
    fun serializesAndDeserializesCustomEqBandsCleanly() {
        val bands = listOf(
            EqBandState(0, 60, 450, -1500, 1500),
            EqBandState(1, 230, -200, -1500, 1500),
            EqBandState(2, 910, 0, -1500, 1500),
            EqBandState(3, 3600, 300, -1500, 1500),
            EqBandState(4, 14000, 600, -1500, 1500)
        )
        val encoded = DspPresetSerializer.serializeEqBands(bands)
        assertEquals("0:450,1:-200,2:0,3:300,4:600", encoded)

        val decoded = DspPresetSerializer.deserializeEqBands(encoded)
        assertEquals(5, decoded.size)
        assertEquals(450.toShort(), decoded[0.toShort()])
        assertEquals((-200).toShort(), decoded[1.toShort()])
        assertEquals(600.toShort(), decoded[4.toShort()])

        assertTrue(DspPresetSerializer.deserializeEqBands("").isEmpty())
    }

    @Test
    fun fadeOutFollowsQuadraticPerceptualCurveAndClampsShortTracks() {
        // Normal 60s track with 4s fade-out: at 58s (2s left -> t = 0.5), quadratic gain = 0.25
        val midOut = FadeTransitionCalculator.evaluate(
            positionMs = 58_000L,
            durationMs = 60_000L,
            fadeOutSeconds = 4,
            fadeInSeconds = 4,
            fadeInActive = false,
            hasNextTrack = true,
            loopABActive = false,
            repeatOneActive = false
        )
        assertTrue(midOut.inActiveWindow)
        assertEquals(0.25f, midOut.gain, 0.005f)

        // End of track: reaches 0f cleanly
        val endOut = FadeTransitionCalculator.evaluate(
            positionMs = 60_000L,
            durationMs = 60_000L,
            fadeOutSeconds = 4,
            fadeInSeconds = 4,
            fadeInActive = false,
            hasNextTrack = true,
            loopABActive = false,
            repeatOneActive = false
        )
        assertEquals(0f, endOut.gain, 0.001f)

        // Very short 6s track with 10s configured fade-out -> clamped to half duration (3s)
        // At 4.5s (1.5s remaining -> t = 0.5 of 3s), gain = 0.25
        val shortTrackOut = FadeTransitionCalculator.evaluate(
            positionMs = 4_500L,
            durationMs = 6_000L,
            fadeOutSeconds = 10,
            fadeInSeconds = 10,
            fadeInActive = false,
            hasNextTrack = true,
            loopABActive = false,
            repeatOneActive = false
        )
        assertTrue(shortTrackOut.inActiveWindow)
        assertEquals(0.25f, shortTrackOut.gain, 0.005f)
    }

    @Test
    fun fadeInRunsOnlyWhenAutoTransitionFlagIsActive() {
        // Auto-transition fade-in active at 2s of 4s fade-in -> t = 0.5 -> gain = 0.25
        val autoIn = FadeTransitionCalculator.evaluate(
            positionMs = 2_000L,
            durationMs = 60_000L,
            fadeOutSeconds = 4,
            fadeInSeconds = 4,
            fadeInActive = true,
            hasNextTrack = true,
            loopABActive = false,
            repeatOneActive = false
        )
        assertTrue(autoIn.inActiveWindow)
        assertTrue(autoIn.keepFadeInActive)
        assertEquals(0.25f, autoIn.gain, 0.005f)

        // Manual start (fadeInActive = false): stays at full 1f volume
        val manualStart = FadeTransitionCalculator.evaluate(
            positionMs = 500L,
            durationMs = 60_000L,
            fadeOutSeconds = 4,
            fadeInSeconds = 4,
            fadeInActive = false,
            hasNextTrack = true,
            loopABActive = false,
            repeatOneActive = false
        )
        assertFalse(manualStart.inActiveWindow)
        assertEquals(1f, manualStart.gain, 0.001f)
    }
}
