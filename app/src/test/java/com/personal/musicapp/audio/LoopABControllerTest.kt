package com.personal.musicapp.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LoopABControllerTest {

    @Test
    fun activatesOnlyWhenPointBIsAfterPointA() {
        val controller = LoopABController()
        assertFalse(controller.state.isActive)

        // Setting B before A does nothing
        controller.setPointB(10_000L)
        assertFalse(controller.state.isActive)

        // Set A at 10s, reject B at 10.2s (< 500ms gap), accept B at 20s
        controller.setPointA(10_000L)
        controller.setPointB(10_200L)
        assertFalse(controller.state.isActive)

        controller.setPointB(20_000L)
        assertTrue(controller.state.isActive)
        assertFalse(controller.state.shouldLoopBack(19_999L))
        assertTrue(controller.state.shouldLoopBack(20_000L))

        // Resetting A past B clears B
        controller.setPointA(25_000L)
        assertEquals(25_000L, controller.state.pointAMs)
        assertNull(controller.state.pointBMs)
        assertFalse(controller.state.isActive)

        controller.clear()
        assertNull(controller.state.pointAMs)
        assertNull(controller.state.pointBMs)
    }
}
