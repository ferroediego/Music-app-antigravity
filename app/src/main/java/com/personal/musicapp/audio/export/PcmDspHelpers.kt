package com.personal.musicapp.audio.export

import android.content.Context
import com.personal.musicapp.audio.AmbientGainCalculator
import com.personal.musicapp.audio.AmbientLayer
import com.personal.musicapp.audio.ReverbLevel
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt
import kotlin.math.tanh

object PcmConstants {
    const val TARGET_SAMPLE_RATE = 44_100
    const val TARGET_CHANNELS = 2
    const val BYTES_PER_FRAME = TARGET_CHANNELS * 2 // 16-bit stereo = 4 bytes/frame
}

/**
 * Pure WAV header generator and patcher (RIFF PCM 16-bit).
 */
object WavHeaderHelper {

    fun buildHeader(
        pcmDataSizeBytes: Long,
        sampleRate: Int = PcmConstants.TARGET_SAMPLE_RATE,
        channels: Int = PcmConstants.TARGET_CHANNELS,
        bitsPerSample: Int = 16
    ): ByteArray {
        val byteRate = sampleRate.toLong() * channels * (bitsPerSample / 8)
        val blockAlign = (channels * (bitsPerSample / 8)).toShort()
        val dataSize = pcmDataSizeBytes.coerceIn(0L, 0x7FFF_FFFFL).toInt()
        val chunkSize = dataSize + 36

        val buf = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray(Charsets.US_ASCII))
        buf.putInt(chunkSize)
        buf.put("WAVE".toByteArray(Charsets.US_ASCII))
        buf.put("fmt ".toByteArray(Charsets.US_ASCII))
        buf.putInt(16) // PCM fmt chunk length
        buf.putShort(1) // AudioFormat = 1 (PCM)
        buf.putShort(channels.toShort())
        buf.putInt(sampleRate)
        buf.putInt(byteRate.toInt())
        buf.putShort(blockAlign)
        buf.putShort(bitsPerSample.toShort())
        buf.put("data".toByteArray(Charsets.US_ASCII))
        buf.putInt(dataSize)
        return buf.array()
    }

    fun patchWavHeader(file: RandomAccessFile, pcmDataSizeBytes: Long) {
        file.seek(0L)
        file.write(buildHeader(pcmDataSizeBytes))
    }
}

/**
 * Converts arbitrary 16-bit PCM (any channel count and sample rate) to normalized
 * 44.1 kHz stereo 16-bit PCM using linear interpolation.
 */
object PcmNormalizer {

    fun normalizeTo44100Stereo(
        inputPcm: ShortArray,
        inputSampleCount: Int,
        inputSampleRate: Int,
        inputChannels: Int,
        targetSampleRate: Int = PcmConstants.TARGET_SAMPLE_RATE
    ): ShortArray {
        val safeChannels = inputChannels.coerceAtLeast(1)
        val safeRate = inputSampleRate.coerceAtLeast(8_000)
        val inputFrames = inputSampleCount / safeChannels
        if (inputFrames <= 0) return ShortArray(0)

        // Step 1: Convert to stereo interleaved frames at source sample rate
        val stereoSource = if (safeChannels == 2) {
            if (inputSampleCount == inputPcm.size) inputPcm else inputPcm.copyOf(inputFrames * 2)
        } else {
            ShortArray(inputFrames * 2).also { out ->
                for (f in 0 until inputFrames) {
                    val base = f * safeChannels
                    if (safeChannels == 1) {
                        val s = inputPcm[base]
                        out[f * 2] = s
                        out[f * 2 + 1] = s
                    } else {
                        // Downmix multi-channel (e.g. 5.1) safely to stereo L/R
                        out[f * 2] = inputPcm[base]
                        out[f * 2 + 1] = inputPcm[base + 1]
                    }
                }
            }
        }

        // Step 2: Resample if sample rate differs from target (44.1 kHz)
        if (safeRate == targetSampleRate) {
            return stereoSource
        }

        val ratio = safeRate.toDouble() / targetSampleRate.toDouble()
        val outFrames = ((inputFrames.toDouble() / ratio).toInt()).coerceAtLeast(1)
        val output = ShortArray(outFrames * 2)
        val lastFrame = inputFrames - 1

        for (of in 0 until outFrames) {
            val srcPos = of * ratio
            val i0 = srcPos.toInt().coerceIn(0, lastFrame)
            val i1 = (i0 + 1).coerceAtMost(lastFrame)
            val frac = (srcPos - i0).toFloat()

            val l0 = stereoSource[i0 * 2].toFloat()
            val l1 = stereoSource[i1 * 2].toFloat()
            val r0 = stereoSource[i0 * 2 + 1].toFloat()
            val r1 = stereoSource[i1 * 2 + 1].toFloat()

            output[of * 2] = (l0 + (l1 - l0) * frac).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            output[of * 2 + 1] = (r0 + (r1 - r0) * frac).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return output
    }
}

/**
 * Lightweight stereo algorithmic reverb (Schroeder comb + allpass delay network)
 * using < 120 KB RAM for offline PCM export.
 */
class LightPcmReverb(level: ReverbLevel) {

    private val wetMix: Float
    private val feedback: Float
    private val combDelaysL = intArrayOf(1557, 1617, 1491, 1422)
    private val combDelaysR = intArrayOf(1580, 1640, 1514, 1445)
    private val combBufsL: Array<FloatArray>
    private val combBufsR: Array<FloatArray>
    private val combPosL = IntArray(4)
    private val combPosR = IntArray(4)
    private val dampStateL = FloatArray(4)
    private val dampStateR = FloatArray(4)

