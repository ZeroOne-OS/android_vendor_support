/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object Haptic {
    const val CLICK = HapticFeedbackConstants.CONTEXT_CLICK
    const val TOGGLE_ON = HapticFeedbackConstants.TOGGLE_ON
    const val TOGGLE_OFF = HapticFeedbackConstants.TOGGLE_OFF
    const val TICK = HapticFeedbackConstants.CLOCK_TICK
    const val CONFIRM = HapticFeedbackConstants.CONFIRM
}

@Composable
fun rememberHaptic(): (Int) -> Unit {
    val view = LocalView.current
    return remember(view) { { type: Int -> view.performHapticFeedback(type) } }
}

fun <T> expressiveSpring(
    animationsEnabled: Boolean,
    dampingRatio: Float = Spring.DampingRatioMediumBouncy,
    stiffness: Float = Spring.StiffnessMedium,
) = if (animationsEnabled) {
    spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)
} else {
    snap<T>()
}

/**
 * Spring-based press scale feedback (~0.96f) that respects system animation scale / reduce-motion.
 */
fun Modifier.expressiveSquish(
    enabled: Boolean = true,
    scaleDown: Float = 0.96f,
): Modifier = composed {
    val animationsEnabled = LocalAnimationsEnabled.current
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled && animationsEnabled) scaleDown else 1f,
        animationSpec = expressiveSpring(animationsEnabled),
        label = "expressive_squish",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitPointerEventScope {
                while (true) {
                    when (awaitPointerEvent().type) {
                        PointerEventType.Press -> pressed = true
                        PointerEventType.Release, PointerEventType.Exit -> pressed = false
                    }
                }
            }
        }
}

/**
 * Computes an asymmetric M3 Expressive card shape that morphs its corners on press or hover.
 * Base radius defaults to 32 dp; pressed/hovered tightens alternating corners to 18 dp with spring motion.
 */
@Composable
fun rememberExpressiveCardShape(
    interactionSource: InteractionSource,
    baseRadius: Dp = 32.dp,
    pressedRadius: Dp = 18.dp,
): Pair<Shape, Float> {
    val animationsEnabled = LocalAnimationsEnabled.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val active = isPressed || isHovered

    val morphCorner by animateDpAsState(
        targetValue = if (active) pressedRadius else baseRadius,
        animationSpec = expressiveSpring(animationsEnabled, Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "card_morph_corner",
    )
    val softCorner by animateDpAsState(
        targetValue = if (active) baseRadius - 6.dp else baseRadius,
        animationSpec = expressiveSpring(animationsEnabled, Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "card_soft_corner",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed && animationsEnabled) 0.96f else if (isHovered && animationsEnabled) 0.985f else 1f,
        animationSpec = expressiveSpring(animationsEnabled),
        label = "card_scale",
    )

    val shape = RoundedCornerShape(
        topStart = morphCorner,
        topEnd = softCorner,
        bottomEnd = morphCorner,
        bottomStart = softCorner,
    )
    return shape to scale
}

/**
 * Shape morph for quick tiles and toggle buttons: pill (28 dp) when off/idle, squarer (18 dp) when selected/pressed.
 */
@Composable
fun rememberMorphingTileShape(
    selected: Boolean,
    pressed: Boolean = false,
    idleRadius: Dp = 28.dp,
    activeRadius: Dp = 18.dp,
): RoundedCornerShape {
    val animationsEnabled = LocalAnimationsEnabled.current
    val target = when {
        pressed -> (activeRadius - 2.dp).coerceAtLeast(12.dp)
        selected -> activeRadius
        else -> idleRadius
    }
    val radius by animateDpAsState(
        targetValue = target,
        animationSpec = expressiveSpring(animationsEnabled, Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "tile_shape_morph",
    )
    return RoundedCornerShape(radius)
}
