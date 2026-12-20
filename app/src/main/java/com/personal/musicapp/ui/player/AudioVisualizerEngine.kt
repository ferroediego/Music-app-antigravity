package com.personal.musicapp.ui.player

import android.media.audiofx.Visualizer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.personal.musicapp.data.prefs.VisualizerStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

const val VISUALIZER_BAND_COUNT = 24

/**
 * Provides smoothed [0f..1f] spectrum bands for the Player visualizer.
 * - Uses native Android Visualizer FFT ONLY when opted in, RECORD_AUDIO is granted, and sessionId > 0.
 * - Automatically falls back to a smooth procedural rhythm animation when permission is denied,
 *   Bluetooth/One UI restricts Visualizer, or silence persists for >15 frames.
 * - Pauses immediately when stopped/backgrounded and releases Visualizer cleanly in onDispose.
 */
@Composable
fun rememberVisualizerBands(
    style: VisualizerStyle,
    reactiveAudioEnabled: Boolean,
    hasRecordAudioPermission: Boolean,
    audioSessionId: Int,
    isPlaying: Boolean,
    playbackSpeed: Float,
    targetFps: Int
): FloatArray {
    var bandsSnapshot by remember { mutableStateOf(FloatArray(VISUALIZER_BAND_COUNT)) }
    val workingBands = remember { FloatArray(VISUALIZER_BAND_COUNT) }
    val rawFftBands = remember { FloatArray(VISUALIZER_BAND_COUNT) }
    val lifecycleOwner = LocalLifecycleOwner.current

    var isLifecycleActive by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isLifecycleActive = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> false
                else -> isLifecycleActive
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val fftState = remember {
        object {
            @Volatile var hasRealData: Boolean = false
            @Volatile var lastNonSilentFrameMs: Long = 0L
        }
    }

    val shouldAttachVisualizer = style != VisualizerStyle.OFF &&
        reactiveAudioEnabled &&
        hasRecordAudioPermission &&
        audioSessionId > 0 &&
        isPlaying &&
        isLifecycleActive

    DisposableEffect(shouldAttachVisualizer, audioSessionId) {
        var visualizer: Visualizer? = null
        fftState.hasRealData = false
        fftState.lastNonSilentFrameMs = 0L

        if (shouldAttachVisualizer) {
            runCatching {
                val viz = Visualizer(audioSessionId)
                val range = Visualizer.getCaptureSizeRange()
                val captureSize = range.getOrElse(0) { 128 }.coerceAtLeast(128)
                viz.captureSize = captureSize
                val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10_000)
                viz.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            val bins = fft.size / 2
                            var peak = 0f
                            for (i in 0 until VISUALIZER_BAND_COUNT) {
                                // Logarithmic bin mapping from bass -> highs
                                val startFrac = (i.toDouble() / VISUALIZER_BAND_COUNT).pow(1.65)
                                val endFrac = ((i + 1).toDouble() / VISUALIZER_BAND_COUNT).pow(1.65)
                                val bStart = (1 + (startFrac * (bins - 2)).toInt()).coerceIn(1, bins - 1)
                                val bEnd = (1 + (endFrac * (bins - 2)).toInt()).coerceIn(bStart, bins - 1)

                                var sum = 0f
                                var count = 0
                                for (b in bStart..bEnd) {
                                    val re = fft.getOrElse(b * 2) { 0 }.toFloat()
                                    val im = fft.getOrElse(b * 2 + 1) { 0 }.toFloat()
                                    sum += hypot(re, im)
                                    count++
                                }
                                val mag = if (count > 0) sum / count else 0f
                                val normalized = ((ln(1f + mag * 1.4f)) / 4.2f).coerceIn(0f, 1f)
                                rawFftBands[i] = normalized
                                if (normalized > peak) peak = normalized
                            }
                            if (peak > 0.04f) {
                                fftState.hasRealData = true
                                fftState.lastNonSilentFrameMs = System.currentTimeMillis()
                            }
                        }
                    },
                    rate,
                    false,
                    true
                )
                viz.enabled = true
                visualizer = viz
            }
        }

        onDispose {
            val viz = visualizer
            visualizer = null
            if (viz != null) {
                runCatching { viz.enabled = false }
                runCatching { viz.release() }
            }
            fftState.hasRealData = false
        }
    }

    LaunchedEffect(style, isPlaying, isLifecycleActive, targetFps, playbackSpeed) {
        if (style == VisualizerStyle.OFF || !isLifecycleActive) {
            workingBands.fill(0f)
            bandsSnapshot = workingBands.copyOf()
            return@LaunchedEffect
        }

        val frameDelayMs = if (targetFps <= 30) 33L else 16L
        val dtSec = frameDelayMs / 1000f
        var phase = 0f
        var silentFrames = 0

        while (isActive) {
            val nowMs = System.currentTimeMillis()
            if (!isPlaying) {
                var maxVal = 0f
                for (i in 0 until VISUALIZER_BAND_COUNT) {
                    val decayed = (workingBands[i] * 0.80f).let { if (it < 0.005f) 0f else it }
                    workingBands[i] = decayed
                    if (decayed > maxVal) maxVal = decayed
                }
                bandsSnapshot = workingBands.copyOf()
                if (maxVal <= 0f) break
                delay(frameDelayMs)
                continue
            }

            val useRealFft = shouldAttachVisualizer &&
                fftState.hasRealData &&
                (nowMs - fftState.lastNonSilentFrameMs) < 900L

            if (useRealFft) {
                silentFrames = 0
                for (i in 0 until VISUALIZER_BAND_COUNT) {
                    val target = rawFftBands[i]
                    val smoothing = if (target > workingBands[i]) 0.48f else 0.22f
                    workingBands[i] = workingBands[i] + (target - workingBands[i]) * smoothing
                }
            } else {
                silentFrames++
                if (silentFrames > 15 || !shouldAttachVisualizer) {
                    // Smooth procedural multi-harmonic wave synchronized with playback speed
                    val speedFactor = playbackSpeed.coerceIn(0.5f, 2.0f)
                    phase += dtSec * 3.1f * speedFactor
                    val beatPulse = 0.55f + 0.45f * sin(phase * 1.9f).toFloat().coerceAtLeast(0f)
                    for (i in 0 until VISUALIZER_BAND_COUNT) {
                        val pos = i.toFloat() / (VISUALIZER_BAND_COUNT - 1).coerceAtLeast(1)
                        val centerEnvelope = sin(pos * PI).toFloat().pow(0.75f)
                        val w1 = (0.5f + 0.5f * sin(phase * 1.6f + i * 0.55f)).toFloat()
                        val w2 = (0.5f + 0.5f * sin(phase * 2.7f - i * 0.82f + 1.1f)).toFloat()
                        val target = ((0.16f + 0.62f * (0.6f * w1 + 0.4f * w2) * beatPulse) * (0.38f + 0.62f * centerEnvelope))
                            .coerceIn(0.06f, 0.96f)
                        workingBands[i] = workingBands[i] + (target - workingBands[i]) * 0.28f
                    }
                } else {
                    for (i in 0 until VISUALIZER_BAND_COUNT) {
                        workingBands[i] = workingBands[i] * 0.90f
                    }
                }
            }

            bandsSnapshot = workingBands.copyOf()
            delay(frameDelayMs)
        }
    }

    return bandsSnapshot
}
