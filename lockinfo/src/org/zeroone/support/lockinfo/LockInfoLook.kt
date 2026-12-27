/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.lockinfo

import android.content.Context
import android.graphics.Color
import java.util.Locale
import kotlin.math.roundToInt

/** The looks of the info under the clock. The ids are stored, so they never change. */
enum class LockInfoStyle(val id: Int) {
    RINGS(0),
    BAR(1),
    TILES(2);

    companion object {
        fun of(id: Int): LockInfoStyle = entries.firstOrNull { it.id == id } ?: BAR
    }
}

/** What can be shown, in the order it is shown. The keys are stored, so they never change. */
enum class LockInfoItem(val key: String) {
    BATTERY("battery"),
    VOLUME("volume"),
    CPU("cpu"),
    GPU("gpu"),
    TEMPERATURE("temperature");

    /** Changes slowly enough for the always-on display, which is drawn once a minute. */
    val isCalm: Boolean
        get() = this == BATTERY || this == TEMPERATURE
}

/** Everything one can choose about the info, as it is in Settings.Secure. */
data class LockInfoLook(
    val enabled: Boolean = false,
    val style: LockInfoStyle = LockInfoStyle.BAR,
    val items: List<LockInfoItem> = DEFAULT_ITEMS,
    /** Battery and temperature on the always-on display too. */
    val alwaysOn: Boolean = false,
) {
    /** There is something to show on the lock screen. */
    val isShown: Boolean
        get() = enabled && items.isNotEmpty()

    /** What the always-on display shows of it. */
    val calmItems: List<LockInfoItem>
        get() = if (alwaysOn) items.filter { it.isCalm } else emptyList()

    companion object {
        const val ENABLED = "lock_screen_info"
        const val STYLE = "lock_screen_info_style"
        const val ITEMS = "lock_screen_info_items"
        const val ALWAYS_ON = "lock_screen_info_aod"

        val KEYS = arrayOf(ENABLED, STYLE, ITEMS, ALWAYS_ON)

        val DEFAULT_ITEMS =
            listOf(LockInfoItem.BATTERY, LockInfoItem.VOLUME, LockInfoItem.CPU, LockInfoItem.TEMPERATURE)

        /** [get] reads the text stored under a name, null when there is none. */
        fun read(get: (String) -> String?): LockInfoLook {
            val items = get(ITEMS)?.split(',')
            return LockInfoLook(
                enabled = get(ENABLED) == "1",
                style = LockInfoStyle.of(get(STYLE)?.toIntOrNull() ?: LockInfoStyle.BAR.id),
                items = if (items == null) DEFAULT_ITEMS else LockInfoItem.entries.filter { it.key in items },
                alwaysOn = get(ALWAYS_ON) == "1",
            )
        }

        fun write(items: Collection<LockInfoItem>): String =
            LockInfoItem.entries.filter { it in items }.joinToString(",") { it.key }
    }
}

/**
 * One value, ready to be drawn.
 *
 * @property part how full its ring or bar is, 0..1
 * @property isCharging the battery is being charged and gets a bolt
 */
