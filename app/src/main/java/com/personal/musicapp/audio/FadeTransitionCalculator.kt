package com.personal.musicapp.audio

data class FadeEvaluation(
    val gain: Float,
    val inActiveWindow: Boolean,
    val keepFadeInActive: Boolean
)

/**
 * Perceptual quadratic volume curve (g = t^2) for smooth Fade-out and Fade-in transitions.
 * Clamps effective fade durations to at most half the track length on very short tracks.
 */
object FadeTransitionCalculator {

    fun evaluate(
        positionMs: Long,
        durationMs: Long,
        fadeOutSeconds: Int,
        fadeInSeconds: Int,
        fadeInActive: Boolean,
        hasNextTrack: Boolean,
        loopABActive: Boolean,
        repeatOneActive: Boolean
    ): FadeEvaluation {
        if (durationMs <= 0L || loopABActive || repeatOneActive) {
            return FadeEvaluation(gain = 1f, inActiveWindow = false, keepFadeInActive = false)
        }

        val maxHalfDurationMs = (durationMs / 2L).coerceAtLeast(0L)
        val effectiveFadeInMs = (fadeInSeconds.coerceIn(0, 10) * 1_000L).coerceAtMost(maxHalfDurationMs)
        val effectiveFadeOutMs = (fadeOutSeconds.coerceIn(0, 10) * 1_000L).coerceAtMost(maxHalfDurationMs)

        // 1. Automatic track-entry Fade-in (0f -> 1f using quadratic curve t^2)
        if (fadeInActive && effectiveFadeInMs > 0L) {
            if (positionMs < effectiveFadeInMs) {
                val t = (positionMs.coerceAtLeast(0L).toFloat() / effectiveFadeInMs.toFloat()).coerceIn(0f, 1f)
                return FadeEvaluation(
                    gain = t * t,
                    inActiveWindow = true,
                    keepFadeInActive = true
                )
            }
        }

        // 2. End-of-track Fade-out (1f -> 0f using quadratic curve t^2)
        if (hasNextTrack && effectiveFadeOutMs > 0L) {
            val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
            if (remainingMs <= effectiveFadeOutMs) {
                val t = (remainingMs.toFloat() / effectiveFadeOutMs.toFloat()).coerceIn(0f, 1f)
                return FadeEvaluation(
                    gain = t * t,
                    inActiveWindow = true,
                    keepFadeInActive = false
                )
            }
            // Prepare faster polling slightly before entering the fade-out window
            if (remainingMs <= effectiveFadeOutMs + 350L) {
                return FadeEvaluation(gain = 1f, inActiveWindow = true, keepFadeInActive = false)
            }
        }

        return FadeEvaluation(gain = 1f, inActiveWindow = false, keepFadeInActive = false)
    }
}

object DspPresetSerializer {

    fun serializeEqBands(bands: List<EqBandState>): String {
        if (bands.isEmpty()) return ""
        return bands.joinToString(",") { "${it.index}:${it.levelMb}" }
    }

    fun deserializeEqBands(serialized: String): Map<Short, Short> {
        if (serialized.isBlank()) return emptyMap()
        val result = mutableMapOf<Short, Short>()
        serialized.split(",").forEach { token ->
            val parts = token.trim().split(":")
            if (parts.size == 2) {
                val idx = parts[0].trim().toShortOrNull()
                val lvl = parts[1].trim().toShortOrNull()
                if (idx != null && lvl != null) {
                    result[idx] = lvl
                }
            }
        }
        return result
    }
}
