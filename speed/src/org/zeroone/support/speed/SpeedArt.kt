/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.speed

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Draws the network speed indicator, for the status bar and for the preview in the Hub. One unit is
 * one dp of a status bar; every style is about 17 units high around the middle.
 */
class SpeedArt {
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        // Digits of one width, so a number does not shake while it changes
        fontFeatureSettings = "tnum"
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val medium = Typeface.create(Typeface.DEFAULT, 500, false)
    private val bold = Typeface.create(Typeface.DEFAULT, 700, false)

    /** How wide the indicator is in pixels. */
    fun width(unit: Float, look: SpeedLook, traffic: SpeedTraffic): Float =
        paint(null, look, traffic, NO_COLORS, 1f) * unit * look.size / 100f

    /**
     * @param right the right edge of the indicator
     * @param middle the middle of its height
     * @param progress 0..1 since the speed has changed, for the styles that move
     */
    fun draw(
        canvas: Canvas,
        right: Float,
        middle: Float,
        unit: Float,
        look: SpeedLook,
        traffic: SpeedTraffic,
        colors: SpeedColors,
        progress: Float = 1f,
    ) {
        val scale = unit * look.size / 100f
        val count = canvas.save()
        canvas.translate(right, middle)
        canvas.scale(scale, scale)
        paint(canvas, look, traffic, colors, progress)
        canvas.restoreToCount(count)
    }

    /** Draws leftwards from 0, or only measures without a canvas; returns the width in units. */
    private fun paint(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors, progress: Float): Float {
        type.typeface = if (look.bold) bold else medium
        return when (look.style) {
            SpeedStyle.STACK -> stack(c, look, t, colors)
            SpeedStyle.LINE -> oneLine(c, look, t, colors)
            SpeedStyle.TWO_WAY -> twoWay(c, look, t, colors)
            SpeedStyle.CAPSULE -> capsule(c, look, t, colors)
            SpeedStyle.BARS -> bars(c, look, t, colors)
            SpeedStyle.WAVE -> wave(c, look, t, colors, progress)
            SpeedStyle.DOTS -> dots(c, t, colors)
            SpeedStyle.ARROWS -> arrows(c, look, t, colors, progress)
        }
    }

    private fun stack(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors): Float {
        val words = words(t.now.of(look.count), look.bits)
        val number = text(c, words.number, 0f, 1.6f, 10.5f, colors.ink, 1f)
        val unit = text(c, words.unit, 0f, 8.6f, 6.6f, colors.ink, 0.85f)
        return if (look.steady) max(longest(10.5f), longestUnit(6.6f, look.bits)) else max(number, unit)
    }

    private fun oneLine(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors): Float {
        val words = words(t.now.of(look.count), look.bits)
        val unit = text(c, words.unit, 0f, 4f, 8.4f, colors.ink, 0.8f)
        val number = text(c, words.number, -unit - 2, 4f, 11.6f, colors.ink, 1f)
        return 2 + if (look.steady) longest(11.6f) + longestUnit(8.4f, look.bits) else number + unit
    }

    private fun twoWay(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors): Float {
        val up = way(c, look, t.now.up, -1.4f, true, colors)
        val down = way(c, look, t.now.down, 7.8f, false, colors)
        return if (look.steady) 8.8f + longest(8.2f) + wide("M", 6.8f) else max(up, down)
    }

    private fun way(c: Canvas?, look: SpeedLook, bytes: Long, y: Float, up: Boolean, colors: SpeedColors): Float {
        val words = words(bytes, look.bits)
        val busy = isBusy(bytes)
        if (c != null) {
            arrow(c, look.arrow, -3f, y - 2.9f, 6.6f, up, if (busy) colors.accent else colors.ink, if (busy) 1f else 0.4f)
        }
        val prefix = text(c, words.prefix, -8f, y, 6.8f, colors.ink, if (busy) 0.8f else 0.45f)
        val number = text(c, words.number, -8.8f - prefix, y, 8.2f, colors.ink, if (busy) 1f else 0.5f)
        return 8.8f + prefix + number
    }

