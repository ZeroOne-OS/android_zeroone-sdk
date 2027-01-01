/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

import android.graphics.BlendMode;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Shader;
import android.util.SparseArray;

/**
 * Two lights that bulge from the edges: wide at half the height, narrow above and below. Each side
 * has a color, a width and a rhythm of its own. They grow out of the middle of the edge and fade
 * away, as the edge light of ION on Android 10 did.
 */
public final class SideLight {
    public static final int OFF = 0;
    /** A thin arc in one color with a sharp outline. */
    public static final int SOLID = 1;
    /** A narrow light, bright at the edge and dark inwards. */
    public static final int FADED = 2;
    /** A soft light that can reach the middle of the screen. */
    public static final int WIDE = 3;

    public static final int LEFT = 0;
    public static final int RIGHT = 1;

    // How far they reach at most, as a part of the way to the middle of the screen
    private static final float SOLID_REACH = 0.065f;
    private static final float FADED_REACH = 0.27f;

    /** So many steps make the faded light look smooth. */
    private static final int STEPS = 32;
    private static final float[] PLACES = new float[STEPS + 1];
    /** From the edge inwards, and from above to below. */
    private static final int[] WIDE_ACROSS = new int[STEPS + 1];
    private static final int[] WIDE_DOWN = new int[STEPS + 1];
    /** The narrow one has a bright core, or nobody would see it. */
    private static final int[] FADED_ACROSS = new int[STEPS + 1];
    private static final int[] FADED_DOWN = new int[STEPS + 1];
    private static final int MAX_FILTERS = 8;

    static {
        for (int i = 0; i <= STEPS; i++) {
            final double place = i / (double) STEPS;
            final double fromMiddle = 2 * place - 1;
            PLACES[i] = (float) place;
            final double across =
                    Math.exp(-Math.pow(place / 0.45, 2)) * (1 - Math.pow(place, 4));
            WIDE_ACROSS[i] = white(across);
            WIDE_DOWN[i] = white(Math.pow(1 - fromMiddle * fromMiddle, 1.5));
            FADED_ACROSS[i] = white(across * 1.3);
            FADED_DOWN[i] = white((1 - Math.abs(fromMiddle)) * 1.4);
        }
    }

    private static int white(double alpha) {
        return (int) Math.round(255 * Math.min(1, alpha)) << 24 | 0xFFFFFF;
    }

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SparseArray<PorterDuffColorFilter> mFilters = new SparseArray<>();
    private final Path[] mOutlines = {new Path(), new Path()};
    private final Shader[] mShaders = new Shader[2];
    private final float[] mReach = new float[2];
    private final float[] mShare = {-1, -1};
    private float mWidth;
    private float mHeight;
    private int mStyle;

    public SideLight() {
        // It shines on what is there and does not cover it: a white clock stays white
        mPaint.setBlendMode(BlendMode.SCREEN);
    }

    public static boolean isStyle(int style) {
        return style >= SOLID && style <= WIDE;
    }

    /**
     * @param left width of the left light: 0 is nothing, 1 is as wide as its style allows, which
     *         is the middle of the screen for WIDE
     * @param right the same for the right one
     */
    public void setBounds(float width, float height, int style, float left, float right) {
        if (width == mWidth && height == mHeight && style == mStyle && left == mShare[LEFT]
                && right == mShare[RIGHT]) {
            return;
        }
        mWidth = width;
        mHeight = height;
        mStyle = style;
        mShare[LEFT] = left;
        mShare[RIGHT] = right;
        for (int side = 0; side < 2; side++) build(side);
    }

    private void build(int side) {
        final float most = mStyle == SOLID ? SOLID_REACH : mStyle == FADED ? FADED_REACH : 1;
        final float reach = mWidth / 2 * most * Math.max(0, Math.min(1, mShare[side]));
        mReach[side] = reach;
        mShaders[side] = null;
        final Path outline = mOutlines[side];
        outline.rewind();
        if (reach <= 0 || mHeight <= 0) return;
        final float edge = side == LEFT ? 0 : mWidth;
        final float inward = side == LEFT ? 1 : -1;
        if (mStyle != SOLID) {
            final boolean wide = mStyle == WIDE;
            final Shader across = new LinearGradient(edge, 0, edge + inward * reach, 0,
                    wide ? WIDE_ACROSS : FADED_ACROSS, PLACES, Shader.TileMode.CLAMP);
            final Shader down = new LinearGradient(0, 0, 0, mHeight,
                    wide ? WIDE_DOWN : FADED_DOWN, PLACES, Shader.TileMode.CLAMP);
            mShaders[side] = new ComposeShader(across, down, PorterDuff.Mode.DST_IN);
        } else {
            // The widest point of this curve is at three quarters of its control points
            final float control = edge + inward * reach * 4 / 3;
            outline.moveTo(edge, 0);
            outline.cubicTo(control, mHeight * 0.4f, control, mHeight * 0.6f, edge, mHeight);
            outline.close();
        }
    }

    /** Both lights in their own rhythm, a round of each takes as many milliseconds as given. */
    public void draw(Canvas canvas, long time, int leftColor, int rightColor, int leftDuration,
            int rightDuration, boolean leftReverses, boolean rightReverses) {
        final float left = growth(time, leftDuration, leftReverses);
        final float right = growth(time, rightDuration, rightReverses);
        draw(canvas, LEFT, leftColor, left, brightness(left));
        draw(canvas, RIGHT, rightColor, right, brightness(right));
    }

    /**
     * @param growth height of the light, 1 for the height of the screen
     * @param brightness 0 to 1
     */
    public void draw(Canvas canvas, int side, int color, float growth, float brightness) {
        if (mReach[side] <= 0 || growth <= 0 || brightness <= 0) return;
        mPaint.setColor(color | 0xFF000000);
        mPaint.setShader(mShaders[side]);
        mPaint.setColorFilter(mStyle != SOLID ? filter(color | 0xFF000000) : null);
        mPaint.setAlpha((int) (255 * Math.min(1, brightness)));
        final int save = canvas.save();
        canvas.scale(1, growth, 0, mHeight / 2);
        if (mStyle != SOLID) {
            final float from = side == LEFT ? 0 : mWidth - mReach[side];
            canvas.drawRect(from, 0, from + mReach[side], mHeight, mPaint);
        } else {
            canvas.drawPath(mOutlines[side], mPaint);
        }
        canvas.restoreToCount(save);
    }

    private PorterDuffColorFilter filter(int color) {
        PorterDuffColorFilter filter = mFilters.get(color);
        if (filter == null) {
            if (mFilters.size() >= MAX_FILTERS) mFilters.clear();
            filter = new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN);
            mFilters.put(color, filter);
        }
        return filter;
    }

    /** From nothing to twice the height of the screen, slow at both ends. */
    private static float growth(long time, int duration, boolean reverses) {
        final long round = Math.max(1, duration);
        float part = (time % round) / (float) round;
        if (reverses && time / round % 2 == 1) part = 1 - part;
        return (float) (1 - Math.cos(Math.PI * part));
    }

    private static float brightness(float growth) {
        if (growth < 0.3f) return growth / 0.3f;
        return growth > 1 ? 2 - growth : 1;
    }
}
