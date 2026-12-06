/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.expressive

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import androidx.annotation.ColorInt

/** Position of a preference row inside a connected visual group. */
enum class GroupPosition {
    SINGLE,
    FIRST,
    MIDDLE,
    LAST,
}

/**
 * Creates a Material 3 Expressive connected-group item background for RecyclerView/Preference rows:
 * - Outer corners: 28 dp (top of FIRST, bottom of LAST, all of SINGLE)
 * - Inner corners: 8 dp
 * - Gap between adjacent rows: 2 dp (1 dp top/bottom inset)
 */
object ConnectedRowDrawable {
    fun create(
        context: Context,
        position: GroupPosition,
        @ColorInt surfaceColor: Int,
        horizontalInsetDp: Float = 16f,
        outerRadiusDp: Float = 28f,
        innerRadiusDp: Float = 8f,
        gapDp: Float = 2f,
        contentPaddingHorizontalDp: Float = 0f,
        contentPaddingVerticalDp: Float = 0f,
    ): Drawable {
        val density = context.resources.displayMetrics.density
        val outer = outerRadiusDp * density
        val inner = innerRadiusDp * density
        val hInset = (horizontalInsetDp * density).toInt()
        val halfGap = ((gapDp * 0.5f) * density).toInt().coerceAtLeast(1)

        val radii = when (position) {
            GroupPosition.SINGLE -> floatArrayOf(outer, outer, outer, outer, outer, outer, outer, outer)
            GroupPosition.FIRST -> floatArrayOf(outer, outer, outer, outer, inner, inner, inner, inner)
            GroupPosition.MIDDLE -> floatArrayOf(inner, inner, inner, inner, inner, inner, inner, inner)
            GroupPosition.LAST -> floatArrayOf(inner, inner, inner, inner, outer, outer, outer, outer)
        }

        val shape = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(surfaceColor)
            cornerRadii = radii
        }
        val mask = GradientDrawable().apply {
            this.shape = GradientDrawable.RECTANGLE
            setColor(0xFFFFFFFF.toInt())
            cornerRadii = radii
        }

        val rippleColor = resolveHighlightColor(context)
        val ripple = RippleDrawable(ColorStateList.valueOf(rippleColor), shape, mask)

        val topInset = if (position == GroupPosition.FIRST || position == GroupPosition.SINGLE) halfGap * 2 else halfGap
        val bottomInset = if (position == GroupPosition.LAST || position == GroupPosition.SINGLE) halfGap * 2 else halfGap
        val padH = (contentPaddingHorizontalDp * density).toInt()
        val padV = (contentPaddingVerticalDp * density).toInt()
        return if (padH > 0 || padV > 0) {
            PaddedInsetDrawable(ripple, hInset, topInset, hInset, bottomInset, padH, padV)
        } else {
            InsetDrawable(ripple, hInset, topInset, hInset, bottomInset)
        }
    }

    private class PaddedInsetDrawable(
        drawable: Drawable,
        insetLeft: Int,
        insetTop: Int,
        insetRight: Int,
        insetBottom: Int,
        private val padH: Int,
        private val padV: Int,
    ) : InsetDrawable(drawable, insetLeft, insetTop, insetRight, insetBottom) {
        override fun getPadding(padding: Rect): Boolean {
            padding.set(padH, padV, padH, padV)
            return padH != 0 || padV != 0
        }
    }

    @ColorInt
    private fun resolveHighlightColor(context: Context): Int {
        val tv = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.colorControlHighlight, tv, true)) {
            if (tv.resourceId != 0) context.getColor(tv.resourceId) else tv.data
        } else {
            0x1F000000
        }
    }
}