    private fun capsule(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors): Float {
        val words = words(t.now.of(look.count), look.bits)
        val number = wide(words.number, 9.6f)
        val unit = wide(words.unit, 7f)
        val inside = 2 + if (look.steady) longest(9.6f) + longestUnit(7f, look.bits) else number + unit
        val width = inside + 13
        if (c != null) {
            fill.tint(colors.accent, 1f)
            c.drawRoundRect(-width, -8f, 0f, 8f, 8f, 8f, fill)
            val end = -(width - number - unit - 2) / 2
            text(c, words.unit, end, 3.4f, 7f, colors.onAccent, 0.85f)
            text(c, words.number, end - unit - 2, 3.4f, 9.6f, colors.onAccent, 1f)
        }
        return width
    }

    private fun bars(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors): Float {
        val words = words(t.now.of(look.count), look.bits)
        val count = SpeedTraffic.HISTORY
        if (c != null) {
            // Empty places on the left until there is a past
            val missing = count - t.samples.size
            for (i in 0 until count) {
                val load = t.samples.getOrNull(i - missing)?.let { load(it.of(look.count)) } ?: 0f
                val x = -(count - i) * BAR + 1
                fill.tint(colors.accent, 0.35f + 0.65f * (i + 1) / count)
                c.drawRoundRect(x, 5.4f - 13 * load, x + 2.1f, 7.4f, 1.05f, 1.05f, fill)
            }
        }
        val at = -count * BAR - 2
        val number = text(c, words.number, at, 1.4f, 9.4f, colors.ink, 1f)
        val unit = text(c, words.unit, at, 8f, 6f, colors.ink, 0.8f)
        return -at + if (look.steady) max(longest(9.4f), longestUnit(6f, look.bits)) else max(number, unit)
    }

    private fun wave(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors, progress: Float): Float {
        val bytes = t.now.of(look.count)
        val words = words(bytes, look.bits)
        val unit = text(c, words.unit, 0f, 1.2f, 6.4f, colors.ink, 0.85f)
        text(c, words.number, -unit - 1.4f, 1.2f, 9.6f, colors.ink, 1f)
        val width = max(31f, longest(9.6f) + 1.4f + longestUnit(6.4f, look.bits))
        if (c != null) {
            val load = load(bytes)
            val end = -width + 1 + (width - 2) * max(0.03f, load)
            line.strokeWidth = 1.9f
            if (end < -5) {
                line.tint(colors.ink, 0.28f)
                c.drawLine(end + 3.6f, WAVE_Y, -1f, WAVE_Y, line)
            }
            // A whole turn, so it can begin again without a jump
            val phase = TAU * (1 - (1 - progress).pow(3))
            val swing = 1.7f * min(1f, load * 3)
            path.rewind()
            path.moveTo(-width + 1, WAVE_Y + sin((-width + 1) * 1.05f - phase) * swing)
            var x = -width + 1.5f
            while (x < end) {
                path.lineTo(x, WAVE_Y + sin(x * 1.05f - phase) * swing)
                x += 0.5f
            }
            path.lineTo(end, WAVE_Y + sin(end * 1.05f - phase) * swing)
            line.tint(colors.accent, 1f)
            c.drawPath(path, line)
        }
        return width
    }

    private fun dots(c: Canvas?, t: SpeedTraffic, colors: SpeedColors): Float {
        if (c != null) {
            row(c, t.now.up, -3f, colors)
            row(c, t.now.down, 3.6f, colors)
        }
        return 24.5f
    }

    private fun row(c: Canvas, bytes: Long, y: Float, colors: SpeedColors) {
        val lit = if (isBusy(bytes)) max(1, ceil(load(bytes) * DOTS).toInt()) else 0
        for (i in 0 until DOTS) {
            fill.tint(if (i < lit) colors.accent else colors.ink, if (i < lit) 1f else 0.26f)
            c.drawCircle(-22 + i * 4.9f, y, if (i < lit) 2f else 1.4f, fill)
        }
    }

    private fun arrows(c: Canvas?, look: SpeedLook, t: SpeedTraffic, colors: SpeedColors, progress: Float): Float {
        if (c != null) {
            big(c, look, t.now.up, -16f, true, colors, progress)
            big(c, look, t.now.down, -5.4f, false, colors, progress)
        }
        return 22f
    }

