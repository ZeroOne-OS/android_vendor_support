/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.pow

/** Settings.System: which look Settings and the ZeroOne apps wear. */
const val KEY_APP_STYLE = "zeroone_app_style"

/**
 * The look of Settings and the ZeroOne apps. Only the skin differs: both have the same pages in the
 * same order, so nobody has to learn the menus again after switching.
 */
enum class ZeroOneStyle(val id: Int) {
    /** A field of color with a slanted edge on top, one quiet tone for the icons. */
    ZEROONE(0),

    /** Material 3 Expressive: a rounded field, larger headings, icons in several tones. */
    EXPRESSIVE(1),
    ;

    companion object {
        fun fromId(id: Int): ZeroOneStyle = entries.firstOrNull { it.id == id } ?: ZEROONE

        fun read(context: Context): ZeroOneStyle = fromId(
            runCatching {
                Settings.System.getInt(context.contentResolver, KEY_APP_STYLE, ZEROONE.id)
            }.getOrDefault(ZEROONE.id),
        )

        /** Whether the choice was saved. */
        fun write(context: Context, style: ZeroOneStyle): Boolean = runCatching {
            Settings.System.putInt(context.contentResolver, KEY_APP_STYLE, style.id)
        }.getOrDefault(false)
    }
}

/** The look in use, provided by [ZeroOneExpressiveTheme]. */
val LocalZeroOneStyle = compositionLocalOf { ZeroOneStyle.ZEROONE }

/** The saved look; changes as soon as another app saves a new one. */
@Composable
fun rememberZeroOneStyle(): ZeroOneStyle {
    val context = LocalContext.current
    var style by remember(context) { mutableStateOf(ZeroOneStyle.read(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                style = ZeroOneStyle.read(context)
            }
        }
        runCatching {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(KEY_APP_STYLE),
                false,
                observer,
            )
        }
        // It may have changed between the first read and the registration
        style = ZeroOneStyle.read(context)
        onDispose { runCatching { context.contentResolver.unregisterContentObserver(observer) } }
    }
    return style
}

/** The colors of a field: its ground, text, secondary text and the accent of the slash. */
@Immutable
data class FieldColors(
    val container: Color,
    val content: Color,
    val muted: Color,
    val accent: Color,
)

/** How bright a field gets in the dark theme, as relative luminance. */
private const val DARK_FIELD = 0.062f

/** A color up to this is dark enough for the dark theme as it is. */
private const val DARK_ENOUGH = 0.1f

/**
 * The colors of a field on [container], a color of the system. Those may be bright in the dark theme
 * as well, and a field that large would dazzle: it gets a dark shade of the same hue there. Whatever
 * the system comes up with, text has a contrast of 4.5:1 and the accent one of 3:1.
 */
fun fieldColors(container: Color, content: Color, accent: Color, dark: Boolean): FieldColors {
    fun on(ground: Color, ink: Color) = FieldColors(
        container = ground,
        content = ink,
        muted = ensureContrast(lerp(ink, ground, 0.22f), ground),
        accent = ensureContrast(accent, ground, minRatio = 3f),
    )
    val light = container.luminance()
    if (!dark || light <= DARK_ENOUGH) return on(container, ensureContrast(content, container))
    // Colors are mixed in Oklab: black keeps the hue, and the luminance goes with the cube
    val ground = lerp(container, Color.Black, 1f - (DARK_FIELD / light).pow(1f / 3f))
    return on(ground, ensureContrast(lerp(container, Color.White, 0.55f), ground, minRatio = 7f))
}

/** What a field says with its color. The first three follow the wallpaper, the last three do not. */
enum class FieldTone { PRIMARY, TERTIARY, NEUTRAL, COOL, WARM, HOT }

