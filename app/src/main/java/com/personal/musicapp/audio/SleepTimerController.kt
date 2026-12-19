package com.personal.musicapp.audio

import androidx.compose.runtime.Immutable

@Immutable
data class SleepTimerState(
    val remainingMs: Long? = null,
    val stopAtEndOfTrack: Boolean = false
) {
    val isActive: Boolean
        get() = remainingMs != null || stopAtEndOfTrack
}

data class SleepTickResult(
    val state: SleepTimerState,
    val shouldPauseNow: Boolean,
    val volumeMultiplier: Float
)

class SleepTimerController(
    private val fadeOutWindowMs: Long = 5_000L
) {
    private var targetEndTimeMs: Long? = null

    var state: SleepTimerState = SleepTimerState()
        private set

    fun startMinutes(minutes: Int, nowMs: Long = System.currentTimeMillis()): SleepTimerState {
        val durationMs = minutes.coerceAtLeast(1) * 60_000L
        targetEndTimeMs = nowMs + durationMs
        state = SleepTimerState(remainingMs = durationMs, stopAtEndOfTrack = false)
        return state
    }

    fun startEndOfTrack(): SleepTimerState {
        targetEndTimeMs = null
        state = SleepTimerState(remainingMs = null, stopAtEndOfTrack = true)
        return state
    }

    fun cancel(): SleepTimerState {
        targetEndTimeMs = null
        state = SleepTimerState()
        return state
    }

    fun tick(nowMs: Long = System.currentTimeMillis()): SleepTickResult {
        val end = targetEndTimeMs ?: return SleepTickResult(
            state = state,
            shouldPauseNow = false,
            volumeMultiplier = 1f
        )
        val remaining = (end - nowMs).coerceAtLeast(0L)
        if (remaining == 0L) {
            targetEndTimeMs = null
            state = SleepTimerState()
            return SleepTickResult(
                state = state,
                shouldPauseNow = true,
                volumeMultiplier = 0f
            )
        }
        state = SleepTimerState(remainingMs = remaining, stopAtEndOfTrack = false)
        val volume = if (remaining < fadeOutWindowMs) {
            (remaining.toFloat() / fadeOutWindowMs.toFloat()).coerceIn(0.05f, 1f)
        } else {
            1f
        }
        return SleepTickResult(
            state = state,
            shouldPauseNow = false,
            volumeMultiplier = volume
        )
    }
}
