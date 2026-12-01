/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import kotlin.math.cos
import kotlin.math.sin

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
        // 8 samples per lobe yields a silky-smooth silhouette without per-frame allocations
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
fun CookieIconBadge(
    icon: ImageVector,
    containerColor: Color,
    iconTint: Color,
    modifier: Modifier = Modifier,
    lobes: Int = 8,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    contentDescription: String? = null,
) {
    val shape = remember(lobes) { CookieShape(lobes = lobes) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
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
) {
    val shape = remember(lobes) { CookieShape(lobes = lobes) }
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painter,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize),
        )
    }
}
