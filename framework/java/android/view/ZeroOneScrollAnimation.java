/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.view;

import android.annotation.Hide;
import android.content.ContentResolver;
import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.AnticipateInterpolator;
import android.view.animation.AnticipateOvershootInterpolator;
import android.view.animation.BounceInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.RotateAnimation;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;

/**
 * The animation of list entries that come into view while scrolling, picked in ZeroOne Hub.
 * Used by lists ({@link android.widget.AbsListView}) and by every RecyclerView.
 */
@Hide
public final class ZeroOneScrollAnimation {
    private static final long DURATION_MS = 360L;
    private static final long REFRESH_INTERVAL_MS = 1500L;

    private static int sMode;
    private static int sInterpolator;
    private static long sRefreshMs;

    // The state of every group that is no RecyclerView
    private static final ZeroOneScrollAnimation NOT_A_LIST = new ZeroOneScrollAnimation();

    private long mActiveUntilMs;

    private ZeroOneScrollAnimation() {
    }

    /** Reads the choice again at the next use. */
    public static void invalidate() {
        sRefreshMs = 0L;
    }

    /** Whether an animation is chosen. */
    public static boolean isEnabled(Context context) {
        final long now = SystemClock.uptimeMillis();
        if (sRefreshMs == 0L || now - sRefreshMs >= REFRESH_INTERVAL_MS) {
            sRefreshMs = now;
            try {
                final ContentResolver cr = context.getContentResolver();
                sMode = Settings.System.getInt(cr, Settings.System.LISTVIEW_ANIMATION, 0);
                sInterpolator = Settings.System.getInt(
                        cr, Settings.System.LISTVIEW_INTERPOLATOR, 0);
            } catch (Throwable ignored) {
                sMode = 0;
                sInterpolator = 0;
            }
        }
        return sMode > 0;
    }

    /** Animates an entry of a list of this width. Call {@link #isEnabled} first. */
    public static void start(View child, int width, int minHeight, boolean scrollingDown) {
        final int w = Math.max(width, 1);
        final int h = Math.max(child.getHeight(), minHeight);
        final float dir = scrollingDown ? 1f : -1f;
        final AnimationSet set = new AnimationSet(true);

        switch (sMode) {
            case 1: // Wave (Left)
                set.addAnimation(new TranslateAnimation(-w * 0.45f, 0f, 0f, 0f));
                set.addAnimation(new AlphaAnimation(0.25f, 1f));
                break;
            case 2: // Wave (Right)
                set.addAnimation(new TranslateAnimation(w * 0.45f, 0f, 0f, 0f));
                set.addAnimation(new AlphaAnimation(0.25f, 1f));
                break;
            case 3: // Scale
                set.addAnimation(new ScaleAnimation(
                        0.72f, 1f, 0.72f, 1f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f));
                set.addAnimation(new AlphaAnimation(0.2f, 1f));
                break;
            case 4: // Alpha
                set.addAnimation(new AlphaAnimation(0.0f, 1f));
                break;
            case 5: // Stack (Top)
                set.addAnimation(new TranslateAnimation(0f, 0f, -h * 1.15f, 0f));
                set.addAnimation(new AlphaAnimation(0.3f, 1f));
                break;
            case 6: // Stack (Bottom)
                set.addAnimation(new TranslateAnimation(0f, 0f, h * 1.15f, 0f));
                set.addAnimation(new AlphaAnimation(0.3f, 1f));
                break;
            case 7: // Unfold
                set.addAnimation(new ScaleAnimation(
                        1f, 1f, 0.25f, 1f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, scrollingDown ? 0f : 1f));
                set.addAnimation(new AlphaAnimation(0.2f, 1f));
                break;
            case 8: // Fold
                set.addAnimation(new ScaleAnimation(
                        0.45f, 1f, 1.15f, 1f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f));
                set.addAnimation(new AlphaAnimation(0.2f, 1f));
                break;
            case 9: // Translate (Left)
                set.addAnimation(new TranslateAnimation(-w, 0f, 0f, 0f));
                break;
            case 10: // Translate (Right)
                set.addAnimation(new TranslateAnimation(w, 0f, 0f, 0f));
                break;
            default: // 11: Rotate
                set.addAnimation(new RotateAnimation(
                        dir * 12f, 0f,
                        Animation.RELATIVE_TO_SELF, 0.5f,
                        Animation.RELATIVE_TO_SELF, 0.5f));
                set.addAnimation(new TranslateAnimation(0f, 0f, dir * h * 0.4f, 0f));
                set.addAnimation(new AlphaAnimation(0.3f, 1f));
                break;
        }

        set.setDuration(DURATION_MS);
        final Interpolator interp;
        switch (sInterpolator) {
            case 1: interp = new AccelerateInterpolator(); break;
            case 2: interp = new DecelerateInterpolator(); break;
            case 3: interp = new AccelerateDecelerateInterpolator(); break;
            case 4: interp = new AnticipateInterpolator(); break;
            case 5: interp = new OvershootInterpolator(); break;
            case 6: interp = new AnticipateOvershootInterpolator(); break;
            case 7: interp = new BounceInterpolator(); break;
            default: interp = new DecelerateInterpolator(1.5f); break;
        }
        set.setInterpolator(interp);
        child.clearAnimation();
        child.startAnimation(set);
    }

    private static boolean isRecyclerView(ViewGroup group) {
        if (group instanceof android.widget.AbsListView) return false;
        Class<?> cls = group.getClass();
        while (cls != null && cls != ViewGroup.class && cls != Object.class) {
            final String name = cls.getName();
            if (name != null && name.contains("RecyclerView")) {
                return true;
            }
            cls = cls.getSuperclass();
        }
        return false;
    }

    private static ZeroOneScrollAnimation keepActive(ZeroOneScrollAnimation state,
            ViewGroup group, long durationMs) {
        if (state == null) {
            state = isRecyclerView(group) ? new ZeroOneScrollAnimation() : NOT_A_LIST;
        }
        if (state != NOT_A_LIST) {
            state.mActiveUntilMs = Math.max(state.mActiveUntilMs,
                    SystemClock.uptimeMillis() + durationMs);
        }
        return state;
    }

    /** A touch went to the group. Returns the state that the group keeps. */
    static ZeroOneScrollAnimation onTouch(ZeroOneScrollAnimation state, ViewGroup group,
            int actionMasked) {
        if (actionMasked == MotionEvent.ACTION_MOVE || actionMasked == MotionEvent.ACTION_UP) {
            return keepActive(state, group,
                    actionMasked == MotionEvent.ACTION_UP ? 850L : 450L);
        }
        return state;
    }

    /** The scroll bars of the group are shown, so it scrolls. Returns the state to keep. */
    static ZeroOneScrollAnimation onScroll(ZeroOneScrollAnimation state, ViewGroup group) {
        return keepActive(state, group, 500L);
    }

    /** A child was added to the group: animated if it is a RecyclerView that scrolls. */
    void onChildAdded(ViewGroup group, View child, int index) {
        if (child == null || this == NOT_A_LIST) return;
        if (SystemClock.uptimeMillis() > mActiveUntilMs) return;
        if (!isEnabled(group.getContext())) return;
        final int count = group.getChildCount();
        if (count < 2) return;
        if (index != 0 && index < count - 1) return;
        if (!group.canScrollVertically(1) && !group.canScrollVertically(-1)) return;
        start(child, group.getWidth(), 140, index > 0);
    }
}
