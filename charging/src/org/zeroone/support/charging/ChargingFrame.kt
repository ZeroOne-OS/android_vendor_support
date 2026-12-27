/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.charging

import android.content.Context

/** The charging animations. The ids are stored in [SETTING], so they never change. */
enum class ChargingStyle(val id: Int) {
    NONE(0),
    RIPPLE(1),
    BOLT(2),
    EDGE_GLOW(3),
    LIQUID(4),
    ORBIT(5),
    BLOOM(6),
    PARTICLES(7),
    AURORA(8),
    CURRENT(9),
    BIG_NUMBER(10),
    DOT_GRID(11);

    /** Whether the calm animation of this style shows the level itself, in a badge. */
    val hasBadge: Boolean
        get() = this == BOLT || this == ORBIT || this == BLOOM || this == BIG_NUMBER

    companion object {
        /** Settings.System */
        const val SETTING = "charging_animation_style"

        /** For those who have never chosen one. */
        val DEFAULT = RIPPLE

        fun of(id: Int): ChargingStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** The colors of the wallpaper, in the tones that stand out on a dark ground. */
class ChargingColors(
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
    /** A deeper primary, for the lower end of a gradient. */
    val deep: Int,
    val container: Int,
    /** For text on [primary]. */
    val onPrimary: Int,
    /** For text on [container]. */
    val onContainer: Int,
) {
    companion object {
        fun of(context: Context) =
            ChargingColors(
                primary = context.getColor(android.R.color.system_accent1_200),
                secondary = context.getColor(android.R.color.system_accent2_200),
                tertiary = context.getColor(android.R.color.system_accent3_200),
                deep = context.getColor(android.R.color.system_accent1_400),
                container = context.getColor(android.R.color.system_accent1_700),
                onPrimary = context.getColor(android.R.color.system_accent1_900),
                onContainer = context.getColor(android.R.color.system_accent1_100),
            )
    }
}

/** What one frame shows. The same object may be used again for the next one. */
class ChargingFrame(var style: ChargingStyle, var colors: ChargingColors) {
    /** Seconds since the animation began. */
    var time = 0f

    /** 0..100 */
    var level = 0

    /** 0 for any charger, 1 for a fast one, 2 for a very fast one: more moves, and faster. */
    var speed = 0

    /** "Charging", from the first moment. */
    var status = ""

    /** How fast, which the charger only agrees on after a while; null until then. */
    var speedText: String? = null

    /** How long it will take, null when nobody knows. */
    var detail: String? = null

    /** The [time] at which [speedText] and [detail] became known. */
    var knownAt = 0f

    /** Where the current comes in, as a part of the width and height of the screen. */
    var portX = 0.5f
    var portY = 1f

    /** The radius of the corners of the screen in pixels. */
    var cornerRadius = 0f

    /** Without the words, for a small picture. */
    var compact = false
}
