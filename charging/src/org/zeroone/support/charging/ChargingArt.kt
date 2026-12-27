/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.charging

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Draws the charging animations: the one that plays when the charger is plugged in ([drawPlug]) and
 * the calm one that goes on behind the lock screen ([drawCalm]). Every frame depends on its
 * [ChargingFrame] alone, so the lock screen and the preview in the Hub show the same.
 *
 * Everything is laid out on a screen 360 units wide, or 640 high where that is less.
 */
class ChargingArt {
    private var w = 360f
    private var h = 780f
    private var t = 0f

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG)
    private val type = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val path = Path()
    private val piece = Path()
    private val matrix = Matrix()
    private val bounds = Rect()
    private val glows = HashMap<Int, Shader>()
    private val faces = HashMap<Int, Typeface>()
    private val percents = HashMap<Int, String>()
    private var locale: Locale? = null
    private var liquid: LinearGradient? = null
    private var liquidKey = 0L
    private var edges: List<PathMeasure> = emptyList()
    private var edgeKey = 0
    private var wires: List<PathMeasure> = emptyList()
    private var wireKey = 0
    private val aurora by lazy(LazyThreadSafetyMode.NONE) { RuntimeShader(AURORA) }

    /** The animation of plugging in, [DURATION] seconds long. The caller fades it out. */
    fun drawPlug(canvas: Canvas, width: Float, height: Float, frame: ChargingFrame) {
        inUnits(canvas, width, height, frame) { scale ->
            when (frame.style) {
                ChargingStyle.NONE -> Unit
                ChargingStyle.RIPPLE -> ripple(canvas, frame)
                ChargingStyle.BOLT -> bolt(canvas, frame)
                ChargingStyle.EDGE_GLOW -> edge(canvas, frame, frame.cornerRadius / scale)
                ChargingStyle.LIQUID -> liquid(canvas, frame)
                ChargingStyle.ORBIT -> orbit(canvas, frame)
                ChargingStyle.BLOOM -> bloom(canvas, frame)
                ChargingStyle.PARTICLES -> particles(canvas, frame)
                ChargingStyle.AURORA -> aurora(canvas, frame)
                ChargingStyle.CURRENT -> current(canvas, frame)
                ChargingStyle.BIG_NUMBER -> number(canvas, frame)
                ChargingStyle.DOT_GRID -> dots(canvas, frame)
            }
        }
    }

    /**
     * The animation of a phone that keeps charging: slow, and made to be behind other things.
     *
     * @param badgeBottom the lower edge of the free space for a badge, in pixels
     * @param badgeAlpha how much of a badge to show, 0 when something else is in its place
     */
    fun drawCalm(
        canvas: Canvas,
        width: Float,
        height: Float,
        frame: ChargingFrame,
        badgeBottom: Float,
        badgeAlpha: Float,
    ) {
        inUnits(canvas, width, height, frame) { scale ->
            val badge = min(h * 0.805f, badgeBottom / scale - 68f)
            when (frame.style) {
                ChargingStyle.NONE -> return@inUnits
                ChargingStyle.RIPPLE -> calmRipple(canvas, frame)
                ChargingStyle.BOLT -> calmBolt(canvas, frame, badge, badgeAlpha)
                ChargingStyle.EDGE_GLOW -> calmEdge(canvas, frame, frame.cornerRadius / scale)
                ChargingStyle.LIQUID -> calmLiquid(canvas, frame)
                ChargingStyle.ORBIT -> calmOrbit(canvas, frame, badge, badgeAlpha)
                ChargingStyle.BLOOM -> calmBloom(canvas, frame, badge, badgeAlpha)
                ChargingStyle.PARTICLES -> calmParticles(canvas, frame)
                ChargingStyle.AURORA -> curtain(canvas, frame.colors, 330f, 0.85f, t * 0.35f)
                ChargingStyle.CURRENT -> calmCurrent(canvas, frame)
                ChargingStyle.BIG_NUMBER -> calmNumber(canvas, frame, badge, badgeAlpha)
                ChargingStyle.DOT_GRID -> calmDots(canvas, frame)
            }
            // What the lock screen writes at the lower edge stays readable on it
            glow(canvas, w / 2, h - 54f, 104f, GROUND, 0.5f, squash = 0.52f)
        }
    }

    private inline fun inUnits(
        canvas: Canvas,
        width: Float,
        height: Float,
        frame: ChargingFrame,
        draw: (scale: Float) -> Unit,
    ) {
        if (width <= 0f || height <= 0f) return
        val scale = min(min(width, height) / 360f, height / 640f)
        w = width / scale
        h = height / scale
        t = frame.time
        val count = canvas.save()
        canvas.scale(scale, scale)
        draw(scale)
        canvas.restoreToCount(count)
    }

    // Plugging in

    private fun ripple(c: Canvas, f: ChargingFrame) {
        val x = f.portX * w
        val y = f.portY * h + if (f.portY > 0.9f) 10f else 0f
        val far = hypot(max(x, w - x), max(y, h - y)) + 50f
        glow(c, x, y, 460f * out(seg(0f, 0.9f)), f.colors.primary, 0.55f * (1 - seg(1.4f, 3f)))
        for (i in 0 until f.speed + 3) {
            val k = seg(i * 0.26f, i * 0.26f + 1.9f)
            if (k <= 0f || k >= 1f) continue
            val r = lerp(30f, far, out(k))
            line.strokeWidth = lerp(64f, 5f, out(k))
            line.tint(if (i % 2 == 1) f.colors.tertiary else f.colors.primary, (1 - k).pow(1.4f) * 0.85f)
            polar(x, y, 0f) { a -> r * (1 + 0.018f * sin(a * 14 + t * 5) * (1 - k)) }
            c.drawPath(path, line)
        }
        val a = seg(0.3f, 0.7f)
        val base = h * lerp(0.782f, 0.718f, out(a))
        percent(c, counted(f), w / 2, base, 84f, Color.WHITE, a)
        words(c, f, base + 38f, a)
    }

    private fun bolt(c: Canvas, f: ChargingFrame) {
        val x = w / 2
        val y = h * 0.45f
        val s = spring(seg(0.05f, 1.1f))
        val hit = 1 - seg(0.1f, 0.75f)
        glow(c, x, y, 320f, f.colors.primary, 0.30f * seg(0f, 0.25f) + hit * 0.45f * seg(0.1f, 0.16f))
        fill.tint(f.colors.container, 0.96f)
        polar(x, y, t * 0.35f) { a -> 104 * s * (1 + 0.075f * cos(a * 9)) }
        c.drawPath(path, fill)
        if (s > 0f) {
            boltPath(x, y, 1.25f * s)
            fill.tint(f.colors.primary, 0.28f)
            line.tint(f.colors.primary, 0.28f)
            line.strokeWidth = 12f
            c.drawPath(path, line)
            c.drawPath(path, fill)
            val top = lerp(y + 70, y + 66 - 132 * f.level / 100f, out(seg(0.45f, 1.5f)))
            c.save()
            c.clipPath(path)
            fill.tint(f.colors.primary, 1f)
            surface(x - 120, x + 120, y + 90) { px -> top + sin(px * 0.09f + t * 7) * 3 }
            c.drawPath(path, fill)
            c.restore()
        }
        val k = out(seg(0.16f, 0.85f))
        if (k > 0f && k < 1f) {
            line.strokeWidth = 4f
            for (i in 0 until 14) {
                val angle = i / 14f * TAU + 0.2f
                val near = lerp(112f, 175 + rand(i) * 50, k)
                val end = near + 18 * (1 - k)
                line.tint(if (i % 3 != 0) f.colors.primary else f.colors.tertiary, 1 - k)
                c.drawLine(x + cos(angle) * near, y + sin(angle) * near, x + cos(angle) * end, y + sin(angle) * end, line)
            }
        }
        val a = seg(0.4f, 0.8f)
        percent(c, counted(f), x, y + 209, 68f, Color.WHITE, a)
        words(c, f, y + 243, a)
    }

    private fun edge(c: Canvas, f: ChargingFrame, corner: Float) {
        val sides = edgesOf(corner)
        val half = sides[0].length
        val lit = half * f.level / 100f * out(seg(0f, 1.25f))
        val breathe = 0.78f + 0.22f * sin(t * (3 + f.speed * 1.6f))
        for (side in sides) {
            segment(side, 0f, half)
            line.strokeWidth = 4f
            line.tint(f.colors.primary, 0.16f * seg(0f, 0.3f))
            c.drawPath(piece, line)
            if (lit < 1f) continue
            segment(side, 0f, lit)
            for (i in GLOW_WIDTHS.indices) {
                line.strokeWidth = GLOW_WIDTHS[i]
                line.tint(f.colors.tertiary, GLOW_ALPHAS[i] * breathe)
                c.drawPath(piece, line)
            }
            line.strokeWidth = 7f
            line.tint(f.colors.primary, 0.95f)
            c.drawPath(piece, line)
            // A spark keeps running along the lit part
            val at = fraction(t * (0.5f + f.speed * 0.22f)) * lit
            segment(side, at, min(at + 26, lit))
            line.tint(Color.WHITE, 0.9f * seg(0.9f, 1.2f))
            c.drawPath(piece, line)
        }
        val a = seg(0.35f, 0.75f)
        percent(c, counted(f), w / 2, h * 0.82f, 62f, Color.WHITE, a)
        words(c, f, h * 0.82f + 32, a)
    }

    private fun liquid(c: Canvas, f: ChargingFrame) {
        val rise = lerp(out(seg(0f, 1.5f)), spring(seg(0f, 2.2f)), 0.28f) * f.level / 100f
        val top = lerp(h + 30, 0f, rise)
        val swing = lerp(26f, 9f, seg(0.3f, 2f))
        fill.tint(f.colors.tertiary, 0.55f)
        waves(top - 16, swing, t * 3.4f + 2)
        c.drawPath(path, fill)
        waves(top, swing, t * 4.2f)
        c.drawPath(path, liquidPaint(f.colors.primary, f.colors.deep, top))
        c.save()
        c.clipPath(path)
        for (i in 0 until 16 + f.speed * 6) {
            val k = fraction(rand(i) + t * (0.28f + rand(i + 40) * 0.3f))
            fill.tint(Color.WHITE, 0.30f * (1 - k))
            c.drawCircle(rand(i + 9) * w + sin(k * 9 + i) * 8, lerp(h + 10, top, k), 2 + rand(i + 70) * 7, fill)
        }
        c.restore()
        // The number changes its color exactly where the surface crosses it
        val a = seg(0.25f, 0.6f)
        val base = h * 0.538f
        for (inside in BOTH) {
            c.save()
            if (inside) c.clipPath(path) else c.clipOutPath(path)
            val ink = if (inside) f.colors.onPrimary else Color.WHITE
            percent(c, counted(f), w / 2, base, 108f, ink, a)
            words(c, f, base + 40, a, ink)
            c.restore()
        }
    }

    private fun orbit(c: Canvas, f: ChargingFrame) {
        val x = w / 2
        val y = h * 0.46f
        val r = 104 * spring(seg(0f, 1f))
        glow(c, x, y, 230f, f.colors.primary, 0.22f * seg(0f, 0.5f))
        if (r > 1f) ring(c, f, x, y, r, out(seg(0.15f, 1.35f)) * f.level / 100f, 13f, 13, 5f, 6f, 0.13f)
        val moons = 2 + f.speed
        for (i in 0 until moons) {
            val angle = t * (2.1f + i * 0.3f) + i * TAU / moons
            val far = r + 40 + i * 9
            for (j in 13 downTo 0) {
                fill.tint(
                    if (i % 2 == 1) f.colors.primary else f.colors.tertiary,
                    (1 - j / 14f) * 0.85f * seg(0.3f, 0.7f),
                )
                c.drawCircle(x + cos(angle - j * 0.045f) * far, y + sin(angle - j * 0.045f) * far, 6.5f * (1 - j / 18f), fill)
            }
        }
        val a = seg(0.3f, 0.7f)
        percent(c, counted(f), x, y + 21, 62f, Color.WHITE, a)
        words(c, f, y + 206, a)
    }

    private fun bloom(c: Canvas, f: ChargingFrame) {
        val x = w / 2
        val y = h * 0.474f
        val s = spring(seg(0f, 1.2f))
        val step = t * 1.25f
        val at = floor(step).toInt()
        val k = inOut(clamp((step - at) * 1.8f))
        val from = FORMS[at.mod(FORMS.size)]
        val to = FORMS[(at + 1).mod(FORMS.size)]
        val turn = (at + k) * 0.8f
        fun form(r: Float, rotation: Float) =
            polar(x, y, rotation) { a ->
                r * (1 + lerp(from.depth, 0f, k) * cos(a * from.lobes) + lerp(0f, to.depth, k) * cos(a * to.lobes))
            }
        fill.tint(f.colors.tertiary, 0.30f)
        form(154 * s, -turn * 0.7f)
        c.drawPath(path, fill)
        fill.tint(f.colors.primary, 0.42f)
        form(133 * s, turn * 0.6f + 0.4f)
        c.drawPath(path, fill)
        fill.tint(f.colors.primary, 1f)
        form(110 * s, turn)
        c.drawPath(path, fill)
        val a = seg(0.25f, 0.55f)
        percent(c, counted(f), x, y + 24, 74f, f.colors.onPrimary, a, room = 176f)
        words(c, f, y + 214, a)
    }

    private fun particles(c: Canvas, f: ChargingFrame) {
        val x = w / 2
        val y = h * 0.46f
        val r = 100f
        val startX = f.portX * w
        val startY = f.portY * h + if (f.portY > 0.9f) 20f else 0f
        glow(c, x, y, 190f, f.colors.primary, 0.26f * seg(0.8f, 1.8f))
        glow(c, startX, startY - 5, 160f, f.colors.tertiary, 0.6f * (1 - seg(1.1f, 2f)))
        line.strokeWidth = 12f
        line.tint(f.colors.primary, 0.14f * seg(0.3f, 0.8f))
        c.drawCircle(x, y, r, line)
        val n = 150 + f.speed * 40
        for (i in 0 until n) {
            val start = rand(i) * 1.15f
            val k = seg(start, start + 0.95f)
            if (k <= 0f) continue
            val q = inOut(k)
            val angle = -TAU / 4 + i / n.toFloat() * TAU * f.level / 100f
            val wobble = 3 + rand(i + 5) * 11
            val goalX = x + cos(angle) * (r + (rand(i + 3) - 0.5f) * wobble)
            val goalY = y + sin(angle) * (r + (rand(i + 6) - 0.5f) * wobble)
            val midX = x + (rand(i + 20) - 0.5f) * 420
            val midY = lerp(h * 0.923f, h * 0.615f, rand(i + 21))
            val px = (1 - q) * (1 - q) * startX + 2 * q * (1 - q) * midX + q * q * goalX
            val py = (1 - q) * (1 - q) * startY + 2 * q * (1 - q) * midY + q * q * goalY
            // Not in front of the words
            val quiet = if (py > y + 150 && py < y + 212) 0.3f else 1f
            val twinkle = if (k >= 1f) 0.72f + 0.28f * sin(t * 6 + i) else 0.9f
            fill.tint(if (i % 4 != 0) f.colors.primary else f.colors.tertiary, twinkle * quiet)
            c.drawCircle(px, py, 1.6f + rand(i + 30) * 2.7f, fill)
        }
        val a = seg(0.45f, 0.9f)
        percent(c, counted(f), x, y + 21, 62f, Color.WHITE, a)
        words(c, f, y + 176, a)
    }

    private fun aurora(c: Canvas, f: ChargingFrame) {
        curtain(c, f.colors, h * 0.82f * out(seg(0f, 1.3f)), 1f, t)
        val a = seg(0.4f, 0.9f)
        val base = h * lerp(0.782f, 0.75f, out(a))
        glow(c, w / 2, base - 10, 230f, GROUND, 0.75f * a, squash = 0.62f)
        percent(c, counted(f), w / 2, base, 88f, Color.WHITE, a)
        words(c, f, base + 38, a)
    }

    private fun current(c: Canvas, f: ChargingFrame) {
        val x = w / 2
        val y = h * 0.513f
        val chip = 74 * spring(seg(0.35f, 1.2f))
        val per = 1 + f.speed
        wiresTo(y).forEachIndexed { i, wire ->
            val length = wire.length
            segment(wire, 0f, length * out(seg(i * 0.02f, 0.85f + i * 0.02f)))
            line.strokeWidth = 3.5f
            line.tint(f.colors.primary, 0.34f)
            c.drawPath(piece, line)
            if (t < 0.45f) return@forEachIndexed
            for (j in 0 until per) {
                val k = fraction(t * (0.75f + f.speed * 0.2f) + rand(i + 2) + j / per.toFloat())
                pulse(c, wire, k, 30f, if (i % 2 == 1) f.colors.primary else f.colors.tertiary, 4f, f.colors.tertiary)
            }
        }
        glow(c, x, y, 200f, f.colors.primary, 0.30f * seg(0.7f, 1.2f))
        if (chip > 1f) {
            path.rewind()
            path.addRoundRect(x - chip, y - chip, x + chip, y + chip, 34f, 34f, Path.Direction.CW)
            fill.tint(f.colors.container, 1f)
            c.drawPath(path, fill)
            c.save()
            c.clipPath(path)
            val level = chip * 2 * f.level / 100f * out(seg(0.8f, 1.8f))
            fill.tint(f.colors.primary, 0.30f)
            c.drawRect(x - chip, y + chip - level, x + chip, y + chip, fill)
            c.restore()
        }
        val a = seg(0.55f, 0.9f)
        percent(c, counted(f), x, y + 19, 56f, f.colors.onContainer, a, room = 132f)
        words(c, f, y - 122, a)
    }

    private fun number(c: Canvas, f: ChargingFrame) {
        val text = digits(f.level)
        val base = h * 0.615f
        face(700)
        type.textSize = 100f
        val size = min(min(360f, h * 0.46f), w * 0.88f / type.measureText(text) * 100)
        type.textSize = size
        type.getTextBounds(text, 0, text.length, bounds)
        val tall = bounds.height().toFloat()
        val left = (w - type.measureText(text)) / 2
        fun glyphs(color: Int, alpha: Float) {
            face(700)
            type.textSize = size
            type.tint(color, alpha)
            var x = left
            for (i in text.indices) {
                val k = spring(seg(i * 0.09f, i * 0.09f + 1.1f))
                c.drawText(text, i, i + 1, x, base + (1 - k) * 330, type)
                x += type.measureText(text, i, i + 1)
            }
        }
        glyphs(f.colors.primary, 0.30f * seg(0f, 0.25f))
        val full = if (f.level >= 100) seg(1.2f, 1.7f) else 0f
        val top = base - tall * f.level / 100f * out(seg(0.45f, 1.7f)) - 8 * full
        c.save()
        surface(0f, w, h) { x -> top + sin(x * 0.035f + t * 5) * 7 * (1 - full) }
        c.clipPath(path)
        glyphs(f.colors.primary, 1f)
        c.restore()
        words(c, f, base + 56, seg(0.5f, 0.9f))
        val s = spring(seg(0.5f, 1.3f))
        if (!f.compact && s > 0f) {
            boltPath(w / 2, base - tall - 58, 0.42f * s)
            fill.tint(f.colors.tertiary, 1f)
            line.tint(f.colors.tertiary, 1f)
            line.strokeWidth = 5f
            c.drawPath(path, line)
            c.drawPath(path, fill)
        }
    }

    private fun dots(c: Canvas, f: ChargingFrame) {
        val columns = ceil(w / GRID).toInt()
        val rows = ceil(h / GRID).toInt()
        val left = (w - (columns - 1) * GRID) / 2
        val text = f.level.toString()
        val wide = text.length * 4 - 1
        val firstColumn = (columns - wide) / 2
        val firstRow = (rows * 0.4f).roundToInt()
        val front = out(seg(0f, 1.5f)) * (h + 200)
        val empty = rows * (1 - f.level / 100f)
        val calmDown = 1 - seg(1.2f, 1.6f)
        for (y in 0 until rows) {
            for (x in 0 until columns) {
                val px = left + x * GRID
                val py = 12 + y * GRID
                val away = hypot(px - w / 2, py - h - 20)
                val wave = exp(-((away - front) / 62f).pow(2)) * calmDown
                val passed = away < front
                val digit = isDigitDot(text, x - firstColumn, y - firstRow)
                val near = x >= firstColumn - 1 && x <= firstColumn + wide && y >= firstRow - 1 && y <= firstRow + 7
                var alpha = 0.05f
                var r = 2f
                var color = f.colors.primary
                if (passed && y >= empty && !near) {
                    val shimmer = 0.5f + 0.5f * sin(t * (3 + f.speed) - y * 0.55f + x * 0.22f)
                    alpha = 0.34f + 0.30f * shimmer
                    r = 2.6f + shimmer * 1.2f
                }
                if (passed && digit) {
                    alpha = 1f
                    r = 6.6f
                }
                if (wave > 0.04f) {
                    alpha = max(alpha, wave)
                    r = max(r, 2 + wave * 5.2f)
                    if (!digit) color = f.colors.tertiary
                }
                fill.tint(color, alpha * seg(0f, 0.2f))
                c.drawCircle(px, py, r, fill)
            }
        }
        if (f.compact) return
        val a = seg(0.8f, 1.1f)
        val top = 12 + (firstRow + 6) * GRID + 32
        // Grows as soon as there is more to say
        val known = known(f)
        val half = min(w / 2 - 12, lerp(width(f.status), max(width(f.speedText), width(f.detail)), known) / 2 + 24)
        fill.tint(GROUND, 0.78f * a)
        c.drawRoundRect(w / 2 - half, top, w / 2 + half, top + 62, 31f, 31f, fill)
        words(c, f, top + if (f.detail == null) 37f else lerp(37f, 26f, known), a)
    }

    // Charging on

    private fun calmRipple(c: Canvas, f: ChargingFrame) {
        glow(c, w / 2, h + 20, 250f, f.colors.primary, 0.34f)
        for (i in 0 until 3) {
            val k = fraction(t * 0.16f + i / 3f)
            line.strokeWidth = lerp(16f, 3f, k)
            line.tint(if (i % 2 == 1) f.colors.tertiary else f.colors.primary, sin(k * TAU / 2) * 0.42f)
            polar(w / 2, h + 20, 0f) { a -> lerp(60f, 420f, k) * (1 + 0.014f * sin(a * 14 + t)) }
            c.drawPath(path, line)
        }
    }

    private fun calmBolt(c: Canvas, f: ChargingFrame, y: Float, alpha: Float) {
        if (alpha <= 0f) return
        val x = w / 2
        glow(c, x, y, 110f, f.colors.primary, (0.22f + 0.10f * sin(t * 1.6f)) * alpha)
        fill.tint(f.colors.container, alpha)
        polar(x, y, t * 0.16f) { a -> 44 * (1 + 0.075f * cos(a * 9)) }
        c.drawPath(path, fill)
        boltPath(x, y, 0.52f)
        fill.tint(f.colors.primary, 0.3f * alpha)
        c.drawPath(path, fill)
        c.save()
        c.clipPath(path)
        fill.tint(f.colors.primary, alpha)
        c.drawRect(x - 50, y + 27 - 54 * f.level / 100f, x + 50, y + 31, fill)
        c.restore()
    }

    private fun calmEdge(c: Canvas, f: ChargingFrame, corner: Float) {
        val breathe = lerp(0.5f, 1f, 0.55f + 0.45f * sin(t * 1.5f))
        for (side in edgesOf(corner)) {
            segment(side, 0f, side.length * f.level / 100f)
            for (i in CALM_WIDTHS.indices) {
                line.strokeWidth = CALM_WIDTHS[i]
                line.tint(f.colors.primary, CALM_ALPHAS[i] * breathe)
                c.drawPath(piece, line)
            }
        }
    }

    private fun calmLiquid(c: Canvas, f: ChargingFrame) {
        val top = h * (1 - f.level / 100f)
        fill.tint(f.colors.tertiary, 0.20f)
        waves(top - 8, 9f, t * 0.9f + 2)
        c.drawPath(path, fill)
        waves(top, 9f, t * 1.15f)
        c.drawPath(path, liquidPaint(faded(f.colors.primary, 0.42f), faded(f.colors.deep, 0.30f), top))
    }

    private fun calmOrbit(c: Canvas, f: ChargingFrame, y: Float, alpha: Float) {
        if (alpha <= 0f) return
        val x = w / 2
        ring(c, f, x, y, 40f, max(0.01f, f.level / 100f), 6f, 11, 2.4f, 2f, 0.18f, alpha)
        percent(c, f.level, x, y + 8, 22f, Color.WHITE, alpha)
        fill.tint(f.colors.tertiary, alpha)
        c.drawCircle(x + cos(t * 0.9f) * 55, y + sin(t * 0.9f) * 55, 3.5f, fill)
    }

    private fun calmBloom(c: Canvas, f: ChargingFrame, y: Float, alpha: Float) {
        if (alpha <= 0f) return
        val x = w / 2
        val k = 0.5f + 0.5f * sin(t * 0.7f)
        fun form(r: Float, rotation: Float) =
            polar(x, y, rotation) { a ->
                r * (1 + lerp(0.12f, 0f, k) * cos(a * 4) + lerp(0f, 0.085f, k) * cos(a * 8))
            }
        fill.tint(f.colors.tertiary, 0.30f * alpha)
        form(60f, -t * 0.15f)
        c.drawPath(path, fill)
        fill.tint(f.colors.primary, alpha)
        form(45f, t * 0.2f)
        c.drawPath(path, fill)
        percent(c, f.level, x, y + 10, 28f, f.colors.onPrimary, alpha, room = 72f)
    }

    private fun calmParticles(c: Canvas, f: ChargingFrame) {
        glow(c, w / 2, h + 20, 150f, f.colors.primary, 0.35f)
        for (i in 0 until 34) {
            val k = fraction(rand(i) + t * (0.05f + rand(i + 4) * 0.05f))
            val x = w / 2 + (rand(i + 8) - 0.5f) * 300 * k.pow(0.7f) + sin(t + i) * 5
            fill.tint(if (i % 3 != 0) f.colors.primary else f.colors.tertiary, sin(k * TAU / 2) * 0.9f)
            c.drawCircle(x, lerp(h + 10, h * 0.6f, k), 1.5f + rand(i + 2) * 2.4f, fill)
        }
    }

    private fun calmCurrent(c: Canvas, f: ChargingFrame) {
        calmWires().forEachIndexed { i, wire ->
            segment(wire, 0f, wire.length)
            line.strokeWidth = 3f
            line.tint(f.colors.primary, 0.36f)
            c.drawPath(piece, line)
            val color = if (i % 2 == 1) f.colors.tertiary else f.colors.primary
            pulse(c, wire, fraction(t * 0.17f + rand(i + 3)), 22f, color, 4f, null)
            if (wire.getPosTan(wire.length, end, null)) {
                fill.tint(f.colors.primary, 0.8f)
                c.drawCircle(end[0], end[1], 4f, fill)
            }
        }
    }

    private fun calmNumber(c: Canvas, f: ChargingFrame, y: Float, alpha: Float) {
        if (alpha <= 0f) return
        val text = percentText(f.level)
        val base = y + 27
        face(700)
        type.textSize = 74f
        type.textSize = min(74f, 74f * (w - 48) / type.measureText(text))
        val left = (w - type.measureText(text)) / 2
        type.tint(f.colors.primary, 0.34f * alpha)
        c.drawText(text, left, base, type)
        val top = base - 54 * f.level / 100f
        c.save()
        surface(0f, w, h) { x -> top + sin(x * 0.08f + t * 1.6f) * 2.2f }
        c.clipPath(path)
        type.tint(f.colors.primary, alpha)
        c.drawText(text, left, base, type)
        c.restore()
    }

    private fun calmDots(c: Canvas, f: ChargingFrame) {
        val columns = ceil(w / GRID).toInt()
        val rows = ceil(h / GRID).toInt()
        val left = (w - (columns - 1) * GRID) / 2
        val from = floor(rows * (1 - f.level / 100f)).toInt()
        for (y in from until rows) {
            val depth = 0.35f + 0.65f * (y - from + 1) / (rows - from)
            for (x in 0 until columns) {
                val s = 0.5f + 0.5f * sin(t * 1.1f - y * 0.5f + x * 0.25f)
                fill.tint(f.colors.primary, (0.10f + 0.40f * s) * depth)
                c.drawCircle(left + x * GRID, 12 + y * GRID, 1.8f + s * 1.3f, fill)
            }
        }
    }

    // Parts

    /** The wavy ring of Material 3 Expressive with [part] of it lit, and a gap to the rest. */
    private fun ring(
        c: Canvas,
        f: ChargingFrame,
        x: Float,
        y: Float,
        r: Float,
        part: Float,
        width: Float,
        lobes: Int,
        depth: Float,
        pace: Float,
        space: Float,
        alpha: Float = 1f,
    ) {
        val done = clamp(part) * TAU
        val gap = if (done > 0.01f && done < TAU - 0.3f) space else 0f
        line.strokeWidth = width
        val rest = TAU - done - gap * 2
        if (rest > 0.02f) {
            line.tint(f.colors.primary, 0.24f * alpha)
            c.drawArc(x - r, y - r, x + r, y + r, degrees(done + gap) - 90, degrees(rest), false, line)
        }
        if (done <= 0.02f) return
        path.rewind()
        val steps = max(2, (done / 0.04f).toInt())
        for (i in 0..steps) {
            val a = done * i / steps
            val far = r + sin(a * lobes - t * pace) * depth
            val px = x + cos(a - TAU / 4) * far
            val py = y + sin(a - TAU / 4) * far
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        line.tint(f.colors.primary, alpha)
        c.drawPath(path, line)
    }

    /** A bright piece of [wire] at [k] of the way, with a halo. */
    private fun pulse(c: Canvas, wire: PathMeasure, k: Float, long: Float, color: Int, width: Float, halo: Int?) {
        val at = k * (wire.length + long) - long
        segment(wire, max(0f, at), min(wire.length, at + long))
        if (halo != null) {
            line.strokeWidth = width + 5
            line.tint(halo, 0.25f)
            c.drawPath(piece, line)
        }
        line.strokeWidth = width
        line.tint(color, 1f)
        c.drawPath(piece, line)
    }

    private fun curtain(c: Canvas, colors: ChargingColors, height: Float, strength: Float, time: Float) {
        if (height < 1f) return
        aurora.setFloatUniform("size", w, h)
        aurora.setFloatUniform("time", time)
        aurora.setFloatUniform("height", height)
        aurora.setFloatUniform("strength", strength)
        aurora.setColorUniform("primary", colors.primary)
        aurora.setColorUniform("secondary", colors.secondary)
        aurora.setColorUniform("tertiary", colors.tertiary)
        shade.alpha = 255
        shade.shader = aurora
        c.drawRect(0f, 0f, w, h, shade)
        shade.shader = null
    }

    /** A soft spot of light, or of shade. */
    private fun glow(c: Canvas, x: Float, y: Float, r: Float, color: Int, alpha: Float, squash: Float = 1f) {
        if (r < 1f || alpha <= 0f) return
        shade.shader =
            glows.getOrPut(color) {
                RadialGradient(
                    0f,
                    0f,
                    1f,
                    intArrayOf(faded(color, 1f), faded(color, 0.35f), faded(color, 0f)),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
        shade.alpha = (clamp(alpha) * 255).roundToInt()
        c.save()
        c.translate(x, y)
        c.scale(r, r * squash)
        c.drawRect(-1f, -1f, 1f, 1f, shade)
        c.restore()
        shade.shader = null
    }

    private fun liquidPaint(top: Int, bottom: Int, from: Float): Paint {
        val key = (top.toLong() shl 32) or (bottom.toLong() and 0xFFFFFFFFL)
        val shader =
            liquid?.takeIf { liquidKey == key }
                ?: LinearGradient(0f, 0f, 0f, 1f, top, bottom, Shader.TileMode.CLAMP).also {
                    liquid = it
                    liquidKey = key
                }
        matrix.setScale(1f, max(1f, h - from))
        matrix.postTranslate(0f, from)
        shader.setLocalMatrix(matrix)
        return shade.apply {
            alpha = 255
            this.shader = shader
        }
    }

    /** Fills [path] with a closed shape around a point, [radius] away at each angle. */
    private inline fun polar(x: Float, y: Float, rotation: Float, radius: (Float) -> Float) {
        path.rewind()
        for (i in 0 until POINTS) {
            val a = i * TAU / POINTS
            val r = radius(a)
            val px = x + cos(a + rotation) * r
            val py = y + sin(a + rotation) * r
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    /** Fills [path] with everything between a line and [bottom]. */
    private inline fun surface(from: Float, to: Float, bottom: Float, height: (Float) -> Float) {
        path.rewind()
        path.moveTo(from, bottom)
        var x = from
        while (x < to) {
            path.lineTo(x, height(x))
            x += 6
        }
        path.lineTo(to, height(to))
        path.lineTo(to, bottom)
        path.close()
    }

    private fun waves(top: Float, swing: Float, phase: Float) =
        surface(0f, w, h + 1) { x ->
            top + sin(x * 0.017f + phase) * swing + sin(x * 0.031f - phase * 1.3f) * swing * 0.4f
        }

    private fun boltPath(x: Float, y: Float, s: Float) {
        path.rewind()
        for (i in BOLT.indices step 2) {
            val px = x + BOLT[i] * s
            val py = y + BOLT[i + 1] * s
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
    }

    private fun segment(measure: PathMeasure, from: Float, to: Float) {
        piece.rewind()
        if (to > from) measure.getSegment(from, to, piece, true)
    }

    /** The edge of the screen from the middle below to the middle above, on both sides. */
    private fun edgesOf(corner: Float): List<PathMeasure> {
        val r = corner.coerceIn(4f, min(w, h) / 2 - EDGE)
        val key = ((w * 31 + h) * 31 + r).toBits()
        if (edges.isEmpty() || edgeKey != key) {
            edgeKey = key
            edges =
                listOf(-1f, 1f).map { side ->
                    val x = w / 2 + side * (w / 2 - EDGE)
                    val bend = 0.5523f * r
                    val p = Path()
                    p.moveTo(w / 2, h - EDGE)
                    p.lineTo(x - side * r, h - EDGE)
                    p.cubicTo(x - side * (r - bend), h - EDGE, x, h - EDGE - r + bend, x, h - EDGE - r)
                    p.lineTo(x, EDGE + r)
                    p.cubicTo(x, EDGE + r - bend, x - side * (r - bend), EDGE, x - side * r, EDGE)
                    p.lineTo(w / 2, EDGE)
                    PathMeasure(p, false)
                }
        }
        return edges
    }

    /** From the port up to the battery in the middle, at [y]. */
    private fun wiresTo(y: Float): List<PathMeasure> {
        val key = (w * 31 + h).toBits()
        if (wires.isEmpty() || wireKey != key) {
            wireKey = key
            wires =
                (-4..4).map { i ->
                    val from = w / 2 + i * 9
                    val to = w / 2 + i * if (abs(i) > 2) 36 else 22
                    val bend = h - 55 - abs(i) * 24
                    val p = Path()
                    p.moveTo(from, h + 20)
                    p.lineTo(from, bend)
                    p.lineTo(to, bend - abs(to - from))
                    if (abs(i) <= 2) {
                        p.lineTo(to, y + 74)
                    } else {
                        val enter = y + if (abs(i) == 3) 38 else -26
                        p.lineTo(to, enter)
                        p.lineTo(w / 2 + sign(i.toFloat()) * 74, enter)
                    }
                    PathMeasure(p, false)
                }
        }
        return wires
    }

    private var calmWires: List<PathMeasure> = emptyList()
    private var calmWireKey = 0
    private val end = FloatArray(2)

    private fun calmWires(): List<PathMeasure> {
        val key = (w * 31 + h).toBits()
        if (calmWires.isEmpty() || calmWireKey != key) {
            calmWireKey = key
            calmWires =
                (-5..5).map { i ->
                    val from = w / 2 + i * 8
                    val to = w / 2 + i * 34
                    val bend = h - 8 - abs(i) * 4
                    val up = bend - abs(to - from)
                    val p = Path()
                    p.moveTo(from, h)
                    p.lineTo(from, bend)
                    p.lineTo(to, up)
                    p.lineTo(to, min(h - 180 + rand(i + 9) * 44, up))
                    PathMeasure(p, false)
                }
        }
        return calmWires
    }

    // Words and numbers

    /** The number counts up to the level. */
    private fun counted(f: ChargingFrame): Int = (f.level * out(seg(0.1f, 1.1f))).roundToInt()

    private fun face(weight: Int) {
        type.typeface = faces.getOrPut(weight) { Typeface.create(Typeface.DEFAULT, weight, false) }
    }

    private fun percentText(level: Int): String {
        val now = Locale.getDefault()
        if (now != locale) {
            locale = now
            percents.clear()
        }
        return percents.getOrPut(level) { NumberFormat.getPercentInstance(now).format(level / 100.0) }
    }

    private fun digits(level: Int): String = percentText(level).filter { it.isDigit() }

    /** The level as the language writes it, the sign at half the size, no wider than [room]. */
    private fun percent(
        c: Canvas,
        level: Int,
        x: Float,
        y: Float,
        size: Float,
        color: Int,
        alpha: Float,
        room: Float = w - 48,
    ) {
        if (alpha <= 0f) return
        val text = percentText(level)
        val first = text.indexOfFirst { it.isDigit() }
        val last = text.indexOfLast { it.isDigit() } + 1
        if (first < 0) return
        face(600)
        type.textSize = size
        val number = type.measureText(text, first, last)
        type.textSize = size / 2
        val before = type.measureText(text, 0, first)
        val after = type.measureText(text, last, text.length)
        val space = size * 0.05f
        val total = before + number + after + space
        val shrink = min(1f, room / total)
        type.tint(color, alpha)
        c.save()
        c.translate(x, y)
        c.scale(shrink, shrink)
        if (first > 0) c.drawText(text, 0, first, -total / 2, 0f, type)
        val numberX = -total / 2 + before + if (first > 0) space else 0f
        if (last < text.length) {
            c.drawText(text, last, text.length, numberX + number + if (first > 0) 0f else space, 0f, type)
        }
        type.textSize = size
        c.drawText(text, first, last, numberX, 0f, type)
        c.restore()
    }

    private fun words(c: Canvas, f: ChargingFrame, y: Float, alpha: Float, color: Int = Color.WHITE) {
        if (f.compact || alpha <= 0f) return
        val known = known(f)
        val speed = f.speedText
        if (speed == null || speed == f.status) {
            word(c, f.status, y, 16f, 500, color, alpha)
        } else {
            word(c, f.status, y, 16f, 500, color, alpha * (1 - known))
            word(c, speed, y, 16f, 500, color, alpha * known)
        }
        f.detail?.let { word(c, it, y + 23, 14f, 400, color, alpha * known * 0.85f) }
    }

    private fun word(c: Canvas, text: String, y: Float, size: Float, weight: Int, color: Int, alpha: Float) {
        if (alpha <= 0f || text.isEmpty()) return
        face(weight)
        type.textSize = size
        val wide = type.measureText(text)
        if (wide > w - 40) type.textSize = size * (w - 40) / wide
        type.tint(color, alpha)
        c.drawText(text, (w - type.measureText(text)) / 2, y, type)
    }

    /** How far the words have changed from what was known at first to what is known now. */
    private fun known(f: ChargingFrame): Float =
        if (f.speedText == null && f.detail == null) 0f else clamp((t - f.knownAt) / 0.25f)

    private fun width(text: String?): Float {
        if (text == null) return 0f
        face(500)
        type.textSize = 16f
        return type.measureText(text)
    }

    // Motion

    private fun seg(from: Float, to: Float): Float = clamp((t - from) / (to - from))

    private class Form(val lobes: Int, val depth: Float)

    companion object {
        /** How long [drawPlug] lasts, in seconds. */
        const val DURATION = 3.4f

        /** The last part of it, in which it goes away. */
        const val FADE = 0.5f

        private const val TAU = (PI * 2).toFloat()
        private const val POINTS = 144
        private const val GRID = 18f
        private const val EDGE = 3f
        private const val GROUND = 0xFF100C0F.toInt()

        private val BOTH = booleanArrayOf(false, true)
        private val BOLT = floatArrayOf(8f, -50f, -30f, 8f, -4f, 8f, -10f, 50f, 30f, -12f, 4f, -12f)
        private val FORMS = listOf(Form(4, 0.13f), Form(8, 0.085f), Form(6, 0.10f), Form(12, 0.055f), Form(5, 0.12f))
        private val GLOW_WIDTHS = floatArrayOf(84f, 72f, 61f, 51f, 42f, 34f, 27f, 20f, 14f)
        private val GLOW_ALPHAS = floatArrayOf(.025f, .03f, .035f, .04f, .05f, .06f, .07f, .09f, .14f)
        private val CALM_WIDTHS = floatArrayOf(46f, 36f, 27f, 19f, 12f, 5f)
        private val CALM_ALPHAS = floatArrayOf(.035f, .045f, .06f, .08f, .12f, .85f)

        /** Digits of 3 by 7 dots, a row in each place, the left dot in the highest bit. */
        private val DIGITS =
            arrayOf(
                intArrayOf(7, 5, 5, 5, 5, 5, 7),
                intArrayOf(2, 6, 2, 2, 2, 2, 7),
                intArrayOf(7, 1, 1, 7, 4, 4, 7),
                intArrayOf(7, 1, 1, 7, 1, 1, 7),
                intArrayOf(5, 5, 5, 7, 1, 1, 1),
                intArrayOf(7, 4, 4, 7, 1, 1, 7),
                intArrayOf(7, 4, 4, 7, 5, 5, 7),
                intArrayOf(7, 1, 1, 2, 2, 2, 2),
                intArrayOf(7, 5, 5, 7, 5, 5, 7),
                intArrayOf(7, 5, 5, 7, 1, 1, 7),
            )

        private fun isDigitDot(text: String, x: Int, y: Int): Boolean {
            if (x < 0 || y !in 0..6 || x % 4 == 3) return false
            val digit = text.getOrNull(x / 4) ?: return false
            return DIGITS[digit - '0'][y] and (4 shr x % 4) != 0
        }

        private fun clamp(v: Float): Float = v.coerceIn(0f, 1f)

        private fun lerp(a: Float, b: Float, k: Float): Float = a + (b - a) * k

        private fun out(k: Float): Float = 1 - (1 - k).pow(3)

        private fun inOut(k: Float): Float = if (k < 0.5f) 4 * k * k * k else 1 - (-2 * k + 2).pow(3) / 2

        /** Arrives, goes a little too far and comes back. */
        private fun spring(k: Float): Float = if (k <= 0f) 0f else 1 - exp(-6 * k) * cos(9 * k)

        private fun fraction(v: Float): Float = v - floor(v)

        private fun degrees(radians: Float): Float = radians * 360 / TAU

        /** A number that looks random but is the same in every frame. */
        private fun rand(i: Int): Float {
            val v = sin(i * 127.1 + 11.7) * 43758.5453
            return (v - floor(v)).toFloat()
        }

        private fun faded(color: Int, alpha: Float): Int =
            (color and 0xFFFFFF) or ((clamp(alpha) * 255).roundToInt() shl 24)

        private fun Paint.tint(color: Int, alpha: Float) {
            this.color = faded(color, alpha)
        }

        /** Curtains of light that hang above the lower edge. */
        private const val AURORA =
            """
            uniform float2 size;
            uniform float time;
            uniform float height;
            uniform float strength;
            layout(color) uniform half4 primary;
            layout(color) uniform half4 secondary;
            layout(color) uniform half4 tertiary;

            half4 band(float2 p, half3 color, float part, float phase, float pace) {
                float wobble = min(1.0, height / 420.0);
                float top = size.y - height * part
                    + (sin(p.x * 0.012 + phase + time * pace) * 52.0
                    + sin(p.x * 0.027 - time * 1.7 + phase) * 22.0) * wobble;
                float k = (p.y - top) / max(1.0, size.y - top);
                if (k <= 0.0) return half4(0.0);
                float ray = 0.55 + 0.45 * sin(p.x * 0.085 + phase * 3.0 + time * 2.2)
                    * sin(p.x * 0.021 - time + phase);
                float a = k < 0.25
                    ? mix(0.0, 0.42 * ray, k / 0.25)
                    : mix(0.42 * ray, 0.12, (k - 0.25) / 0.75);
                a *= strength;
                return half4(color * half(a), half(a));
            }

            half4 main(float2 p) {
                half4 sum = band(p, tertiary.rgb, 1.0, 0.0, 1.1)
                    + band(p, primary.rgb, 0.82, 1.9, 1.35)
                    + band(p, secondary.rgb, 0.66, 3.7, 1.6)
                    + band(p, primary.rgb, 0.46, 5.1, 1.85);
                return clamp(sum, 0.0, 1.0);
            }
            """
    }
}