fun FieldTone.resolve(scheme: ColorScheme, dark: Boolean): FieldColors {
    fun of(container: Color, content: Color, accent: Color) = fieldColors(container, content, accent, dark)
    return when (this) {
        FieldTone.PRIMARY -> of(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary)
        FieldTone.TERTIARY -> of(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary)
        FieldTone.NEUTRAL -> of(scheme.surfaceContainerHighest, scheme.onSurface, scheme.primary)
        FieldTone.COOL ->
            if (dark) of(Color(0xFF28494A), Color(0xFFE4F6F4), Color(0xFF8FD3CB))
            else of(Color(0xFFBFE3DF), Color(0xFF0B2B2B), Color(0xFF1F6F69))
        FieldTone.WARM ->
            if (dark) of(Color(0xFF5A4420), Color(0xFFFFEED3), Color(0xFFF2C26B))
            else of(Color(0xFFF6DCAE), Color(0xFF362300), Color(0xFF8A5C00))
        FieldTone.HOT ->
            if (dark) of(Color(0xFF6B2B22), Color(0xFFFFE6E0), Color(0xFFFF9C8A))
            else of(Color(0xFFF9C9BF), Color(0xFF430C04), Color(0xFFA8321F))
    }
}

@Composable
fun rememberFieldColors(tone: FieldTone): FieldColors {
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    return remember(tone, scheme, dark) { tone.resolve(scheme, dark) }
}

/** The tone pages and icons take when they do not ask for one: an app sets its own here. */
val LocalFieldTone = compositionLocalOf { FieldTone.PRIMARY }

/** The three grounds of a page. Rows lie on [page]; what stands out on a row uses [well]. */
@Immutable
data class Grounds(val page: Color, val row: Color, val well: Color)

@Composable
fun rememberGrounds(): Grounds {
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    return remember(scheme, dark) {
        if (dark) {
            Grounds(scheme.surfaceContainerLowest, scheme.surfaceContainer, scheme.surfaceContainerHighest)
        } else {
            Grounds(scheme.surfaceContainer, scheme.surfaceContainerLowest, scheme.surfaceContainerHigh)
        }
    }
}

/** A field whose lower edge rises to the right, like the slash in the ZeroOne mark. */
class SlashFieldShape(private val rise: Dp = 28.dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cut = with(density) { rise.toPx() }.coerceAtMost(size.height / 3f)
        val path = Path().apply {
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - cut)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean = other is SlashFieldShape && rise == other.rise

    override fun hashCode(): Int = rise.hashCode()
}

// The mark in its own drawing: a zero of 168 x 276 with a stroke of 44, crossed by a slash
private const val MARK_LEFT = 106f
private const val MARK_TOP = 80f
private const val MARK_WIDTH = 300f
private const val MARK_HEIGHT = 352f

private fun zeroPath() = Path().apply {
    moveTo(256f, 118f)
    arcTo(Rect(172f, 118f, 340f, 286f), -90f, 90f, false)
    lineTo(340f, 310f)
    arcTo(Rect(172f, 226f, 340f, 394f), 0f, 180f, false)
    lineTo(172f, 202f)
    arcTo(Rect(172f, 118f, 340f, 286f), 180f, 90f, false)
    close()
}

private fun slashPath() = Path().apply {
    moveTo(118f, 421f)
    lineTo(118f, 367f)
    lineTo(394f, 91f)
    lineTo(394f, 145f)
    close()
}

/**
 * The zero of the ZeroOne mark as a gauge: it fills with [progress] (0..1), from the top, clockwise.
 * [description] is what a screen reader says; without it the mark is decoration.
 */
@Composable
fun ZeroMark(
    progress: Float,
    colors: FieldColors,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val zero = remember { zeroPath() }
    val slash = remember { slashPath() }
    val measure = remember { PathMeasure().apply { setPath(zero, false) } }
    val filled = remember { Path() }
    val target = progress.coerceIn(0f, 1f)
    val shown by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(if (LocalAnimationsEnabled.current) 600 else 0),
        label = "zero_mark",
    )
    val semantics = if (description == null) {
        Modifier.clearAndSetSemantics {}
    } else {
        Modifier.semantics { contentDescription = description }
    }
    Canvas(modifier = modifier.aspectRatio(MARK_WIDTH / MARK_HEIGHT).then(semantics)) {
        val k = size.width / MARK_WIDTH
        withTransform({
            scale(k, k, Offset.Zero)
            translate(-MARK_LEFT, -MARK_TOP)
        }) {
            drawPath(zero, colors.content.copy(alpha = 0.17f), style = Stroke(44f))
            if (shown > 0f) {
                filled.reset()
                measure.getSegment(0f, measure.length * shown, filled, true)
                drawPath(filled, colors.content, style = Stroke(44f))
            }
            drawPath(slash, colors.container, style = Stroke(24f))
            drawPath(slash, colors.accent)
        }
    }
}
