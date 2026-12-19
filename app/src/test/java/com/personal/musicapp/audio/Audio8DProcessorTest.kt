package com.personal.musicapp.audio

import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI

@UnstableApi
class Audio8DProcessorTest {

    @Test
    fun computeChannelGainsSpansLeftAndRightSmoothly() {
        val processor = Audio8DProcessor()

        // Center (phase = 0 -> pan = 0): symmetric left and right gains
        val (lCenter, rCenter) = processor.computeChannelGains(0.0)
        assertEquals(lCenter, rCenter, 0.001f)
        assertTrue(lCenter > 0.7f)

        // Pan right (phase = PI / 2 -> pan = +1): right > left
        val (lRight, rRight) = processor.computeChannelGains(PI / 2.0)
        assertTrue(rRight > lRight)
        assertEquals(1.0f, rRight, 0.001f)
        assertEquals(0.25f, lRight, 0.001f)

        // Pan left (phase = 3 * PI / 2 -> pan = -1): left > right
        val (lLeft, rLeft) = processor.computeChannelGains(3.0 * PI / 2.0)
        assertTrue(lLeft > rLeft)
        assertEquals(1.0f, lLeft, 0.001f)
        assertEquals(0.25f, rLeft, 0.001f)
    }

    @Test
    fun processStereoPcm16PreservesSampleCountWithoutOverflow() {
        val processor = Audio8DProcessor().apply {
            enabled = true
            rotationHz = 0.25f
        }

        val frameCount = 512
        val input = ByteBuffer.allocate(frameCount * 4).order(ByteOrder.LITTLE_ENDIAN)
        val output = ByteBuffer.allocate(frameCount * 4).order(ByteOrder.LITTLE_ENDIAN)

        repeat(frameCount) {
            input.putShort(Short.MAX_VALUE)
            input.putShort(Short.MIN_VALUE)
        }
        input.flip()

        processor.processStereoPcm16(input, output, sampleRate = 44_100)
        output.flip()

        assertEquals(frameCount * 4, output.remaining())
        // Verify output remains valid non-zero 16-bit PCM
        val firstLeft = output.short.toInt()
        val firstRight = output.short.toInt()
        assertTrue(firstLeft > 0)
        assertTrue(firstRight < 0)
    }
}
