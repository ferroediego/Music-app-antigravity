package com.personal.musicapp.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerControllerTest {

    @Test
    fun countsDownFadesVolumeAndStopsAtZero() {
        val controller = SleepTimerController(fadeOutWindowMs = 5_000L)
        assertFalse(controller.state.isActive)

        val startMs = 100_000L
        controller.startMinutes(minutes = 1, nowMs = startMs)
        assertTrue(controller.state.isActive)
        assertEquals(60_000L, controller.state.remainingMs)

        // Halfway through: full volume, should not pause
        val mid = controller.tick(nowMs = startMs + 30_000L)
        assertFalse(mid.shouldPauseNow)
        assertEquals(1.0f, mid.volumeMultiplier, 0.001f)
        assertEquals(30_000L, mid.state.remainingMs)

        // 2.5 seconds remaining: 50% volume fade-out
        val fade = controller.tick(nowMs = startMs + 57_500L)
        assertFalse(fade.shouldPauseNow)
        assertEquals(0.5f, fade.volumeMultiplier, 0.01f)
        assertEquals(2_500L, fade.state.remainingMs)

        // Expired: triggers pause and resets state
        val end = controller.tick(nowMs = startMs + 60_000L)
        assertTrue(end.shouldPauseNow)
        assertEquals(0.0f, end.volumeMultiplier, 0.001f)
        assertFalse(end.state.isActive)
        assertNull(end.state.remainingMs)
    }

    @Test
    fun supportsEndOfTrackModeAndCancel() {
        val controller = SleepTimerController()
        controller.startEndOfTrack()
        assertTrue(controller.state.isActive)
        assertTrue(controller.state.stopAtEndOfTrack)
        assertNull(controller.state.remainingMs)

        val tick = controller.tick()
        assertFalse(tick.shouldPauseNow)
        assertEquals(1.0f, tick.volumeMultiplier, 0.001f)

        controller.cancel()
        assertFalse(controller.state.isActive)
        assertFalse(controller.state.stopAtEndOfTrack)
    }
}
