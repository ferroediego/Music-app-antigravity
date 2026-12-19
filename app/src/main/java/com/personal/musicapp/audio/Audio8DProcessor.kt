package com.personal.musicapp.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Real-time stereo 8D spatial panning AudioProcessor for Media3 ExoPlayer.
 * Applies smooth equal-power sinusoidal left <-> right rotation to 16-bit stereo PCM
 * without requiring pipeline flushes when toggled on or off.
 */
@UnstableApi
class Audio8DProcessor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    @Volatile
    var rotationHz: Float = 0.14f

    private var phaseRad: Double = 0.0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount == 2) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        if (!enabled) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        processStereoPcm16(inputBuffer, outputBuffer, sampleRate)
        outputBuffer.flip()
    }

    internal fun processStereoPcm16(
        inputBuffer: ByteBuffer,
        outputBuffer: ByteBuffer,
        sampleRate: Int
    ) {
        val hz = rotationHz.coerceIn(0.04f, 0.80f).toDouble()
        val phaseStep = (2.0 * PI * hz) / sampleRate.toDouble()

        while (inputBuffer.remaining() >= 4) {
            val leftSample = inputBuffer.short.toInt()
            val rightSample = inputBuffer.short.toInt()

            val (leftGain, rightGain) = computeChannelGains(phaseRad)

            val outLeft = (leftSample * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val outRight = (rightSample * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            outputBuffer.putShort(outLeft.toShort())
            outputBuffer.putShort(outRight.toShort())

            phaseRad += phaseStep
            if (phaseRad >= 2.0 * PI) {
                phaseRad -= 2.0 * PI
            }
        }

        // Copy any trailing odd bytes safely
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
    }

    internal fun computeChannelGains(phase: Double): Pair<Float, Float> {
        // Equal-power pan in [-1, +1] with a 0.25 floor so neither ear drops completely silent
        val pan = sin(phase)
        val angle = (pan + 1.0) * (PI / 4.0)
        val left = (0.25 + 0.75 * cos(angle)).toFloat()
        val right = (0.25 + 0.75 * sin(angle)).toFloat()
        return left to right
    }

    override fun onFlush() {
        phaseRad = 0.0
    }

    override fun onReset() {
        phaseRad = 0.0
    }
}
