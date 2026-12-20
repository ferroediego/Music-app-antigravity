package com.personal.musicapp.ui.theme

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * Lightweight iOS-inspired spring motion tokens calibrated for 60 FPS on Snapdragon 680.
 */
object MotionTokens {

    val SheetSpring = spring<IntOffset>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMediumLow
    )

    val FloatSheetSpring = spring<Float>(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMediumLow
    )

    val DockIndicatorSpring = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    val MicroSpring = spring<Float>(
        dampingRatio = 0.82f,
        stiffness = Spring.StiffnessMedium
    )

    fun tabTransition(
        forward: Boolean,
        enterOffsetPx: Int,
        exitOffsetPx: Int
    ): ContentTransform {
        val dir = if (forward) 1 else -1
        return (
            fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                slideInHorizontally(animationSpec = SheetSpring) { enterOffsetPx * dir }
            ) togetherWith (
            fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(
                    animationSpec = tween(220, easing = FastOutSlowInEasing)
                ) { -exitOffsetPx * dir }
            )
    }
}

/**
 * Reusable tactile press-scale feedback (scales smoothly to 0.97f with iOS spring curve).
 * Uses graphicsLayer so it never triggers re-layout on Snapdragon 680.
 */
fun Modifier.iosPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = MotionTokens.MicroSpring,
        label = "iosPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