data class LockInfoValue(
    val item: LockInfoItem,
    val number: String,
    val unit: String,
    val part: Float,
    val isCharging: Boolean = false,
) {
    /** The value in one piece. A percent sign stands right at its number. */
    val text: String
        get() = if (unit == PERCENT) number + unit else "$number $unit"

    companion object {
        private const val PERCENT = "%"
        private const val COLDEST = 20f
        private const val HOTTEST = 50f

        fun battery(percent: Int, isCharging: Boolean) =
            LockInfoValue(LockInfoItem.BATTERY, whole(percent), PERCENT, share(percent, 100), isCharging)

        fun volume(step: Int, steps: Int): LockInfoValue {
            val part = share(step, steps)
            return LockInfoValue(LockInfoItem.VOLUME, whole((part * 100).roundToInt()), PERCENT, part)
        }

        fun cpu(khz: Int, maxKhz: Int) =
            LockInfoValue(LockInfoItem.CPU, oneDigit(khz / 1_000_000f), "GHz", share(khz, maxKhz))

        fun gpu(mhz: Int, maxMhz: Int) =
            LockInfoValue(LockInfoItem.GPU, whole(mhz), "MHz", share(mhz, maxMhz))

        /** @param tenths tenths of a degree Celsius, as the battery reports them */
        fun temperature(tenths: Int, fahrenheit: Boolean): LockInfoValue {
            val celsius = tenths / 10f
            val shown = if (fahrenheit) celsius * 9f / 5f + 32f else celsius
            return LockInfoValue(
                item = LockInfoItem.TEMPERATURE,
                number = whole(shown.roundToInt()),
                unit = if (fahrenheit) "°F" else "°C",
                part = ((celsius - COLDEST) / (HOTTEST - COLDEST)).coerceIn(0f, 1f),
            )
        }

        private fun share(value: Int, of: Int): Float =
            if (of <= 0) 0f else (value.toFloat() / of).coerceIn(0f, 1f)

        private fun whole(value: Int): String = String.format(Locale.getDefault(), "%d", value)

        private fun oneDigit(value: Float): String = String.format(Locale.getDefault(), "%.1f", value)
    }
}

/** Whether temperatures are in Fahrenheit: chosen in the system's settings, or by the country. */
fun usesFahrenheit(locale: Locale): Boolean =
    when (locale.getUnicodeLocaleType("mu")) {
        "fahrenhe" -> true
        "celsius", "kelvin" -> false
        else -> locale.country in FAHRENHEIT_COUNTRIES
    }

private val FAHRENHEIT_COUNTRIES = setOf("US", "BS", "BZ", "KY", "LR", "PW")

/**
 * @property ink text and icons
 * @property glass the ground of rings, bar and small tiles, [edge] the line around it
 * @property track the part of a ring or bar that is not reached
 * @property accent the reached part, [battery] the same for the battery
 * @property tile the large battery tile, [onTile] what stands on it, [slash] the stroke through the zero
 */
data class LockInfoColors(
    val ink: Int,
    val glass: Int,
    val edge: Int,
    val track: Int,
    val accent: Int,
    val battery: Int,
    val tile: Int,
    val onTile: Int,
    val slash: Int,
) {
    companion object {
        /** @param darkInk the wallpaper is light, so what stands on it has to be dark */
        fun of(context: Context, darkInk: Boolean): LockInfoColors =
            if (darkInk) {
                LockInfoColors(
                    ink = 0xFF16171C.toInt(),
                    glass = 0x8CFFFFFF.toInt(),
                    edge = 0x1F000000,
                    track = 0x33000000,
                    accent = context.getColor(android.R.color.system_accent1_600),
                    battery = context.getColor(android.R.color.system_accent3_600),
                    tile = context.getColor(android.R.color.system_accent1_100),
                    onTile = context.getColor(android.R.color.system_accent1_900),
                    slash = context.getColor(android.R.color.system_accent1_500),
                )
            } else {
                LockInfoColors(
                    ink = Color.WHITE,
                    glass = 0x700E1022,
                    edge = 0x29FFFFFF,
                    track = 0x42FFFFFF,
                    accent = context.getColor(android.R.color.system_accent1_100),
                    battery = context.getColor(android.R.color.system_accent3_200),
                    tile = context.getColor(android.R.color.system_accent1_700),
                    onTile = context.getColor(android.R.color.system_accent1_50),
                    slash = context.getColor(android.R.color.system_accent1_200),
                )
            }

        /** On the black of the always-on display, where only the thin line of values is drawn. */
        val AlwaysOn: LockInfoColors =
            LockInfoColors(
                ink = 0xFFA9ADBB.toInt(),
                glass = Color.TRANSPARENT,
                edge = Color.TRANSPARENT,
                track = Color.TRANSPARENT,
                accent = 0xFFA9ADBB.toInt(),
                battery = 0xFFA9ADBB.toInt(),
                tile = Color.TRANSPARENT,
                onTile = 0xFFA9ADBB.toInt(),
                slash = 0xFFA9ADBB.toInt(),
            )
    }
}
