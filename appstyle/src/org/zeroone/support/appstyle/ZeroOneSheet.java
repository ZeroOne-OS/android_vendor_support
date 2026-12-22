/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.appstyle;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * A panel over the lower part of the screen, for a few actions or details.
 *
 * <p>It follows a finger that drags it down, and closes with that, with a tap beside it, or when
 * {@link #close()} is called, for which the owner handles the back button.
 */
public final class ZeroOneSheet extends FrameLayout {

    private static final PathInterpolator EASE = new PathInterpolator(0.2f, 0.8f, 0.2f, 1f);
    private static final float DISMISS_VELOCITY_DP = 700f;

    private final LinearLayout mPanel;
    private final LinearLayout mContent;
    private final ScrollView mScroll;
    private final int mTouchSlop;
    private Runnable mOnClosed;
    private VelocityTracker mVelocity;
    private float mDownX;
    private float mDownY;
    private boolean mOnPanel;
    private boolean mDragging;
    private boolean mClosing;

    public ZeroOneSheet(Context context) {
        super(context);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setClipToPadding(false);

        mPanel = new LinearLayout(context);
        mPanel.setOrientation(LinearLayout.VERTICAL);
        mPanel.setElevation(ZeroOnePalette.dp(context, 12f));
        float r = ZeroOnePalette.dp(context, 32f);
        GradientDrawable background = new GradientDrawable();
        background.setColor(ZeroOnePalette.surfaceLow(context));
        background.setCornerRadii(new float[] {r, r, r, r, 0f, 0f, 0f, 0f});
        mPanel.setBackground(background);
        mPanel.setClipToOutline(true);

        View handle = new View(context);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(ZeroOnePalette.dp(context, 2f));
        pill.setColor(ZeroOnePalette.withAlpha(ZeroOnePalette.textSecondary(context), 110));
        handle.setBackground(pill);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(
                ZeroOnePalette.dpInt(context, 40f), ZeroOnePalette.dpInt(context, 4f));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.topMargin = ZeroOnePalette.dpInt(context, 11f);
        handleParams.bottomMargin = ZeroOnePalette.dpInt(context, 11f);
        mPanel.addView(handle, handleParams);

        mContent = new LinearLayout(context);
        mContent.setOrientation(LinearLayout.VERTICAL);
        int side = ZeroOnePalette.dpInt(context, 16f);
        mContent.setPadding(side, 0, side, side);
        mScroll = new ScrollView(context);
        mScroll.setVerticalScrollBarEnabled(false);
        mScroll.addView(mContent, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mPanel.addView(mScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(mPanel, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        setOnApplyWindowInsetsListener((v, insets) -> {
            android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
            // The space above keeps the panel from covering everything on a short screen
            setPadding(bars.left, bars.top + ZeroOnePalette.dpInt(context, 48f), bars.right, 0);
            mPanel.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });
    }

    /** Where the owner puts what the sheet shows. */
    public LinearLayout content() {
        return mContent;
    }

    /** Adds a title above the content that follows. */
    public TextView addTitle(CharSequence text) {
        Context context = getContext();
        TextView title = new TextView(context);
        title.setText(text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        title.setTextColor(ZeroOnePalette.textPrimary(context));
        int pad = ZeroOnePalette.dpInt(context, 6f);
        title.setPadding(pad, 0, pad, ZeroOnePalette.dpInt(context, 12f));
        title.setAccessibilityHeading(true);
        mContent.addView(title);
        return title;
    }

    /** Puts the sheet over everything in {@code parent} and slides it in. */
    public void show(ViewGroup parent, Runnable onClosed) {
        mOnClosed = onClosed;
        parent.addView(this, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        requestApplyInsets();
        setBackgroundColor(0x00000000);
        mPanel.setVisibility(INVISIBLE);
        post(() -> {
            mPanel.setVisibility(VISIBLE);
            mPanel.setTranslationY(mPanel.getHeight());
            mPanel.animate().translationY(0f).setDuration(280).setInterpolator(EASE)
                    .setUpdateListener(a -> dim());
        });
    }

    public boolean isOpen() {
        return getParent() != null && !mClosing;
    }

    /** Slides the sheet out and removes it. */
    public void close() {
        if (mClosing || getParent() == null) return;
        mClosing = true;
        mPanel.animate().translationY(mPanel.getHeight()).setDuration(200).setInterpolator(EASE)
                .setUpdateListener(a -> dim())
                .withEndAction(() -> {
                    if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
                });
        if (mOnClosed != null) mOnClosed.run();
    }

    private void dim() {
        float open = 1f - mPanel.getTranslationY() / Math.max(1, mPanel.getHeight());
        int alpha = Math.round(0x73 * Math.max(0f, Math.min(1f, open)));
        setBackgroundColor(alpha << 24);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mDragging = false;
                mOnPanel = ev.getY() >= mPanel.getTop() + mPanel.getTranslationY();
                recycle();
                mVelocity = VelocityTracker.obtain();
                mVelocity.addMovement(ev);
                return !mOnPanel;
            case MotionEvent.ACTION_MOVE:
                return maybeStart(ev);
            default:
                return false;
        }
    }

    @SuppressLint("ClickableViewAccessibility") // Back closes it for everyone else
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (mDragging || maybeStart(ev)) {
                    if (mVelocity != null) mVelocity.addMovement(ev);
                    mPanel.setTranslationY(Math.max(0f, ev.getY() - mDownY - mTouchSlop));
                    dim();
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mDragging) {
                    float velocity = 0f;
                    if (mVelocity != null) {
                        mVelocity.computeCurrentVelocity(1000);
                        velocity = mVelocity.getYVelocity();
                    }
                    if (velocity > ZeroOnePalette.dp(getContext(), DISMISS_VELOCITY_DP)
                            || mPanel.getTranslationY() > mPanel.getHeight() * 0.3f) {
                        close();
                    } else {
                        settle();
                    }
                } else if (!mOnPanel) {
                    close();
                }
                recycle();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mDragging) settle();
                recycle();
                break;
            default:
                break;
        }
        return true;
    }

    private boolean maybeStart(MotionEvent ev) {
        float dy = ev.getY() - mDownY;
        // A list inside that isn't at its top scrolls first
        if (!mOnPanel || mDragging || mClosing || mScroll.canScrollVertically(-1)
                || dy <= mTouchSlop || dy < Math.abs(ev.getX() - mDownX) * 1.3f) {
            return false;
        }
        mPanel.animate().cancel();
        mDragging = true;
        return true;
    }

    private void settle() {
        mDragging = false;
        mPanel.animate().translationY(0f).setDuration(200).setInterpolator(EASE)
                .setUpdateListener(a -> dim());
    }

    private void recycle() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }
}
