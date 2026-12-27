/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.speed

import android.content.Context
import android.graphics.Color

/** The looks of the network speed indicator. The ids are stored, so they never change. */
enum class SpeedStyle(val id: Int) {
    STACK(0),
    LINE(1),
    TWO_WAY(2),
    CAPSULE(3),
    BARS(4),
    WAVE(5),
    DOTS(6),
    ARROWS(7);

    /** Shows one amount, so somebody has to say which. The others show both ways. */
    val countsOne: Boolean
        get() = this != TWO_WAY && this != DOTS && this != ARROWS

    val hasArrows: Boolean
        get() = this == TWO_WAY || this == ARROWS

    val hasNumbers: Boolean
        get() = this != DOTS && this != ARROWS

    /** Moves for a moment when the speed has changed. */
    val moves: Boolean
        get() = this == WAVE || this == ARROWS

    companion object {
        fun of(id: Int): SpeedStyle = entries.firstOrNull { it.id == id } ?: STACK
    }
}

enum class SpeedCount { TOTAL, DOWNLOAD, UPLOAD }

enum class SpeedArrow { ARROW, CHEVRON, DROP }

/** Where the indicator is: with the status icons at the end, or beside the clock at the start. */
enum class SpeedSide { END, START }

/** Bytes a second in both ways. */
data class SpeedSample(val down: Long, val up: Long) {
    fun of(count: SpeedCount): Long =
        when (count) {
            SpeedCount.TOTAL -> down + up
            SpeedCount.DOWNLOAD -> down
            SpeedCount.UPLOAD -> up
        }
}

/** The last samples, at most [HISTORY], the newest at the end. */
data class SpeedTraffic(val samples: List<SpeedSample>) {
    val now: SpeedSample
        get() = samples.lastOrNull() ?: NOTHING

    companion object {
        const val HISTORY = 7
        private val NOTHING = SpeedSample(0, 0)
    }
}

/** Everything one can choose about the indicator, as it is in Settings.Secure. */
data class SpeedLook(
    val style: SpeedStyle = SpeedStyle.STACK,
    val count: SpeedCount = SpeedCount.TOTAL,
    val arrow: SpeedArrow = SpeedArrow.ARROW,
    /** In the color of the theme instead of the one of the other icons. */
    val themed: Boolean = false,
    /** Bits instead of bytes. */
    val bits: Boolean = false,
    val bold: Boolean = true,
    /** Always as wide as the longest number, so the icons beside it stay where they are. */
    val steady: Boolean = true,
    /** Seconds from one number to the next. */
    val interval: Int = 1,
    /** Percent */
    val size: Int = 100,
    val side: SpeedSide = SpeedSide.END,
) {
    /** What decides whether there is anything to show. */
    fun shown(sample: SpeedSample): Long = sample.of(if (style.countsOne) count else SpeedCount.TOTAL)

    companion object {
        const val STYLE = "status_bar_network_speed_style"
        const val COUNT = "status_bar_network_speed_count"
        const val ARROW = "status_bar_network_speed_arrow"
        const val THEMED = "status_bar_network_speed_themed"
        const val BITS = "status_bar_network_speed_bits"
        const val BOLD = "status_bar_network_speed_bold"
        const val STEADY = "status_bar_network_speed_steady"
        const val INTERVAL = "status_bar_network_speed_interval"
        const val SIZE = "status_bar_network_speed_size"
        const val SIDE = "status_bar_network_speed_side"

        val KEYS = arrayOf(STYLE, COUNT, ARROW, THEMED, BITS, BOLD, STEADY, INTERVAL, SIZE, SIDE)

        const val MIN_SIZE = 80
        const val MAX_SIZE = 125
        const val MAX_INTERVAL = 3

        /** [get] reads a number under a name, or gives back the default it gets. */
        fun read(get: (String, Int) -> Int): SpeedLook =
            SpeedLook(
                style = SpeedStyle.of(get(STYLE, 0)),
                count = SpeedCount.entries.getOrElse(get(COUNT, 0)) { SpeedCount.TOTAL },
                arrow = SpeedArrow.entries.getOrElse(get(ARROW, 0)) { SpeedArrow.ARROW },
                themed = get(THEMED, 0) != 0,
                bits = get(BITS, 0) != 0,
                bold = get(BOLD, 1) != 0,
                steady = get(STEADY, 1) != 0,
                interval = get(INTERVAL, 1).coerceIn(1, MAX_INTERVAL),
                size = get(SIZE, 100).coerceIn(MIN_SIZE, MAX_SIZE),
                side = SpeedSide.entries.getOrElse(get(SIDE, 0)) { SpeedSide.END },
            )
    }
}

/** @property ink the text, @property accent what stands out, @property onAccent text on that. */
data class SpeedColors(val ink: Int, val accent: Int, val onAccent: Int) {
    companion object {
        private const val DARK = 0xFF111318.toInt()

        /** For a status bar whose icons are [ink] now, light or dark. */
        fun of(context: Context, ink: Int, themed: Boolean): SpeedColors {
            val overDark = Color.luminance(ink) > 0.5f
            if (!themed) return SpeedColors(ink, ink, if (overDark) DARK else Color.WHITE)
            return if (overDark) {
                SpeedColors(
                    ink,
                    context.getColor(android.R.color.system_accent1_200),
                    context.getColor(android.R.color.system_accent1_900),
                )
            } else {
                SpeedColors(ink, context.getColor(android.R.color.system_accent1_600), Color.WHITE)
            }
        }
    }
}
