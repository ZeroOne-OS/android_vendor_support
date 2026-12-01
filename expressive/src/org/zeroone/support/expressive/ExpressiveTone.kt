/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils

/**
 * Six Monet-driven tonal container roles cycled across bento category cards and Hub tools.
 * Every color is derived from the active [ColorScheme] (never hardcoded for one theme) and
 * hue-rotated gently around Monet's primary/secondary/tertiary chroma for visual variety while
 * preserving WCAG AA contrast in both light and dark modes.
 */
enum class ExpressiveTone(val cookieLobes: Int) {
    PRIMARY(8),       // Cobalt / primary container
    TEAL(6),          // Shifted cool cyan-teal container
    TERTIARY(10),     // Violet / tertiary container
    CORAL(7),         // Warm peach-coral container
    MINT(9),          // Fresh mint-green container
    AMBER(12),        // Warm amber-gold container
    ;

    companion object {
        fun forIndex(index: Int): ExpressiveTone {
            val all = entries
            return all[((index % all.size) + all.size) % all.size]
        }
    }
}

@Immutable
data class TonePair(
    val container: Color,
    val onContainer: Color,
    val supporting: Color,
    val badge: Color,
    val onBadge: Color,
    val accent: Color,
)

private fun contrastRatio(fg: Color, bg: Color): Float {
    val a = fg.compositeOver(bg).luminance() + 0.05f
    val b = bg.luminance() + 0.05f
    return maxOf(a, b) / minOf(a, b)
}

private fun ensureContrast(fg: Color, bg: Color, minRatio: Float = 4.5f): Color {
    if (contrastRatio(fg, bg) >= minRatio) return fg
    val target = if (bg.luminance() > 0.45f) Color(0xFF0E1118) else Color(0xFFF6F7FB)
    for (step in 1..20) {
        val candidate = lerp(fg, target, step / 20f)
        if (contrastRatio(candidate, bg) >= minRatio) return candidate
    }
    return target
}

private fun hueShift(color: Color, degrees: Float, satScale: Float = 1f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color.toArgb(), hsl)
    hsl[0] = (hsl[0] + degrees % 360f + 360f) % 360f
    hsl[1] = (hsl[1] * satScale).coerceIn(0.18f, 0.72f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun harmonizeTone(
    baseContainer: Color,
    baseOnContainer: Color,
    baseAccent: Color,
    hueDelta: Float,
    isDark: Boolean,
): TonePair {
    val container = if (hueDelta == 0f) {
        baseContainer
    } else {
        hueShift(baseContainer, hueDelta, satScale = if (isDark) 0.92f else 1.05f)
    }
    val accent = if (hueDelta == 0f) baseAccent else hueShift(baseAccent, hueDelta)
    val rawOn = if (hueDelta == 0f) baseOnContainer else hueShift(baseOnContainer, hueDelta)
    val onContainer = ensureContrast(rawOn, container, minRatio = 7.0f)
    val supporting = ensureContrast(onContainer.copy(alpha = 0.78f), container, minRatio = 4.5f)
    val badge = if (isDark) {
        lerp(container, accent, 0.28f)
    } else {
        lerp(container, Color.White, 0.46f)
    }
    val onBadge = ensureContrast(accent, badge, minRatio = 4.5f)
    return TonePair(
        container = container,
        onContainer = onContainer,
        supporting = supporting,
        badge = badge,
        onBadge = onBadge,
        accent = accent,
    )
}

@Composable
fun rememberTonePair(tone: ExpressiveTone): TonePair {
    val scheme = MaterialTheme.colorScheme
    val isDark = isSystemInDarkTheme()
    return remember(tone, scheme, isDark) { tone.resolve(scheme, isDark) }
}

fun ExpressiveTone.resolve(scheme: ColorScheme, isDark: Boolean): TonePair = when (this) {
    ExpressiveTone.PRIMARY -> harmonizeTone(
        baseContainer = scheme.primaryContainer,
        baseOnContainer = scheme.onPrimaryContainer,
        baseAccent = scheme.primary,
        hueDelta = 0f,
        isDark = isDark,
    )
    ExpressiveTone.TEAL -> harmonizeTone(
        baseContainer = scheme.secondaryContainer,
        baseOnContainer = scheme.onSecondaryContainer,
        baseAccent = scheme.secondary,
        hueDelta = -32f,
        isDark = isDark,
    )
    ExpressiveTone.TERTIARY -> harmonizeTone(
        baseContainer = scheme.tertiaryContainer,
        baseOnContainer = scheme.onTertiaryContainer,
        baseAccent = scheme.tertiary,
        hueDelta = 0f,
        isDark = isDark,
    )
    ExpressiveTone.CORAL -> harmonizeTone(
        baseContainer = scheme.tertiaryContainer,
        baseOnContainer = scheme.onTertiaryContainer,
        baseAccent = scheme.tertiary,
        hueDelta = 46f,
        isDark = isDark,
    )
    ExpressiveTone.MINT -> harmonizeTone(
        baseContainer = scheme.secondaryContainer,
        baseOnContainer = scheme.onSecondaryContainer,
        baseAccent = scheme.secondary,
        hueDelta = -78f,
        isDark = isDark,
    )
    ExpressiveTone.AMBER -> harmonizeTone(
        baseContainer = scheme.primaryContainer,
        baseOnContainer = scheme.onPrimaryContainer,
        baseAccent = scheme.primary,
        hueDelta = 128f,
        isDark = isDark,
    )
}

/** Contrast-verified gradient end color so text over gradient hero cards stays AA-legible. */
fun readableGradientEnd(start: Color, end: Color, ink: Color): Color {
    val dim = ink.copy(alpha = 0.80f)
    val target = minOf(4.5f, contrastRatio(dim, start))
    val toward = if (ink.luminance() > 0.5f) Color.Black else Color.White
    for (step in 0..20) {
        val candidate = lerp(end, toward, step / 20f)
        if (contrastRatio(dim, candidate) >= target) return candidate
    }
    return start
}
