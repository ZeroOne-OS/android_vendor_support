/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.support.appstyle;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * The bottom bar of the ZeroOne apps: an icon and a name for every page.
 *
 * <p>Tapping a page opens it. Swiping along the bar moves the selection with the finger, and opens
 * the page it is on when the finger is lifted. With large text, or in a narrow window, only the
 * icons are shown; the names are still read out.
 */
public final class ZeroOneDock extends LinearLayout {

    /** Opens the pages. */
    public interface Listener {
        void onPageSelected(int index);
    }

    /** Below this width for each page, in dp at normal text size, the names are left out. */
    private static final float NAME_WIDTH_DP = 62f;

    private final List<LinearLayout> mPages = new ArrayList<>();
    private final int mTouchSlop;
    private Listener mListener;
    private int mSelected;

    private VelocityTracker mVelocity;
    private float mDownX;
    private float mDownY;
    private boolean mSwiping;
    private int mSwipeTarget;

    public ZeroOneDock(Context context) {
        super(context);
        setOrientation(HORIZONTAL);
        int pad = ZeroOnePalette.dpInt(context, 5f);
        setPadding(pad, pad, pad, pad);
        setElevation(ZeroOnePalette.dp(context, 5f));
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        applyStyle();
    }

    public void setListener(Listener listener) {
        mListener = listener;
    }

    /** Adds a page after the ones added before. */
    public void addPage(int iconRes, CharSequence name) {
        Context context = getContext();
        int index = mPages.size();

        LinearLayout page = new LinearLayout(context);
        page.setOrientation(VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setFocusable(true);
        page.setClickable(true);
        page.setContentDescription(name);

        ImageView icon = new ImageView(context);
        icon.setImageResource(iconRes);
        icon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        int size = ZeroOnePalette.dpInt(context, 24f);
        page.addView(icon, new LayoutParams(size, size));

        TextView label = new TextView(context);
        label.setText(name);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        label.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        label.setSingleLine(true);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        page.addView(label, new LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        page.setOnClickListener(v -> open(index));
        mPages.add(page);
        addView(page, new LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        applyStyle();
    }

    /** Marks a page as the open one, without opening it. */
    public void setSelected(int index) {
        mSelected = index;
        show(index);
    }

    public int getSelected() {
        return mSelected;
    }

    /** Takes the colors again, after the theme or the wallpaper changed. */
    public void applyStyle() {
        Context context = getContext();
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(ZeroOnePalette.dp(context, 99f));
        background.setColor(ZeroOnePalette.surfaceHigh(context));
        background.setStroke(ZeroOnePalette.dpInt(context, 1f), ZeroOnePalette.outline(context));
        setBackground(background);
        show(mSelected);
    }

    private void open(int index) {
        mSelected = index;
        show(index);
        if (mListener != null) mListener.onPageSelected(index);
    }

    private void show(int index) {
        Context context = getContext();
        for (int i = 0; i < mPages.size(); i++) {
            LinearLayout page = mPages.get(i);
            boolean active = i == index;
            int color = active
                    ? ZeroOnePalette.onPrimaryContainer(context)
                    : ZeroOnePalette.textSecondary(context);
            page.setSelected(active);
            if (active) {
                GradientDrawable pill = new GradientDrawable();
                pill.setCornerRadius(ZeroOnePalette.dp(context, 99f));
                pill.setColor(ZeroOnePalette.primaryContainer(context));
                page.setBackground(pill);
            } else {
                page.setBackground(null);
            }
            ((ImageView) page.getChildAt(0)).setImageTintList(ColorStateList.valueOf(color));
            ((TextView) page.getChildAt(1)).setTextColor(color);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
        float scale = getResources().getConfiguration().fontScale;
        boolean names = mPages.isEmpty()
                || width / mPages.size()
                        >= ZeroOnePalette.dp(getContext(), NAME_WIDTH_DP) * scale;
        for (LinearLayout page : mPages) {
            page.getChildAt(1).setVisibility(names ? VISIBLE : GONE);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                mDownX = ev.getX();
                mDownY = ev.getY();
                mSwiping = false;
                mSwipeTarget = mSelected;
                recycle();
                mVelocity = VelocityTracker.obtain();
                track(ev);
                return false;
            case MotionEvent.ACTION_MOVE:
                return maybeStart(ev);
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                recycle();
                return false;
            default:
                return false;
        }
    }

    @SuppressLint("ClickableViewAccessibility") // The pages themselves are the buttons for this
    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (mSwiping || maybeStart(ev)) {
                    track(ev);
                    move(ev.getX() - mDownX, 0);
                }
                break;
            case MotionEvent.ACTION_UP:
                if (mSwiping) {
                    track(ev);
                    move(ev.getX() - mDownX, fling());
                    mSwiping = false;
                    if (mSwipeTarget != mSelected) open(mSwipeTarget);
                }
                recycle();
                break;
            case MotionEvent.ACTION_CANCEL:
                if (mSwiping) {
                    mSwiping = false;
                    show(mSelected);
                }
                recycle();
                break;
            default:
                break;
        }
        // Also between the pages, so that nothing behind the bar is touched
        return true;
    }

    private boolean maybeStart(MotionEvent ev) {
        track(ev);
        float dx = Math.abs(ev.getX() - mDownX);
        if (mPages.size() < 2 || dx <= mTouchSlop || dx < Math.abs(ev.getY() - mDownY)) {
            return false;
        }
        mSwiping = true;
        return true;
    }

    private void move(float dx, int fling) {
        View first = mPages.get(0);
        View second = mPages.get(1);
        // Negative in right-to-left layouts, where the next page is on the left
        float step = (second.getLeft() - first.getLeft()) * 0.7f;
        if (step == 0f) return;
        int steps = Math.round(dx / step);
        if (steps == 0) steps = step > 0 ? fling : -fling;
        int target = Math.max(0, Math.min(mPages.size() - 1, mSelected + steps));
        if (target != mSwipeTarget) {
            mSwipeTarget = target;
            show(target);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
    }

    private int fling() {
        if (mVelocity == null) return 0;
        mVelocity.computeCurrentVelocity(1000);
        float velocity = mVelocity.getXVelocity();
        return Math.abs(velocity) < ZeroOnePalette.dp(getContext(), 300f)
                ? 0 : (int) Math.signum(velocity);
    }

    private void track(MotionEvent ev) {
        if (mVelocity != null) mVelocity.addMovement(ev);
    }

    private void recycle() {
        if (mVelocity != null) {
            mVelocity.recycle();
            mVelocity = null;
        }
    }
}