    private fun big(c: Canvas, look: SpeedLook, bytes: Long, x: Float, up: Boolean, colors: SpeedColors, progress: Float) {
        val load = load(bytes)
        val busy = isBusy(bytes)
        val hop = if (busy) sin(progress * TAU / 2) * 1.6f * load else 0f
        arrow(c, look.arrow, x, if (up) -hop else hop, 11f, up, if (busy) colors.accent else colors.ink, if (busy) 0.45f + 0.55f * load else 0.22f)
    }

    private fun arrow(c: Canvas, kind: SpeedArrow, x: Float, y: Float, size: Float, up: Boolean, color: Int, alpha: Float) {
        // Both kinds point down here
        path.rewind()
        val count = c.save()
        c.translate(x, y)
        c.scale(size, if (up) -size else size)
        when (kind) {
            SpeedArrow.ARROW -> {
                path.moveTo(0f, -0.45f)
                path.lineTo(0f, 0.42f)
                path.moveTo(-0.34f, 0.1f)
                path.lineTo(0f, 0.45f)
                path.lineTo(0.34f, 0.1f)
            }
            SpeedArrow.CHEVRON -> {
                path.moveTo(-0.36f, -0.16f)
                path.lineTo(0f, 0.22f)
                path.lineTo(0.36f, -0.16f)
            }
            SpeedArrow.DROP -> {
                path.moveTo(-0.42f, -0.28f)
                path.quadTo(0f, -0.5f, 0.42f, -0.28f)
                path.quadTo(0.34f, 0.12f, 0f, 0.46f)
                path.quadTo(-0.34f, 0.12f, -0.42f, -0.28f)
                path.close()
            }
        }
        if (kind == SpeedArrow.DROP) {
            fill.tint(color, alpha)
            c.drawPath(path, fill)
        } else {
            line.strokeWidth = 0.2f
            line.tint(color, alpha)
            c.drawPath(path, line)
        }
        c.restoreToCount(count)
    }

    /** Writes [text] so that it ends at [right]; returns its width. */
    private fun text(c: Canvas?, text: String, right: Float, y: Float, size: Float, color: Int, alpha: Float): Float {
        val width = wide(text, size)
        if (c != null) {
            type.tint(color, alpha)
            c.drawText(text, right - width, y, type)
        }
        return width
    }

    private fun wide(text: String, size: Float): Float {
        type.textSize = size
        return type.measureText(text)
    }

    private fun longest(size: Float) = wide("000", size)

    private fun longestUnit(size: Float, bits: Boolean) = wide(if (bits) "Mb/s" else "MB/s", size)

    private class Words(val number: String, val prefix: String, val unit: String)

    companion object {
        /** From when on a way counts as in use, in bytes a second. */
        private const val BUSY = 1024L

        private const val TAU = (PI * 2).toFloat()
        private const val BAR = 3.1f
        private const val DOTS = 5
        private const val WAVE_Y = 6.4f
        private val NO_COLORS = SpeedColors(0, 0, 0)

        /** At most three digits, so the number stays calm: 1.4, 14, 140. */
        private fun words(bytes: Long, bits: Boolean): Words {
            var value = (if (bits) bytes * 8f else bytes.toFloat()) / 1024
            var step = 0
            while (value >= 999.5f && step < 2) {
                value /= 1024
                step++
            }
            val number =
                if (value < 9.95f) {
                    val tenths = (value * 10).roundToInt()
                    "${tenths / 10}.${tenths % 10}"
                } else {
                    value.roundToInt().toString()
                }
            val prefix = if (step == 0) "K" else if (step == 1) "M" else "G"
            return Words(number, prefix, prefix + if (bits) "b/s" else "B/s")
        }

        /** 0..1, where every step of the same length is ten times the traffic: 1 KB/s to 100 MB/s. */
        private fun load(bytes: Long): Float =
            (log10(max(1L, bytes) / 1024f) / 5).coerceIn(0f, 1f)

        private fun isBusy(bytes: Long): Boolean = bytes >= BUSY

        private fun Paint.tint(color: Int, alpha: Float) {
            this.color = (color and 0xFFFFFF) or ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24)
        }
    }
}
