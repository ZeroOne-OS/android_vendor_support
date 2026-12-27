/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.lockinfo

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the info under the clock, for the lock screen and for the preview in ZeroOne Hub. All
 * sizes are in dp; [draw] scales the canvas.
 */
class LockInfoArt {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        // Digits of one width, so a number does not shake while it changes
        fontFeatureSettings = "tnum"
    }
    private val bold = Typeface.create(Typeface.DEFAULT, 700, false)
    private val medium = Typeface.create(Typeface.DEFAULT, 600, false)
    private val path = Path()
    private val part = Path()
    private val measure = PathMeasure()

    /**
     * @param width the room there is, in pixels
     * @param unit pixels of one dp
     * @param compact the thin line of values that leaves the room to the notifications
     * @param centered where a compact line stands; the looks are always in the middle
     */
    fun draw(
        canvas: Canvas,
        width: Float,
        unit: Float,
        style: LockInfoStyle,
        values: List<LockInfoValue>,
        colors: LockInfoColors,
        compact: Boolean = false,
        centered: Boolean = true,
    ) {
        if (values.isEmpty() || unit <= 0f) return
        val room = width / unit
        val count = canvas.save()
        canvas.scale(unit, unit)
        when {
            compact -> drawLine(canvas, room, values, colors, centered)
            style == LockInfoStyle.RINGS -> drawRings(canvas, room, values, colors)
            style == LockInfoStyle.BAR -> drawBar(canvas, room, values, colors)
            else -> drawTiles(canvas, room, values, colors)
        }
        canvas.restoreToCount(count)
    }

    // ------------------------------------------------------------------------------- the looks

    private fun drawRings(c: Canvas, room: Float, values: List<LockInfoValue>, colors: LockInfoColors) {
        val n = values.size
        val largest = if (n > 4) SMALL_RING else RING_HEIGHT
        val size = min(largest, (room - (n - 1) * MIN_GAP) / n)
        val gap = if (n > 1) min(MAX_GAP, (room - n * size) / (n - 1)) else 0f
        var left = (room - n * size - (n - 1) * gap) / 2
        val top = (RING_HEIGHT - size) / 2
        values.forEach { value ->
            drawRing(c, left, top, size / RING_HEIGHT, value, colors)
            left += size + gap
        }
    }

    private fun drawRing(c: Canvas, left: Float, top: Float, scale: Float, value: LockInfoValue, colors: LockInfoColors) {
        val isBattery = value.item == LockInfoItem.BATTERY
        val count = c.save()
        c.translate(left, top)
        c.scale(scale, scale)
        val middle = RING_HEIGHT / 2
        fill.color = colors.glass
        c.drawCircle(middle, middle, middle, fill)
        line.color = colors.edge
        line.strokeWidth = 1f
        c.drawCircle(middle, middle, middle - 0.5f, line)

        val radius = middle - 5f
        line.strokeWidth = 4f
        // The rest keeps a distance to both ends of the reached part
        val rest = 1f - value.part - 2 * RING_SPACE
        if (rest > 0f) {
            line.color = colors.track
            c.drawArc(
                middle - radius, middle - radius, middle + radius, middle + radius,
                -90f + 360f * (value.part + RING_SPACE), 360f * rest, false, line,
            )
        }
        if (value.part > 0f) {
            line.color = if (isBattery) colors.battery else colors.accent
            path.rewind()
            val steps = (RING_STEPS * value.part).toInt().coerceAtLeast(1)
            for (i in 0..steps) {
                val turn = 2 * PI * value.part * i / steps
                val r = radius + if (isBattery) WAVE * sin(turn * WAVES).toFloat() else 0f
                val x = middle + r * sin(turn).toFloat()
                val y = middle - r * cos(turn).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            c.drawPath(path, line)
        }

        drawIcon(c, value, middle - 7f, 15.5f, 14f, colors.ink)
        text(c, value.number, middle, 45f, 17f, bold, colors.ink, Paint.Align.CENTER, room = 50f)
        text(c, value.unit, middle, 57f, 11f, medium, colors.ink, Paint.Align.CENTER, room = 40f)
        c.restoreToCount(count)
    }

    private fun drawBar(c: Canvas, room: Float, values: List<LockInfoValue>, colors: LockInfoColors) {
        val width = min(room, values.size * BAR_CELL + 2 * BAR_SIDE)
        val left = (room - width) / 2
        val round = BAR_HEIGHT / 2
        glass(c, left, 0f, left + width, BAR_HEIGHT, round, colors)
        val cell = (width - 2 * BAR_SIDE) / values.size
        values.forEachIndexed { i, value ->
            val number = measureText(value.number, 16f, bold)
            val content = BAR_ICON + BAR_SPACE + maxOf(number, measureText(value.unit, 11f, medium))
            var x = left + BAR_SIDE + cell * i + (cell - content) / 2
            val tone = if (value.item == LockInfoItem.BATTERY) colors.battery else colors.accent
            drawIcon(c, value, x, (BAR_HEIGHT - BAR_ICON) / 2, BAR_ICON, tone)
            x += BAR_ICON + BAR_SPACE
            text(c, value.number, x, 27f, 16f, bold, colors.ink)
            text(c, value.unit, x, 40.5f, 11f, medium, colors.ink)
        }
    }

    private fun drawTiles(c: Canvas, room: Float, values: List<LockInfoValue>, colors: LockInfoColors) {
        val width = min(room, TILES_WIDTH)
        var left = (room - width) / 2
        val right = left + width
        val battery = values.firstOrNull { it.item == LockInfoItem.BATTERY }
        val rest = values.filter { it.item != LockInfoItem.BATTERY }
        if (battery != null) {
            val end = if (rest.isEmpty()) right else left + BATTERY_TILE
            drawBatteryTile(c, left, end, battery, colors)
            left = end + TILE_GAP
        }
        if (rest.isEmpty()) return

        // Two in a row; the first one takes a row of its own when one is left over
        val alone = rest.size % 2
        val rows = (rest.size + 1) / 2
        val height = (TILES_HEIGHT - (rows - 1) * TILE_GAP) / rows
        val half = (right - left - TILE_GAP) / 2
        rest.forEachIndexed { i, value ->
            val place = i + alone
            val top = (place / 2) * (height + TILE_GAP)
            if (i == 0 && alone == 1) {
                drawTile(c, left, 0f, right, height, value, colors)
            } else {
                val x = left + (place % 2) * (half + TILE_GAP)
                drawTile(c, x, top, x + half, top + height, value, colors)
            }
        }
    }

    private fun drawBatteryTile(c: Canvas, left: Float, right: Float, value: LockInfoValue, colors: LockInfoColors) {
        fill.color = colors.tile
        c.drawRoundRect(left, 0f, right, TILES_HEIGHT, 28f, 28f, fill)
        drawIcon(c, value, left + 16f, 14f, 20f, colors.onTile)
        drawZero(c, right - 10f - ZERO_WIDTH, 12f, value.part, colors)
        text(c, value.number, left + 16f, 122f, 34f, bold, colors.onTile)
        text(c, value.unit, left + 18f + measureText(value.number, 34f, bold), 122f, 17f, bold, colors.onTile)
    }

    /** The zero of the ZeroOne mark, filled as far as the battery is. */
    private fun drawZero(c: Canvas, left: Float, top: Float, filled: Float, colors: LockInfoColors) {
        val count = c.save()
        c.translate(left, top)
        val scale = ZERO_WIDTH / 300f
        c.scale(scale, scale)
        c.translate(-106f, -80f)
        path.rewind()
        path.moveTo(256f, 118f)
        path.arcTo(172f, 118f, 340f, 286f, -90f, 90f, false)
        path.lineTo(340f, 310f)
        path.arcTo(172f, 226f, 340f, 394f, 0f, 180f, false)
        path.lineTo(172f, 202f)
        path.arcTo(172f, 118f, 340f, 286f, 180f, 90f, false)
        path.close()
        line.strokeCap = Paint.Cap.BUTT
        line.strokeWidth = 46f
        line.color = colors.onTile
        line.alpha = 46
        c.drawPath(path, line)
        measure.setPath(path, false)
        part.rewind()
        measure.getSegment(0f, measure.length * filled, part, true)
        line.color = colors.onTile
        c.drawPath(part, line)
        line.strokeCap = Paint.Cap.ROUND

        path.rewind()
        path.moveTo(118f, 421f)
        path.lineTo(118f, 367f)
        path.lineTo(394f, 91f)
        path.lineTo(394f, 145f)
        path.close()
        line.strokeWidth = 16f
        line.color = colors.tile
        c.drawPath(path, line)
        fill.color = colors.slash
        c.drawPath(path, fill)
        c.restoreToCount(count)
    }

    private fun drawTile(
        c: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        value: LockInfoValue,
        colors: LockInfoColors,
    ) {
        glass(c, left, top, right, bottom, 20f, colors)
        val inner = left + 10f
        val middle = (top + bottom) / 2
        drawIcon(c, value, inner, middle - 14.5f, 15f, colors.ink)
        val start = inner + 20f
        val room = right - 8f - start
        val number = measureText(value.number, 15f, bold)
        val unit = measureText(value.unit, 11f, medium)
        // A wide font: better a little smaller than over the edge
        val fit = min(1f, room / (number + 3f + unit))
        text(c, value.number, start, middle - 1.5f, 15f * fit, bold, colors.ink)
        text(c, value.unit, start + (number + 3f) * fit, middle - 1.5f, 11f * fit, medium, colors.ink)
        fill.color = colors.track
        c.drawRoundRect(inner, middle + 8f, right - 10f, middle + 12f, 2f, 2f, fill)
        val end = inner + (right - 10f - inner) * value.part
        if (end - inner >= 4f) {
            fill.color = colors.accent
            c.drawRoundRect(inner, middle + 8f, end, middle + 12f, 2f, 2f, fill)
        }
    }

    private fun drawLine(c: Canvas, room: Float, values: List<LockInfoValue>, colors: LockInfoColors, centered: Boolean) {
        val widths = values.map { LINE_ICON + LINE_SPACE + measureText(it.text, 14f, bold) }
        val all = widths.sum()
        val gap = if (values.size > 1) min(LINE_GAP, (room - all) / (values.size - 1)).coerceAtLeast(4f) else 0f
        val width = all + gap * (values.size - 1)
        val scale = min(1f, room / width)
        val count = c.save()
        c.translate(if (centered) (room - width * scale) / 2 else 0f, 0f)
        c.scale(scale, scale)
        var x = 0f
        values.forEachIndexed { i, value ->
            drawIcon(c, value, x, (LINE_HEIGHT - LINE_ICON) / 2, LINE_ICON, colors.ink)
            text(c, value.text, x + LINE_ICON + LINE_SPACE, LINE_HEIGHT / 2 + 5f, 14f, bold, colors.ink)
            x += widths[i] + gap
        }
        c.restoreToCount(count)
    }

    // ----------------------------------------------------------------------------------- parts

    private fun glass(c: Canvas, left: Float, top: Float, right: Float, bottom: Float, round: Float, colors: LockInfoColors) {
        fill.color = colors.glass
        c.drawRoundRect(left, top, right, bottom, round, round, fill)
        line.color = colors.edge
        line.strokeWidth = 1f
        c.drawRoundRect(left + 0.5f, top + 0.5f, right - 0.5f, bottom - 0.5f, round - 0.5f, round - 0.5f, line)
    }

    private fun measureText(text: String, size: Float, face: Typeface): Float {
        type.typeface = face
        type.textSize = size
        return type.measureText(text)
    }

    /** @param room the text gets smaller when it is wider than this */
    private fun text(
        c: Canvas,
        text: String,
        x: Float,
        baseline: Float,
        size: Float,
        face: Typeface,
        color: Int,
        align: Paint.Align = Paint.Align.LEFT,
        room: Float = Float.MAX_VALUE,
    ) {
        val width = measureText(text, size, face)
        if (width > room) type.textSize = size * room / width
        type.color = color
        type.textAlign = align
        c.drawText(text, x, baseline, type)
        type.textAlign = Paint.Align.LEFT
    }

    /** The icons are drawn on a field of 24 by 24. */
    private fun drawIcon(c: Canvas, value: LockInfoValue, left: Float, top: Float, size: Float, color: Int) {
        val count = c.save()
        c.translate(left, top)
        c.scale(size / 24f, size / 24f)
        path.rewind()
        when (value.item) {
            LockInfoItem.BATTERY -> {
                path.moveTo(10f, 3f)
                path.lineTo(14f, 3f)
                path.addRoundRect(6.5f, 5.5f, 17.5f, 21f, 1.5f, 1.5f, Path.Direction.CW)
                if (value.isCharging) {
                    path.moveTo(13f, 8.8f)
                    path.lineTo(10f, 13.6f)
                    path.lineTo(14f, 13.6f)
                    path.lineTo(11f, 18f)
                } else {
                    path.moveTo(10f, 12.5f)
                    path.lineTo(14f, 12.5f)
                    path.moveTo(10f, 16.5f)
                    path.lineTo(14f, 16.5f)
                }
            }
            LockInfoItem.VOLUME -> {
                path.moveTo(4f, 10f)
                path.lineTo(4f, 14f)
                path.lineTo(7.5f, 14f)
                path.lineTo(12.5f, 18f)
                path.lineTo(12.5f, 6f)
                path.lineTo(7.5f, 10f)
                path.close()
                path.addArc(9.35f, 8f, 17.35f, 16f, -48.6f, 97.2f)
                path.addArc(4.69f, 4f, 20.69f, 20f, -43.4f, 86.8f)
            }
            LockInfoItem.CPU -> {
                path.addRect(7f, 7f, 17f, 17f, Path.Direction.CW)
                path.addRect(10.5f, 10.5f, 13.5f, 13.5f, Path.Direction.CW)
                for (pin in floatArrayOf(9.5f, 14.5f)) {
                    path.moveTo(pin, 4f)
                    path.lineTo(pin, 7f)
                    path.moveTo(pin, 17f)
                    path.lineTo(pin, 20f)
                    path.moveTo(4f, pin)
                    path.lineTo(7f, pin)
                    path.moveTo(17f, pin)
                    path.lineTo(20f, pin)
                }
            }
            LockInfoItem.GPU -> {
                path.moveTo(12f, 3f)
                path.lineTo(20f, 7.5f)
                path.lineTo(20f, 16.5f)
                path.lineTo(12f, 21f)
                path.lineTo(4f, 16.5f)
                path.lineTo(4f, 7.5f)
                path.close()
                path.moveTo(4f, 7.5f)
                path.lineTo(12f, 12f)
                path.lineTo(20f, 7.5f)
                path.moveTo(12f, 12f)
                path.lineTo(12f, 21f)
            }
            LockInfoItem.TEMPERATURE -> {
                path.moveTo(10f, 14.5f)
                path.lineTo(10f, 5f)
                path.arcTo(10f, 3f, 14f, 7f, 180f, 180f, false)
                path.lineTo(14f, 14.5f)
                path.arcTo(8f, 13.96f, 16f, 21.96f, -60f, 300f, false)
                path.close()
                path.moveTo(12f, 10f)
                path.lineTo(12f, 18f)
            }
        }
        line.color = color
        line.strokeWidth = 2f
        c.drawPath(path, line)
        c.restoreToCount(count)
    }

    companion object {
        const val RING_HEIGHT = 74f
        const val BAR_HEIGHT = 56f
        const val TILES_HEIGHT = 136f
        const val LINE_HEIGHT = 20f

        /** How high the info is, in dp. */
        fun height(style: LockInfoStyle, compact: Boolean): Float =
            when {
                compact -> LINE_HEIGHT
                style == LockInfoStyle.RINGS -> RING_HEIGHT
                style == LockInfoStyle.BAR -> BAR_HEIGHT
                else -> TILES_HEIGHT
            }

        private const val SMALL_RING = 62f
        private const val MIN_GAP = 6f
        private const val MAX_GAP = 18f
        private const val RING_SPACE = 0.07f
        private const val RING_STEPS = 180
        private const val WAVE = 1.5f
        private const val WAVES = 14
        private const val BAR_CELL = 86f
        private const val BAR_SIDE = 8f
        private const val BAR_ICON = 20f
        private const val BAR_SPACE = 7f
        private const val TILES_WIDTH = 360f
        private const val BATTERY_TILE = 124f
        private const val TILE_GAP = 8f
        private const val ZERO_WIDTH = 66f
        private const val LINE_ICON = 16f
        private const val LINE_SPACE = 5f
        private const val LINE_GAP = 26f
    }
}
