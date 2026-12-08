/*
 * SPDX-FileCopyrightText: 2026 ZeroOne-OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.appstyle;

import android.app.Activity;
import android.graphics.Insets;
import android.graphics.Rect;
import android.util.Log;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;

/**
 * Switches the tabs of a ZeroOne app with a horizontal swipe anywhere on the page.
 *
 * <p>Feed it every touch from {@link Activity#dispatchTouchEvent}:
 *
 * <pre>
 * public boolean dispatchTouchEvent(MotionEvent ev) {
 *     if (mTabSwipe.onDispatchTouchEvent(ev)) return true;
 *     return super.dispatchTouchEvent(ev);
 * }
 * </pre>
 *
 * <p>The page keeps receiving the touch until the gesture is clearly horizontal. Then the page
 * gets an ACTION_CANCEL (so no row is clicked or left pressed) and the rest of the gesture is
 * consumed here. A swipe does nothing, and the page gets the whole gesture, when it:
 *
 * <ul>
 *   <li>starts inside the system back-gesture zone at the left or right edge;
 *   <li>starts on a view that scrolls horizontally itself (filter chips, carousels);
 *   <li>uses more than one finger (pinch to zoom);
 *   <li>is held for the long-press timeout before moving (drag to reorder);
 *   <li>moves vertically first (list scrolling);
 *   <li>happens while {@link Callback#isSwipeEnabled()} is false (search, dialpad, selection).
 * </ul>
 */
public final class ZeroOneTabSwipe {
    private static final String TAG = "ZeroOneTabSwipe";

    /** Distance that switches the tab without a fling, in dp. */
    private static final float SWITCH_DISTANCE_DP = 72f;
    /** A horizontal move counts once it is this much larger than the vertical one. */
    private static final float HORIZONTAL_RATIO = 1.7f;

    /** Receives the swipes. */
    public interface Callback {
        /** Whether a swipe may switch tabs right now. */
        boolean isSwipeEnabled();

        /**
         * Moves to the next tab ({@code direction} = +1) or the previous one (-1), in reading
         * order (right-to-left layouts are already handled).
         *
         * @return whether the tab changed; false at the first or last tab
         */
        boolean onSwipe(int direction);
    }

    private final Activity mActivity;
    private final Callback mCallback;
    private final int mTouchSlop;
    private final int mMinFlingVelocity;
    private final int mSwitchDistancePx;
    private final long mLongPressTimeout;

    private boolean mTracking;
    private boolean mClaimed;
    private float mDownX;
    private float mDownY;
    private long mDownTime;
    private VelocityTracker mVelocityTracker;

    public ZeroOneTabSwipe(Activity activity, Callback callback) {
        if (activity == null || callback == null) {
            throw new IllegalArgumentException("activity and callback are required");
        }
        mActivity = activity;
        mCallback = callback;
        ViewConfiguration vc = ViewConfiguration.get(activity);
        mTouchSlop = vc.getScaledTouchSlop();
        mMinFlingVelocity = vc.getScaledMinimumFlingVelocity() * 4;
        mSwitchDistancePx = ZeroOnePalette.dpInt(activity, SWITCH_DISTANCE_DP);
        mLongPressTimeout = ViewConfiguration.getLongPressTimeout();
    }

    /**
     * @return true when the event belongs to a tab swipe and must not reach the page
     */
    public boolean onDispatchTouchEvent(MotionEvent ev) {
        if (ev == null) return false;
        try {
            return handle(ev);
        } catch (RuntimeException e) {
            // Never break the page's own touch handling because of the swipe.
            Log.w(TAG, "swipe handling failed, giving the touch back to the page", e);
            boolean wasClaimed = mClaimed;
            reset();
            return wasClaimed && ev.getActionMasked() != MotionEvent.ACTION_DOWN;
        }
    }

