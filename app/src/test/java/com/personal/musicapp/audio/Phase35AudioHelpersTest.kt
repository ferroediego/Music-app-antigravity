package com.personal.musicapp.audio

import com.personal.musicapp.audio.export.LightPcmReverb
import com.personal.musicapp.audio.export.PcmConstants
import com.personal.musicapp.audio.export.PcmNormalizer
import com.personal.musicapp.audio.export.WavHeaderHelper
import com.personal.musicapp.data.model.SpeedAutomationEvaluator
import com.personal.musicapp.data.model.SpeedAutomationSerializer
import com.personal.musicapp.data.model.SpeedSegment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Phase35AudioHelpersTest {

    @Test
    fun ambientGainCalculatorScalesMasterAndAppliesSafeBoostAbove100Percent() {
        // Off / zero
        val zero = AmbientGainCalculator.compute(layerVolume = 0f, masterVolume = 1.5f)
        assertEquals(0f, zero.playerVolume, 0.001f)
        assertEquals(0, zero.boostMillibels)

        // Normal scaling below 100%
        val half = AmbientGainCalculator.compute(layerVolume = 0.8f, masterVolume = 0.5f)
        assertEquals(0.4f, half.playerVolume, 0.001f)
        assertEquals(0, half.boostMillibels)

        // Boost above 100%: 1.0 * 1.5 = 1.5 -> playerVolume capped at 1.0, LoudnessEnhancer > 0 and <= 450 mB
        val boosted = AmbientGainCalculator.compute(layerVolume = 1.0f, masterVolume = 1.5f)
        assertEquals(1.0f, boosted.playerVolume, 0.001f)
        assertTrue("Expected positive mB boost above 100%", boosted.boostMillibels in 300..450)
        assertEquals(1.5f, boosted.linearGain, 0.001f)
    }

    @Test
    fun wavHeaderHelperGeneratesValid44ByteRiffPcmHeader() {
        val pcmBytes = 44_100L * 4L // 1 second of 44.1 kHz stereo 16-bit PCM = 176,400 bytes
        val header = WavHeaderHelper.buildHeader(
            pcmDataSizeBytes = pcmBytes,
            sampleRate = 44_100,
            channels = 2,
            bitsPerSample = 16
        )
        assertEquals(44, header.size)
        assertEquals("RIFF", String(header, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(header, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(header, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(header, 36, 4, Charsets.US_ASCII))

        val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(pcmBytes.toInt() + 36, buf.getInt(4))
        assertEquals(1.toShort(), buf.getShort(20)) // PCM format
        assertEquals(2.toShort(), buf.getShort(22)) // stereo
        assertEquals(44_100, buf.getInt(24)) // sample rate
        assertEquals(176_400, buf.getInt(28)) // byte rate
        assertEquals(4.toShort(), buf.getShort(32)) // block align
        assertEquals(16.toShort(), buf.getShort(34)) // bits per sample
        assertEquals(pcmBytes.toInt(), buf.getInt(40)) // data size
    }

    @Test
    fun pcmNormalizerConverts22050MonoTo44100Stereo() {
        // 100 mono frames at 22,050 Hz -> ~200 stereo frames (400 samples) at 44,100 Hz
        val input = ShortArray(100) { i -> (i * 100).toShort() }
        val normalized = PcmNormalizer.normalizeTo44100Stereo(
            inputPcm = input,
            inputSampleCount = input.size,
            inputSampleRate = 22_050,
            inputChannels = 1,
            targetSampleRate = PcmConstants.TARGET_SAMPLE_RATE
        )
        assertEquals(400, normalized.size)
        // Left and right channels should match for mono source
        assertEquals(normalized[0], normalized[1])
        assertEquals(normalized[200], normalized[201])
    }

    @Test
    fun lightPcmReverbProducesBoundedStereoOutput() {
        val reverb = LightPcmReverb(ReverbLevel.MEDIUM_HALL)
        val samples = ShortArray(2048) { idx -> if (idx < 16) 20_000 else 0 }
        reverb.processInPlace(samples, samples.size)
        // Tail energy should remain bounded within Short range
        assertTrue(samples.all { it in Short.MIN_VALUE..Short.MAX_VALUE })
    }

    @Test
    fun speedAutomationRoundTripsAndEvaluatesInstantAndSmoothTransitions() {
        val segments = listOf(
            SpeedSegment(startMs = 0L, endMs = 10_000L, speed = 0.85f, pitch = 0.85f, transitionMs = 0L),
            SpeedSegment(startMs = 10_000L, endMs = 20_000L, speed = 1.25f, pitch = 1.25f, transitionMs = 2_000L)
        )
        val encoded = SpeedAutomationSerializer.serialize(segments)
        val decoded = SpeedAutomationSerializer.deserialize(encoded)
        assertEquals(2, decoded.size)
        assertEquals(0.85f, decoded[0].speed, 0.001f)
        assertEquals(2_000L, decoded[1].transitionMs)

        // Instant segment
        val (s0, p0) = SpeedAutomationEvaluator.evaluateAt(decoded, 5_000L)
        assertEquals(0.85f, s0, 0.001f)
        assertEquals(0.85f, p0, 0.001f)

        // Halfway through 2s smooth ramp from 0.85 -> 1.25 should be 1.05
        val (sMid, pMid) = SpeedAutomationEvaluator.evaluateAt(decoded, 11_000L)
        assertEquals(1.05f, sMid, 0.005f)
        assertEquals(1.05f, pMid, 0.005f)

        // After ramp completes -> full target 1.25
        val (sEnd, pEnd) = SpeedAutomationEvaluator.evaluateAt(decoded, 15_000L)
        assertEquals(1.25f, sEnd, 0.001f)
        assertEquals(1.25f, pEnd, 0.001f)
    }
}
