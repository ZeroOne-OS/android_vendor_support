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

private val DARK_ENDS = listOf(Color(0xFF0E1118), Color.Black)
private val BRIGHT_ENDS = listOf(Color(0xFFF6F7FB), Color.White)

internal fun ensureContrast(fg: Color, bg: Color, minRatio: Float = 4.5f): Color {
    if (contrastRatio(fg, bg) >= minRatio) return fg
    val dark = darkIconsOn(bg)
    // A little off black and white, unless only those are enough
    for (target in if (dark) DARK_ENDS else BRIGHT_ENDS) {
        for (step in 1..20) {
            val candidate = lerp(fg, target, step / 20f)
            if (contrastRatio(candidate, bg) >= minRatio) return candidate
        }
    }
    return if (dark) Color.Black else Color.White
}

private fun hslColor(hue: Float, saturation: Float, lightness: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    return Color(
        ColorUtils.HSLToColor(
            floatArrayOf(h, saturation.coerceIn(0f, 1f), lightness.coerceIn(0f, 1f)),
        ),
    )
}

private fun harmonizeTone(
    baseContainer: Color,
    baseOnContainer: Color,
    baseAccent: Color,
    hueDelta: Float,
    isDark: Boolean,
): TonePair {
    val containerHsl = FloatArray(3)
    val accentHsl = FloatArray(3)
    ColorUtils.colorToHSL(baseContainer.toArgb(), containerHsl)
    ColorUtils.colorToHSL(baseAccent.toArgb(), accentHsl)

    // Derive a single cohesive Monet hue for this role and normalize lightness/saturation so
    // high-luminance tertiary/coral Monet containers never turn into glaring pastel cards in
    // dark mode or blend into their own cookie icon badges and status chips.
    val baseHue = if (accentHsl[1] > 0.08f) accentHsl[0] else containerHsl[0]
    val hue = ((baseHue + hueDelta) % 360f + 360f) % 360f

    val container: Color
    val badge: Color
    val accent: Color
    val rawOnContainer: Color
    val rawOnBadge: Color

    if (isDark) {
        val sat = maxOf(containerHsl[1], accentHsl[1] * 0.68f).coerceIn(0.24f, 0.44f)
        val light = containerHsl[2].coerceIn(0.19f, 0.24f)
        container = hslColor(hue, sat, light)
        badge = hslColor(
            hue = hue,
            saturation = (sat + 0.06f).coerceIn(0.28f, 0.54f),
            lightness = (light + 0.13f).coerceIn(0.32f, 0.39f),
        )
        accent = hslColor(hue, (sat + 0.18f).coerceIn(0.42f, 0.72f), 0.78f)
        rawOnContainer = hslColor(hue, 0.32f, 0.94f)
        rawOnBadge = hslColor(hue, 0.38f, 0.96f)
    } else {
        val sat = maxOf(containerHsl[1], accentHsl[1] * 0.72f).coerceIn(0.30f, 0.56f)
        val light = containerHsl[2].coerceIn(0.86f, 0.90f)
        container = hslColor(hue, sat, light)
        badge = lerp(container, Color.White, 0.74f)
        accent = hslColor(hue, (sat + 0.18f).coerceIn(0.48f, 0.76f), 0.36f)
        val onHsl = FloatArray(3)
        ColorUtils.colorToHSL(baseOnContainer.toArgb(), onHsl)
        rawOnContainer = hslColor(hue, onHsl[1].coerceIn(0.35f, 0.62f), 0.17f)
        rawOnBadge = accent
    }

    val onContainer = ensureContrast(rawOnContainer, container, minRatio = 7.0f)
    val supporting = ensureContrast(onContainer.copy(alpha = 0.78f), container, minRatio = 4.5f)
    val onBadge = ensureContrast(rawOnBadge, badge, minRatio = 4.5f)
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
