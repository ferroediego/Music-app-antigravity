package com.personal.musicapp.audio

import androidx.compose.runtime.Immutable

@Immutable
data class LoopABState(
    val pointAMs: Long? = null,
    val pointBMs: Long? = null
) {
    val isActive: Boolean
        get() = pointAMs != null && pointBMs != null && pointBMs > pointAMs

    fun shouldLoopBack(currentPositionMs: Long): Boolean {
        val b = pointBMs ?: return false
        return isActive && currentPositionMs >= b
    }
}

class LoopABController {
    var state: LoopABState = LoopABState()
        private set

    fun setPointA(positionMs: Long): LoopABState {
        val clamped = positionMs.coerceAtLeast(0L)
        val currentB = state.pointBMs
        state = if (currentB != null && currentB <= clamped) {
            LoopABState(pointAMs = clamped, pointBMs = null)
        } else {
            state.copy(pointAMs = clamped)
        }
        return state
    }

    fun setPointB(positionMs: Long): LoopABState {
        val a = state.pointAMs ?: return state
        val clamped = positionMs.coerceAtLeast(0L)
        if (clamped > a + 500L) {
            state = state.copy(pointBMs = clamped)
        }
        return state
    }

    fun clear(): LoopABState {
        state = LoopABState()
        return state
    }
}
