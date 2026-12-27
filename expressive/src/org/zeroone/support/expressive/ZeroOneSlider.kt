/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

/** A slider with its value in words on the right of the title. */
@Composable
fun ZeroOneSliderRow(
    title: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    enabled: Boolean = true,
    summary: String? = null,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    onFinished: (() -> Unit)? = null,
    onChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val toast = LocalZeroOneToast.current
    val change by rememberUpdatedState(onChange)
    val finish by rememberUpdatedState(onFinished)
    val said by rememberUpdatedState("$title: $valueText")
    // Where the thumb was before it was dragged; NaN while nobody drags it
    var before by remember { mutableFloatStateOf(Float.NaN) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) RowBadge(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (!summary.isNullOrBlank()) {
                    Text(summary, style = rowSummaryStyle(), color = colors.onSurfaceVariant)
                }
            }
            Text(valueText, style = MaterialTheme.typography.titleSmall, color = colors.primary)
            trailing?.invoke()
        }
        ZeroOneSlider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = {
                if (before.isNaN()) before = value
                onChange(it)
            },
            onValueChangeFinished = {
                val old = before
                before = Float.NaN
                onFinished?.invoke()
                if (!old.isNaN() && old != value) {
                    toast?.show(said) {
                        change(old)
                        finish?.invoke()
                    }
                }
            },
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = title },
        )
    }
}
