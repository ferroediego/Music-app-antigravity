package com.personal.musicapp.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class SpeedSegment(
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val pitch: Float = 1.0f,
    val transitionMs: Long = 0L // 0 = Instantânea; 500..2000ms = Suave
)

@Immutable
data class TrackSpeedAutomation(
    val trackId: Long,
    val enabled: Boolean,
    val segments: List<SpeedSegment>
)

object SpeedAutomationSerializer {

    fun serialize(segments: List<SpeedSegment>): String {
        if (segments.isEmpty()) return ""
        return segments
            .sortedBy { it.startMs }
            .joinToString(";") { s ->
                "${s.startMs},${s.endMs},${s.speed},${s.pitch},${s.transitionMs}"
            }
    }

    fun deserialize(raw: String): List<SpeedSegment> {
        if (raw.isBlank()) return emptyList()
        return raw.split(";").mapNotNull { token ->
            val parts = token.trim().split(",")
            if (parts.size < 5) return@mapNotNull null
            val start = parts[0].toLongOrNull() ?: return@mapNotNull null
            val end = parts[1].toLongOrNull() ?: return@mapNotNull null
            val speed = parts[2].toFloatOrNull() ?: return@mapNotNull null
            val pitch = parts[3].toFloatOrNull() ?: return@mapNotNull null
            val trans = parts[4].toLongOrNull() ?: 0L
            if (end <= start) return@mapNotNull null
            SpeedSegment(
                startMs = start.coerceAtLeast(0L),
                endMs = end,
                speed = speed.coerceIn(0.50f, 2.00f),
                pitch = pitch.coerceIn(0.50f, 2.00f),
                transitionMs = trans.coerceIn(0L, 2_000L)
            )
        }.sortedBy { it.startMs }
    }
}

object SpeedAutomationEvaluator {

    /**
     * Evaluates (speed, pitch) at a given track timestamp (in original source milliseconds).
     * When a segment has transitionMs > 0, linearly interpolates from the previous segment's
     * (or neutral 1.0f/1.0f) values across [startMs, startMs + transitionMs].
     */
    fun evaluateAt(
        segments: List<SpeedSegment>,
        positionMs: Long
    ): Pair<Float, Float> {
        if (segments.isEmpty()) return 1.0f to 1.0f
        val sorted = segments.sortedBy { it.startMs }
        val activeIndex = sorted.indexOfLast { positionMs >= it.startMs && positionMs < it.endMs }
        if (activeIndex < 0) return 1.0f to 1.0f

        val seg = sorted[activeIndex]
        val rampMs = seg.transitionMs.coerceIn(0L, (seg.endMs - seg.startMs).coerceAtLeast(0L))
        if (rampMs <= 0L) {
            return seg.speed to seg.pitch
        }

        val elapsedInSeg = (positionMs - seg.startMs).coerceAtLeast(0L)
        if (elapsedInSeg >= rampMs) {
            return seg.speed to seg.pitch
        }

        val prev = sorted.getOrNull(activeIndex - 1)
        val fromSpeed = if (prev != null && prev.endMs >= seg.startMs - 500L) prev.speed else 1.0f
        val fromPitch = if (prev != null && prev.endMs >= seg.startMs - 500L) prev.pitch else 1.0f
        val frac = (elapsedInSeg.toFloat() / rampMs.toFloat()).coerceIn(0f, 1f)

        val speed = (fromSpeed + (seg.speed - fromSpeed) * frac).coerceIn(0.50f, 2.00f)
        val pitch = (fromPitch + (seg.pitch - fromPitch) * frac).coerceIn(0.50f, 2.00f)
        return speed to pitch
    }
}