    init {
        when (level) {
            ReverbLevel.OFF -> {
                wetMix = 0f
                feedback = 0f
            }
            ReverbLevel.SMALL_ROOM -> {
                wetMix = 0.22f
                feedback = 0.72f
            }
            ReverbLevel.MEDIUM_HALL -> {
                wetMix = 0.34f
                feedback = 0.82f
            }
            ReverbLevel.LARGE_HALL -> {
                wetMix = 0.44f
                feedback = 0.87f
            }
            ReverbLevel.PLATE -> {
                wetMix = 0.32f
                feedback = 0.80f
            }
        }
        combBufsL = Array(4) { i -> FloatArray(combDelaysL[i]) }
        combBufsR = Array(4) { i -> FloatArray(combDelaysR[i]) }
    }

    fun processInPlace(stereoSamples: ShortArray, sampleCount: Int = stereoSamples.size) {
        if (wetMix <= 0.001f) return
        val dryMix = 1f - wetMix * 0.35f
        val damp = 0.25f

        var i = 0
        while (i + 1 < sampleCount) {
            val inL = stereoSamples[i] / 32768f
            val inR = stereoSamples[i + 1] / 32768f
            val monoIn = (inL + inR) * 0.5f

            var accL = 0f
            var accR = 0f
            for (c in 0 until 4) {
                val pL = combPosL[c]
                val outL = combBufsL[c][pL]
                dampStateL[c] = outL * (1f - damp) + dampStateL[c] * damp
                combBufsL[c][pL] = monoIn + dampStateL[c] * feedback
                combPosL[c] = if (pL + 1 >= combBufsL[c].size) 0 else pL + 1
                accL += outL

                val pR = combPosR[c]
                val outR = combBufsR[c][pR]
                dampStateR[c] = outR * (1f - damp) + dampStateR[c] * damp
                combBufsR[c][pR] = monoIn + dampStateR[c] * feedback
                combPosR[c] = if (pR + 1 >= combBufsR[c].size) 0 else pR + 1
                accR += outR
            }

            val mixedL = softLimit(inL * dryMix + (accL * 0.25f) * wetMix)
            val mixedR = softLimit(inR * dryMix + (accR * 0.25f) * wetMix)

            stereoSamples[i] = (mixedL * 32767f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            stereoSamples[i + 1] = (mixedR * 32767f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            i += 2
        }
    }

    private fun softLimit(x: Float): Float {
        return if (x > 0.92f || x < -0.92f) tanh(x.toDouble()).toFloat() else x
    }
}

/**
 * Loads active offline WAV loops from assets/ambient/, resamples once to 44.1 kHz stereo,
 * and mixes them seamlessly into outgoing PCM chunks with soft clipping protection.
 */
class OfflineAmbientMixer(
    context: Context,
    layerVolumes: Map<AmbientLayer, Float>,
    masterVolume: Float
) {
    private data class LoadedLoop(val pcmStereo: ShortArray, val gain: Float, var cursor: Int = 0)

    private val activeLoops: List<LoadedLoop>

    init {
        activeLoops = AmbientLayer.entries.mapNotNull { layer ->
            val rawVol = layerVolumes[layer] ?: 0f
            val gain = AmbientGainCalculator.compute(rawVol, masterVolume).linearGain
            if (gain <= 0.01f) return@mapNotNull null

            val pcm = runCatching { loadWavAs44100Stereo(context, layer.assetPath) }.getOrNull()
                ?: return@mapNotNull null
            if (pcm.isEmpty()) return@mapNotNull null
            LoadedLoop(pcmStereo = pcm, gain = gain)
        }
    }

    fun mixInPlace(stereoSamples: ShortArray, sampleCount: Int = stereoSamples.size) {
        if (activeLoops.isEmpty()) return
        for (i in 0 until sampleCount) {
            var sum = stereoSamples[i] / 32768f
            for (loop in activeLoops) {
                val sample = loop.pcmStereo[loop.cursor] / 32768f
                sum += sample * loop.gain * 0.65f
                loop.cursor = if (loop.cursor + 1 >= loop.pcmStereo.size) 0 else loop.cursor + 1
            }
            val limited = if (sum > 0.94f || sum < -0.94f) tanh(sum.toDouble()).toFloat() else sum
            stereoSamples[i] = (limited * 32767f).roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun loadWavAs44100Stereo(context: Context, assetPath: String): ShortArray {
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        if (bytes.size <= 44) return ShortArray(0)
        val header = ByteBuffer.wrap(bytes, 0, 44).order(ByteOrder.LITTLE_ENDIAN)
        val channels = header.getShort(22).toInt().coerceAtLeast(1)
        val sampleRate = header.getInt(24).coerceAtLeast(8_000)

        val pcmByteCount = bytes.size - 44
        val sampleCount = pcmByteCount / 2
        val rawShorts = ShortArray(sampleCount)
        ByteBuffer.wrap(bytes, 44, sampleCount * 2)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(rawShorts)

        return PcmNormalizer.normalizeTo44100Stereo(
            inputPcm = rawShorts,
            inputSampleCount = sampleCount,
            inputSampleRate = sampleRate,
            inputChannels = channels
        )
    }
}
