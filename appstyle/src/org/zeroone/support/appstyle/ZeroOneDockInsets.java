/*
 * SPDX-FileCopyrightText: 2026 ZeroOne-OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.appstyle;

import android.view.View;

/**
 * Keeps a scrolling view's bottom padding equal to the part of it covered by a floating dock,
 * plus a small gap, instead of a fixed dp value.
 *
 * <p>The covered height follows the dock's real position, so it already includes the dock's
 * margins and the navigation bar / gesture inset under it, and it shrinks to the base padding
 * when the dock is hidden. Dock translation (hide-on-scroll animations) is ignored so the
 * padding does not change while scrolling.
 */
public final class ZeroOneDockInsets {
    private ZeroOneDockInsets() {}

    /**
     * @param scrollable the list or container; give it clipToPadding="false"
     * @param dock the floating dock drawn over it, or null (then nothing happens)
     * @param basePaddingPx bottom padding when the dock covers nothing
     * @param gapDp space left between the last item and the dock
     */
    public static void keepClearOfDock(View scrollable, View dock, int basePaddingPx, float gapDp) {
        if (scrollable == null || dock == null) return;
        final int gapPx = ZeroOnePalette.dpInt(scrollable.getContext(), gapDp);
        final int[] listPos = new int[2];
        final int[] dockPos = new int[2];

        final Runnable update = () -> {
            int clearance = basePaddingPx;
            if (dock.getVisibility() == View.VISIBLE && dock.getHeight() > 0
                    && dock.isAttachedToWindow() && scrollable.isAttachedToWindow()) {
                scrollable.getLocationInWindow(listPos);
                dock.getLocationInWindow(dockPos);
                int dockTop = dockPos[1] - Math.round(dock.getTranslationY());
                int covered = listPos[1] + scrollable.getHeight() - dockTop;
                if (covered > 0) clearance = Math.max(basePaddingPx, covered + gapPx);
            }
            if (scrollable.getPaddingBottom() != clearance) {
                scrollable.setPadding(scrollable.getPaddingLeft(), scrollable.getPaddingTop(),
                        scrollable.getPaddingRight(), clearance);
            }
        };
        // Post: padding changes request a layout and must not run inside the current pass.
        View.OnLayoutChangeListener listener =
                (v, l, t, r, b, ol, ot, or, ob) -> scrollable.post(update);
        dock.addOnLayoutChangeListener(listener);
        scrollable.addOnLayoutChangeListener(listener);
        scrollable.post(update);
    }
}
