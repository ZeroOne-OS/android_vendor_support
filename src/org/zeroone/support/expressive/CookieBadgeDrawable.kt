/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.provider.Settings
import androidx.annotation.ColorInt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * View-layer Material 3 Expressive icon badge background [Drawable] that mirrors
 * [CookieIconBadge] / [IconBadgeShape] in Compose so XML preference screens and Compose screens
 * share one user-configurable silhouette (`Settings.System.zeroone_icon_badge_shape`):
 * - `0` = Scalloped star / cookie (default)
 * - `1` = Circle
 * - `2` = Squircle (superellipse)
 * - `3` = Rounded square
 * - `4` = Clean (no filled backdrop)
 */
class CookieBadgeDrawable(
    @ColorInt fillColor: Int,
    private val lobes: Int = 8,
    private val depth: Float = 0.085f,
    private val styleMode: Int = STYLE_SCALLOP,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColor
    }
    private val path = Path()
    private val rectF = RectF()

    fun setFillColor(@ColorInt color: Int) {
        if (paint.color != color) {
            paint.color = color
            invalidateSelf()
        }
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rebuildPath(bounds)
    }

    private fun rebuildPath(bounds: Rect) {
        path.reset()
        if (styleMode == STYLE_NONE) return
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = bounds.left + w / 2f
        val cy = bounds.top + h / 2f
        val maxR = minOf(w, h) / 2f

        when (styleMode) {
            STYLE_CIRCLE -> {
                path.addCircle(cx, cy, maxR, Path.Direction.CW)
            }
            STYLE_SQUIRCLE -> {
                // Superellipse (n = 4.2) matching iOS / One UI organic squircle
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
            }
            STYLE_ROUNDED_SQUARE -> {
                rectF.set(cx - maxR, cy - maxR, cx + maxR, cy + maxR)
                val radius = maxR * 0.54f
                path.addRoundRect(rectF, radius, radius, Path.Direction.CW)
            }
            else -> {
                val n = lobes.coerceIn(4, 16)
                val amp = depth.coerceIn(0.02f, 0.16f)
                val baseR = maxR * (1f - amp)
                val steps = n * 10
                for (i in 0..steps) {
                    val theta = 2.0 * PI * i / steps
                    val r = baseR + (maxR * amp) * cos(n * theta).toFloat()
                    val x = cx + r * cos(theta).toFloat()
                    val y = cy + r * sin(theta).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
        }
    }

    override fun draw(canvas: Canvas) {
        if (styleMode != STYLE_NONE && !path.isEmpty) {
            canvas.drawPath(path, paint)
        }
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        const val KEY_ICON_BADGE_SHAPE = "zeroone_icon_badge_shape"
        const val STYLE_SCALLOP = 0
        const val STYLE_CIRCLE = 1
        const val STYLE_SQUIRCLE = 2
        const val STYLE_ROUNDED_SQUARE = 3
        const val STYLE_NONE = 4

        @JvmStatic
        fun readStyleMode(context: Context): Int =
            runCatching {
                Settings.System.getInt(context.contentResolver, KEY_ICON_BADGE_SHAPE, STYLE_SCALLOP)
            }.getOrDefault(STYLE_SCALLOP).coerceIn(STYLE_SCALLOP, STYLE_NONE)
    }
}
