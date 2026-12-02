/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

const val KEY_ICON_BADGE_SHAPE = "zeroone_icon_badge_shape"

/** Global icon backdrop silhouette shared across Settings and ZeroOne Hub. */
enum class IconBadgeShape(val id: Int) {
    SCALLOP(0),
    CIRCLE(1),
    SQUIRCLE(2),
    ROUNDED_SQUARE(3),
    NONE(4),
    ;

    companion object {
        fun fromId(id: Int): IconBadgeShape = entries.firstOrNull { it.id == id } ?: SCALLOP

        fun read(context: Context): IconBadgeShape =
            fromId(
                runCatching {
                    Settings.System.getInt(context.contentResolver, KEY_ICON_BADGE_SHAPE, SCALLOP.id)
                }.getOrDefault(SCALLOP.id),
            )
    }
}

/** Reactive active icon badge shape provided by [ZeroOneExpressiveTheme]. */
val LocalIconBadgeShape = compositionLocalOf { IconBadgeShape.SCALLOP }

/** Smooth superellipse squircle shape matching modern iOS / One UI silhouettes. */
object SquircleShape : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy)
        val steps = 72
        val exp = 2.0 / 4.2
        for (i in 0..steps) {
            val theta = 2.0 * PI * i / steps
            val ct = cos(theta)
            val st = sin(theta)
            val x = cx + (maxR * sign(ct) * abs(ct).pow(exp)).toFloat()
            val y = cy + (maxR * sign(st) * abs(st).pow(exp)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Material 3 Expressive scalloped "cookie" shape with smooth polar lobes.
 * Varying [lobes] (e.g., 4, 6, 7, 8, 9, 10, 12) gives each category a recognizable silhouette.
 */
class CookieShape(
    val lobes: Int = 8,
    val depth: Float = 0.085f,
    val rotationDeg: Float = 0f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = minOf(cx, cy)
        val n = lobes.coerceIn(4, 16)
        val amp = depth.coerceIn(0.02f, 0.16f)
        val baseR = maxR * (1f - amp)
        val rotRad = rotationDeg * (PI / 180.0)
        // 10 samples per lobe yields a silky-smooth silhouette without per-frame allocations
        val steps = n * 10
        for (i in 0..steps) {
            val theta = (2.0 * PI * i / steps) + rotRad
            val r = baseR + (maxR * amp) * cos(n * (theta - rotRad)).toFloat()
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is CookieShape && lobes == other.lobes && depth == other.depth && rotationDeg == other.rotationDeg

    override fun hashCode(): Int = (lobes * 31 + depth.hashCode()) * 31 + rotationDeg.hashCode()
}

@Composable
fun rememberIconBadgeShape(
    badgeStyle: IconBadgeShape = LocalIconBadgeShape.current,
    lobes: Int = 8,
    depth: Float = 0.085f,
): Shape = remember(badgeStyle, lobes, depth) {
    when (badgeStyle) {
        IconBadgeShape.SCALLOP -> CookieShape(lobes = lobes, depth = depth)
        IconBadgeShape.CIRCLE -> CircleShape
        IconBadgeShape.SQUIRCLE -> SquircleShape
        IconBadgeShape.ROUNDED_SQUARE -> RoundedCornerShape(percent = 28)
        IconBadgeShape.NONE -> CircleShape
    }
}

@Composable
fun CookieIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    lobes: Int = 8,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null,
    badgeStyle: IconBadgeShape = LocalIconBadgeShape.current,
) {
    val shape = rememberIconBadgeShape(badgeStyle = badgeStyle, lobes = lobes)
    val effectiveBg = if (badgeStyle == IconBadgeShape.NONE) Color.Transparent else containerColor
    val effectiveIconSize = if (badgeStyle == IconBadgeShape.NONE) iconSize + 2.dp else iconSize
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(effectiveBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(effectiveIconSize),
        )
    }
}

@Composable
fun CookieIconBadge(
    painter: Painter,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    lobes: Int = 8,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null,
    badgeStyle: IconBadgeShape = LocalIconBadgeShape.current,
) {
    val shape = rememberIconBadgeShape(badgeStyle = badgeStyle, lobes = lobes)
    val effectiveBg = if (badgeStyle == IconBadgeShape.NONE) Color.Transparent else containerColor
    val effectiveIconSize = if (badgeStyle == IconBadgeShape.NONE) iconSize + 2.dp else iconSize
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(effectiveBg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(effectiveIconSize),
        )
    }
}
