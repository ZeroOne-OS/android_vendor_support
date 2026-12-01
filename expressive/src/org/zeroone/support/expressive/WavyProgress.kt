/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 Expressive wavy progress indicator.
 * - Determinate ([progress] in 0f..1f): draws an active sinusoidal wave up to [progress] and a
 *   clean rounded track for the remainder (used on About phone's Storage card).
 * - Indeterminate ([progress] == null): draws a continuously gliding sinusoidal wave (used while
 *   Play Integrity checks run).
 * Honors [LocalAnimationsEnabled] so phase drift pauses cleanly when system animations are off.
 */
@Composable
fun WavyLinearProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 5.dp,
    amplitude: Dp = 3.5.dp,
    wavelength: Dp = 26.dp,
) {
    val animationsEnabled = LocalAnimationsEnabled.current
    val phase = if (animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "wavy_progress")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (progress == null) 900 else 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wavy_phase",
        )
        value
    } else {
        0f
    }

    val wavePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(amplitude * 2 + strokeWidth + 4.dp),
    ) {
        val w = size.width
        val cy = size.height / 2f
        val strokePx = strokeWidth.toPx()
        val ampPx = amplitude.toPx()
        val waveLenPx = wavelength.toPx().coerceAtLeast(8f)
        val halfStroke = strokePx / 2f

        val activeEnd = if (progress != null) {
            (w * progress.coerceIn(0f, 1f)).coerceIn(halfStroke, w - halfStroke)
        } else {
            w - halfStroke
        }

        // Inactive flat track on the right (determinate mode)
        if (progress != null && activeEnd < w - halfStroke - strokePx) {
            val trackStart = (activeEnd + strokePx * 1.4f).coerceAtMost(w - halfStroke)
            drawLine(
                color = trackColor,
                start = Offset(trackStart, cy),
                end = Offset(w - halfStroke, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            // Subtle end stop dot like M3 Expressive linear indicator
            drawCircle(
                color = color,
                radius = strokePx * 0.45f,
                center = Offset(w - halfStroke, cy),
            )
        } else if (progress == null) {
            drawLine(
                color = trackColor.copy(alpha = 0.45f),
                start = Offset(halfStroke, cy),
                end = Offset(w - halfStroke, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        // Active sinusoidal wave path (reuses Path to avoid per-frame allocations)
        wavePath.reset()
        val startX = halfStroke
        val span = (activeEnd - startX).coerceAtLeast(0f)
        if (span > 0f) {
            val stepPx = 3f
            var x = startX
            var first = true
            while (x <= activeEnd) {
                // Smoothly taper amplitude at ends so caps never clip sharply
                val edgeFade = if (progress != null) {
                    val distEnd = ((activeEnd - x) / (waveLenPx * 0.35f)).coerceIn(0f, 1f)
                    val distStart = ((x - startX) / (waveLenPx * 0.35f)).coerceIn(0f, 1f)
                    minOf(distStart, distEnd)
                } else {
                    1f
                }
                val y = cy + ampPx * edgeFade * sin((x / waveLenPx) * (2.0 * PI) - phase).toFloat()
                if (first) {
                    wavePath.moveTo(x, y)
                    first = false
                } else {
                    wavePath.lineTo(x, y)
                }
                x += stepPx
            }
            if (x - stepPx < activeEnd) {
                wavePath.lineTo(activeEnd, cy)
            }
            drawPath(
                path = wavePath,
                color = color,
                style = Stroke(width = strokePx, cap = StrokeCap.Round),
            )
        }
    }
}
