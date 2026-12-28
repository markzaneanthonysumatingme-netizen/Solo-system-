package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import com.example.ui.theme.LocalReducedMotion

/**
 * Shared UI 3.0 native animation duration & spring tokens.
 * Respects Android reduced-motion settings automatically via [LocalReducedMotion].
 */
object FluidMotion {
    const val SMALL_INTERACTION_MS = 200
    const val CARD_EXPAND_MS = 280
    const val NAV_TRANSITION_MS = 340
    const val LARGE_TRANSITION_MS = 400

    val smoothEasing = FastOutSlowInEasing

    val snappySpring = spring<Float>(dampingRatio = 0.80f, stiffness = 460f)
    val navSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 360f)
    val trailingEdgeSpring = spring<Float>(dampingRatio = 0.84f, stiffness = 240f)
    val leadingEdgeSpring = spring<Float>(dampingRatio = 0.78f, stiffness = 480f)
}

/**
 * GPU-friendly press-down scale feedback that never delays click execution.
 * Automatically disabled when Android reduced motion is enabled.
 */
fun Modifier.fluidPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val reducedMotion = LocalReducedMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = if (reducedMotion) tween(0) else FluidMotion.snappySpring,
        label = "fluid_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Smooth card expansion/collapse helper using GPU-friendly fade + vertical reveal.
 */
@Composable
fun FluidExpandableContent(
    visible: Boolean,
    content: @Composable () -> Unit
) {
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            expandVertically(tween(FluidMotion.CARD_EXPAND_MS, easing = FluidMotion.smoothEasing)) +
                fadeIn(tween(FluidMotion.SMALL_INTERACTION_MS, easing = FluidMotion.smoothEasing))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            shrinkVertically(tween(FluidMotion.CARD_EXPAND_MS, easing = FluidMotion.smoothEasing)) +
                fadeOut(tween(FluidMotion.SMALL_INTERACTION_MS, easing = FluidMotion.smoothEasing))
        }
    ) {
        content()
    }
}
