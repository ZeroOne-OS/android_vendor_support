/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

/** More marks than this are a pattern, not places one can tell apart. */
private const val MAX_TICKS = 12

/** A slider thick enough to be found and dragged without aiming. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZeroOneSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(inactiveTrackColor = rememberGrounds().well),
) {
    val source = remember { MutableInteractionSource() }
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = source,
        valueRange = valueRange,
        steps = steps,
        thumb = {
            SliderDefaults.Thumb(
                interactionSource = source,
                colors = colors,
                enabled = enabled,
                thumbSize = DpSize(5.dp, 48.dp),
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                trackCornerSize = 14.dp,
                modifier = Modifier.height(36.dp),
                enabled = enabled,
                colors = colors,
                drawStopIndicator = null,
                drawTick = { offset, color ->
                    if (steps <= MAX_TICKS) {
                        drawCircle(color = color, center = offset, radius = 2.dp.toPx())
                    }
                },
            )
        },
    )
}
