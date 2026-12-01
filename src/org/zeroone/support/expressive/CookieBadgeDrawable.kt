/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import androidx.annotation.ColorInt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * View-layer Material 3 Expressive scalloped "cookie" background [Drawable] that mirrors
 * [CookieShape] in Compose so XML preference screens and Compose screens share one silhouette.
 */
class CookieBadgeDrawable(
    @ColorInt fillColor: Int,
    private val lobes: Int = 8,
    private val depth: Float = 0.085f,
) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fillColor
    }
    private val path = Path()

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
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val cx = bounds.left + w / 2f
        val cy = bounds.top + h / 2f
        val maxR = minOf(w, h) / 2f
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

    override fun draw(canvas: Canvas) {
        if (!path.isEmpty) {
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
}
