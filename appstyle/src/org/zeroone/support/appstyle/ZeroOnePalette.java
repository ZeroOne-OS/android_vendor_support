/*
 * SPDX-FileCopyrightText: 2026 ZeroOne-OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.appstyle;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.util.Log;
import android.util.TypedValue;

/**
 * Shared color roles for the ZeroOne apps (Dialer, Contacts, Messaging, Gallery).
 *
 * <p>Every app's style engine reads its canvas, surfaces, accents and text colors from here, so
 * the apps cannot drift apart again. Colors come from the Monet system palette; the AMOLED
 * surfaces are used when the system Pure black theme is on.
 */
public final class ZeroOnePalette {
    private static final String TAG = "ZeroOnePalette";
    // Settings.ACTION_DARK_THEME_SETTINGS is not in the public SDK this library builds against;
    // the Settings app still handles the action.
    private static final String ACTION_DARK_THEME_SETTINGS =
            "android.settings.DARK_THEME_SETTINGS";

    private ZeroOnePalette() {}

    public static boolean isNight(Context context) {
        return (context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    /**
     * Whether Settings > Dark theme > Pure black is in effect. That setting enables the Lineage
     * black theme overlay, which turns system_neutral1_900 into #000000 for every app (night
     * only), so the overlay itself is the signal; no settings permission is needed.
     */
    public static boolean isPureBlack(Context context) {
        return isNight(context) && sys(context, android.R.color.system_neutral1_900) == Color.BLACK;
    }

    /** Opens Settings > Dark theme, where Pure black is switched. */
    public static void openPureBlackSettings(Context context) {
        try {
            context.startActivity(new Intent(ACTION_DARK_THEME_SETTINGS));
        } catch (ActivityNotFoundException e) {
            Log.w(TAG, "No dark theme settings screen", e);
        }
    }

    public static float dp(Context context, float dp) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, context.getResources().getDisplayMetrics());
    }

    public static int dpInt(Context context, float dp) {
        return Math.round(dp(context, dp));
    }

    // Accents

    public static int primary(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent1_200
                : android.R.color.system_accent1_600);
    }

    public static int onPrimary(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent1_800
                : android.R.color.system_neutral1_0);
    }

    public static int primaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent1_700
                : android.R.color.system_accent1_100);
    }

    public static int onPrimaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent1_100
                : android.R.color.system_accent1_900);
    }

    public static int secondaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent2_700
                : android.R.color.system_accent2_100);
    }

    public static int onSecondaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent2_100
                : android.R.color.system_accent2_900);
    }

    /** Tertiary is for variety (avatars, badges), not for primary actions. */
    public static int tertiaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent3_700
                : android.R.color.system_accent3_100);
    }

    public static int onTertiaryContainer(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_accent3_100
                : android.R.color.system_accent3_900);
    }

    // Surfaces

    public static int canvas(Context c) {
        if (isPureBlack(c)) return Color.BLACK;
        return sys(c, isNight(c) ? android.R.color.system_neutral1_900
                : android.R.color.system_neutral2_50);
    }

    public static int surfaceLow(Context c) {
        if (isPureBlack(c)) return 0xFF101116;
        return sys(c, isNight(c) ? android.R.color.system_neutral1_800
                : android.R.color.system_neutral1_0);
    }

    public static int surfaceMid(Context c) {
        if (isPureBlack(c)) return 0xFF181A22;
        return isNight(c)
                ? blend(sys(c, android.R.color.system_neutral1_800),
                        sys(c, android.R.color.system_neutral1_700), 0.48f)
                : sys(c, android.R.color.system_neutral2_100);
    }

    public static int surfaceHigh(Context c) {
        if (isPureBlack(c)) return 0xFF232631;
        return isNight(c)
                ? sys(c, android.R.color.system_neutral1_700)
                : blend(sys(c, android.R.color.system_neutral2_100),
                        sys(c, android.R.color.system_accent1_100), 0.22f);
    }

    // Text and lines

    public static int textPrimary(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_neutral1_50
                : android.R.color.system_neutral1_900);
    }

    public static int textSecondary(Context c) {
        return sys(c, isNight(c) ? android.R.color.system_neutral2_300
                : android.R.color.system_neutral2_600);
    }

    public static int outline(Context c) {
        return isNight(c) ? 0x18FFFFFF : 0x14121624;
    }

    public static int outlineStrong(Context c) {
        return isNight(c) ? 0x28FFFFFF : 0x24121624;
    }

    public static int ripple(Context c) {
        return withAlpha(primary(c), isNight(c) ? 44 : 34);
    }

    // Status

    public static int danger(Context c) {
        return isNight(c) ? 0xFFFF6B72 : 0xFFD92B3A;
    }

    public static int dangerContainer(Context c) {
        return isNight(c) ? 0x30FF5460 : 0x1FD92B3A;
    }

    public static int success(Context c) {
        return isNight(c) ? 0xFF56E39F : 0xFF0D8A53;
    }

    public static int onSuccess(Context c) {
        return isNight(c) ? 0xFF032615 : Color.WHITE;
    }

    public static int warn(Context c) {
        return isNight(c) ? 0xFFFFBE5C : 0xFFC77400;
    }

    public static int warnContainer(Context c) {
        return isNight(c) ? 0x2BFFBE5C : 0x24C77400;
    }

    // Helpers

    public static int blend(int base, int overlay, float ratio) {
        float inv = 1f - ratio;
        return Color.argb(
                Math.round(Color.alpha(base) * inv + Color.alpha(overlay) * ratio),
                Math.round(Color.red(base) * inv + Color.red(overlay) * ratio),
                Math.round(Color.green(base) * inv + Color.green(overlay) * ratio),
                Math.round(Color.blue(base) * inv + Color.blue(overlay) * ratio));
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    private static int sys(Context c, int resId) {
        return c.getColor(resId);
    }
}