    private boolean handle(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                reset();
                if (canStartAt(ev)) {
                    mTracking = true;
                    mDownX = ev.getRawX();
                    mDownY = ev.getRawY();
                    mDownTime = ev.getEventTime();
                    mVelocityTracker = VelocityTracker.obtain();
                    mVelocityTracker.addMovement(ev);
                }
                return false;

            case MotionEvent.ACTION_POINTER_DOWN:
                if (mClaimed) return true;
                // Pinch or another multi-finger gesture: leave it to the page.
                reset();
                return false;

            case MotionEvent.ACTION_MOVE:
                if (!mTracking) return false;
                if (mVelocityTracker != null) mVelocityTracker.addMovement(ev);
                if (mClaimed) return true;
                return maybeClaim(ev);

            case MotionEvent.ACTION_UP:
                if (!mTracking) return false;
                if (mVelocityTracker != null) mVelocityTracker.addMovement(ev);
                if (mClaimed) {
                    finishSwipe(ev);
                    reset();
                    return true;
                }
                reset();
                return false;

            case MotionEvent.ACTION_CANCEL: {
                boolean wasClaimed = mClaimed;
                reset();
                return wasClaimed;
            }

            default:
                return mClaimed;
        }
    }

    private boolean canStartAt(MotionEvent ev) {
        if (ev.getPointerCount() != 1) return false;
        if (!mCallback.isSwipeEnabled()) return false;
        Window window = mActivity.getWindow();
        View decor = window != null ? window.getDecorView() : null;
        if (decor == null || !decor.isAttachedToWindow()) return false;

        float x = ev.getRawX();
        if (isInBackGestureZone(decor, x)) return false;

        int[] decorPos = new int[2];
        decor.getLocationOnScreen(decorPos);
        int localX = Math.round(x) - decorPos[0];
        int localY = Math.round(ev.getRawY()) - decorPos[1];
        return !hitsHorizontalScroller(decor, localX, localY);
    }

    private boolean maybeClaim(MotionEvent ev) {
        float dx = ev.getRawX() - mDownX;
        float dy = ev.getRawY() - mDownY;
        float adx = Math.abs(dx);
        float ady = Math.abs(dy);

        if (ady > mTouchSlop && ady >= adx) {
            // Vertical scroll: this gesture is the page's.
            reset();
            return false;
        }
        if (adx <= mTouchSlop * 2 || adx < ady * HORIZONTAL_RATIO) {
            return false;
        }
        if (ev.getEventTime() - mDownTime >= mLongPressTimeout) {
            // The page may already be dragging an item after a long press.
            reset();
            return false;
        }

        mClaimed = true;
        cancelPageTouch(ev);
        return true;
    }

    private void cancelPageTouch(MotionEvent ev) {
        Window window = mActivity.getWindow();
        if (window == null) return;
        MotionEvent cancel = MotionEvent.obtain(ev);
        try {
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            window.superDispatchTouchEvent(cancel);
        } finally {
            cancel.recycle();
        }
    }

    private void finishSwipe(MotionEvent ev) {
        float dx = ev.getRawX() - mDownX;
        float vx = 0f;
        if (mVelocityTracker != null) {
            mVelocityTracker.computeCurrentVelocity(1000);
            vx = mVelocityTracker.getXVelocity();
        }

        boolean farEnough = Math.abs(dx) >= mSwitchDistancePx;
        boolean flung = Math.abs(vx) >= mMinFlingVelocity && Math.signum(vx) == Math.signum(dx);
        if (!farEnough && !flung) {
            return;
        }

        // Finger moving left shows the next tab in left-to-right layouts.
        int direction = dx < 0 ? 1 : -1;
        if (isRtl()) {
            direction = -direction;
        }
        if (!mCallback.isSwipeEnabled()) {
            return;
        }
        boolean changed = mCallback.onSwipe(direction);
        if (changed) {
            View decor = mActivity.getWindow() != null ? mActivity.getWindow().getDecorView() : null;
            if (decor != null) {
                decor.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            }
        }
    }

    private boolean isRtl() {
        Window window = mActivity.getWindow();
        View decor = window != null ? window.getDecorView() : null;
        return decor != null && decor.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
    }

    private static boolean isInBackGestureZone(View decor, float rawX) {
        WindowInsets insets = decor.getRootWindowInsets();
        if (insets == null) return false;
        Insets gesture = insets.getSystemGestureInsets();
        int[] pos = new int[2];
        decor.getLocationOnScreen(pos);
        float localX = rawX - pos[0];
        if (gesture.left > 0 && localX < gesture.left) {
            return true;
        } else if (gesture.right > 0 && localX > decor.getWidth() - gesture.right) {
            return true;
        } else {
            return false;
        }
    }

    /** Whether the touch lands on a visible view that can scroll sideways by itself. */
    private static boolean hitsHorizontalScroller(View view, int x, int y) {
        if (view.getVisibility() != View.VISIBLE) return false;
        if (view.canScrollHorizontally(1) || view.canScrollHorizontally(-1)) {
            return true;
        }
        if (!(view instanceof ViewGroup)) return false;

        ViewGroup group = (ViewGroup) view;
        // x/y are in the group's own coordinates; children sit in its scrolled content.
        int contentX = x + group.getScrollX();
        int contentY = y + group.getScrollY();
        Rect bounds = new Rect();
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            View child = group.getChildAt(i);
            if (child == null || child.getVisibility() != View.VISIBLE) continue;
            child.getHitRect(bounds);
            if (!bounds.contains(contentX, contentY)) continue;
            int childX = contentX - child.getLeft();
            int childY = contentY - child.getTop();
            if (hitsHorizontalScroller(child, childX, childY)) {
                return true;
            }
        }
        return false;
    }

    private void reset() {
        mTracking = false;
        mClaimed = false;
        if (mVelocityTracker != null) {
            mVelocityTracker.recycle();
            mVelocityTracker = null;
        }
    }
}
