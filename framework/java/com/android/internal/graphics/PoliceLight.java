/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RectF;

/**
 * The emergency lights of the edge light: two colors that flash along the left and the right edge.
 * Drawn from a time that the caller gives, so that SystemUI and the preview in the settings show
 * the same. Every side has an upper and a lower half, which the styles turn on and off.
 */
public final class PoliceLight {
    public static final int OFF = 0;
    /** The left side, then the right one. */
    public static final int ALTERNATE = 1;
    /** Two flashes on the left, two on the right, like the lights on the roof of a car. */
    public static final int DOUBLE_FLASH = 2;
    /** Four short flashes on each side. */
    public static final int STROBE = 3;
    /** The whole frame in one color: blue, blue, red, red. */
    public static final int BOTH_SIDES = 4;
    /** The opposite corners together. */
    public static final int CROSS = 5;
    /** Two beams that go round, like the old rotating lights. */
    public static final int BEACON = 6;
    /** Lights that run down on the left and up on the right. */
    public static final int RUNNING = 7;
    /** Fast flashes on both sides, with white ones between them. */
    public static final int PURSUIT = 8;
    /** All of them, one after the other. */
    public static final int MIXED = 9;

    private static final int WHITE = 3;
    private static final int MIXED_MS = 4000;
    private static final int BEACON_MS = 1600;
    private static final int RUNNING_MS = 900;
    /** How many lights a side has in the styles that move. */
    private static final int LIGHTS = 40;
    private static final int SMOOTH_FRAME_MS = 33;

    // Milliseconds, then the light of the left side (upper, lower) and of the right one.
    // 0: off, 1: the color of the left side, 2: the color of the right side, 3: white
    private static final int[][][] STEPS = new int[BEACON][][];
    private static final int[][] PURSUIT_STEPS = {
            {60, 1, 1, 0, 0}, {50, 0, 0, 0, 0}, {60, 1, 1, 0, 0}, {50, 0, 0, 0, 0},
            {60, 1, 1, 0, 0}, {90, 0, 0, 0, 0},
            {60, 0, 0, 2, 2}, {50, 0, 0, 0, 0}, {60, 0, 0, 2, 2}, {50, 0, 0, 0, 0},
            {60, 0, 0, 2, 2}, {90, 0, 0, 0, 0},
            {100, 1, 2, 2, 1}, {100, 2, 1, 1, 2}, {100, 1, 2, 2, 1}, {100, 2, 1, 1, 2},
            {60, 0, 0, 0, 0},
            {50, 3, 3, 3, 3}, {70, 0, 0, 0, 0}, {50, 3, 3, 3, 3}, {250, 0, 0, 0, 0},
    };

    static {
        STEPS[ALTERNATE] = new int[][] {{400, 1, 1, 0, 0}, {400, 0, 0, 2, 2}};
        STEPS[DOUBLE_FLASH] = new int[][] {
                {80, 1, 1, 0, 0}, {60, 0, 0, 0, 0}, {80, 1, 1, 0, 0}, {180, 0, 0, 0, 0},
                {80, 0, 0, 2, 2}, {60, 0, 0, 0, 0}, {80, 0, 0, 2, 2}, {180, 0, 0, 0, 0}};
        STEPS[STROBE] = new int[][] {
                {45, 1, 1, 0, 0}, {45, 0, 0, 0, 0}, {45, 1, 1, 0, 0}, {45, 0, 0, 0, 0},
                {45, 1, 1, 0, 0}, {45, 0, 0, 0, 0}, {45, 1, 1, 0, 0}, {150, 0, 0, 0, 0},
                {45, 0, 0, 2, 2}, {45, 0, 0, 0, 0}, {45, 0, 0, 2, 2}, {45, 0, 0, 0, 0},
                {45, 0, 0, 2, 2}, {45, 0, 0, 0, 0}, {45, 0, 0, 2, 2}, {150, 0, 0, 0, 0}};
        STEPS[BOTH_SIDES] = new int[][] {
                {130, 2, 2, 2, 2}, {90, 0, 0, 0, 0}, {130, 2, 2, 2, 2}, {200, 0, 0, 0, 0},
                {130, 1, 1, 1, 1}, {90, 0, 0, 0, 0}, {130, 1, 1, 1, 1}, {200, 0, 0, 0, 0}};
        STEPS[CROSS] = new int[][] {
                {90, 1, 0, 0, 2}, {60, 0, 0, 0, 0}, {90, 1, 0, 0, 2}, {110, 0, 0, 0, 0},
                {90, 0, 1, 2, 0}, {60, 0, 0, 0, 0}, {90, 0, 1, 2, 0}, {110, 0, 0, 0, 0}};
    }

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mArc = new RectF();
    private final PathMeasure mMeasure = new PathMeasure();
    /** The halves of a side: left upper, left lower, right upper, right lower. */
    private final Path[] mHalves = {new Path(), new Path(), new Path(), new Path()};
    private final Path[][] mLights = new Path[2][LIGHTS];

    private float mWidth;
    private float mHeight;
    private float mRadius;
    private float mStroke;
    private boolean mFrame;
    private float mGlow;
    /** Takes the place of the line along the edge when it is not null. */
    private SideLight mShape;
    private int mLeftColor = 0xFFFF0000;
    private int mRightColor = 0xFF0030FF;

    public PoliceLight() {
        mPaint.setStyle(Paint.Style.STROKE);
        mPaint.setStrokeCap(Paint.Cap.BUTT);
        for (Path[] side : mLights) {
            for (int i = 0; i < LIGHTS; i++) side[i] = new Path();
        }
    }

    public static boolean isStyle(int style) {
        return style > OFF && style <= MIXED;
    }

    /**
     * @param radius of the corners of the screen
     * @param frame whether the upper and the lower edge are lit too
     */
    public void setBounds(float width, float height, float radius, float stroke, boolean frame) {
        if (width == mWidth && height == mHeight && radius == mRadius && stroke == mStroke
                && frame == mFrame) {
            return;
        }
        mWidth = width;
        mHeight = height;
        mRadius = radius;
        mStroke = stroke;
        mFrame = frame;
        for (int side = 0; side < 2; side++) buildSide(side);
    }

    public void setColors(int left, int right) {
        mLeftColor = left | 0xFF000000;
        mRightColor = right | 0xFF000000;
    }

    /** @param glow 0 to 1, how far the light shines into the screen */
    public void setGlow(float glow) {
        mGlow = Math.max(0, Math.min(1, glow));
    }

    /** The lights get the shape of a {@link SideLight}, or are lines again with null. */
    public void setShape(SideLight shape) {
        mShape = shape;
    }

    /** @param time in milliseconds since the light is on, already with the speed of the user */
    public void draw(Canvas canvas, int style, long time) {
        if (!isStyle(style) || mWidth <= 0 || mHeight <= 0) return;
        final int shown = resolve(style, time);
        switch (shown) {
            case BEACON:
                drawBeacon(canvas, time);
                break;
            case RUNNING:
                drawRunning(canvas, time);
                break;
            default:
                final int[] step = step(stepsOf(shown), time, null);
                for (int half = 0; half < mHalves.length; half++) {
                    if (step[half + 1] != 0) {
                        drawLight(canvas, mHalves[half], half / 2, half % 2, 2,
                                colorOf(step[half + 1]), 1);
                    }
                }
        }
    }

    /** How many milliseconds the picture stays as it is, so that nobody draws it in vain. */
    public static int untilNextFrame(int style, long time) {
        final int shown = resolve(style, time);
        if (!isStyle(shown) || shown == BEACON || shown == RUNNING) return SMOOTH_FRAME_MS;
        final int[] left = new int[1];
        step(stepsOf(shown), time, left);
        return style == MIXED ? Math.min(left[0], MIXED_MS - (int) (time % MIXED_MS)) : left[0];
    }

    private static int resolve(int style, long time) {
        return style == MIXED ? ALTERNATE + (int) (time / MIXED_MS % PURSUIT) : style;
    }

    private static int[][] stepsOf(int style) {
        return style == PURSUIT ? PURSUIT_STEPS : STEPS[style];
    }

    private static int[] step(int[][] steps, long time, int[] left) {
        int total = 0;
        for (int[] step : steps) total += step[0];
        int at = (int) (time % total);
        for (int[] step : steps) {
            if (at < step[0]) {
                if (left != null) left[0] = step[0] - at;
                return step;
            }
            at -= step[0];
        }
        throw new IllegalStateException();
    }

    private int colorOf(int light) {
        return light == WHITE ? 0xFFFFFFFF : light == 1 ? mLeftColor : mRightColor;
    }

    private void drawBeacon(Canvas canvas, long time) {
        final float turn = (time % BEACON_MS) / (float) BEACON_MS;
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < LIGHTS; i++) {
                // Clockwise, from the middle of the upper edge: down on the right, up on the left
                final float down = (i + 0.5f) / LIGHTS / 2;
                final float place = side == 1 ? down : 1 - down;
                final float first = beam(place - turn);
                final float second = beam(place - turn - 0.5f);
                drawLight(canvas, mLights[side][i], side, i, LIGHTS,
                        first > second ? mLeftColor : mRightColor, Math.max(first, second));
            }
        }
    }

    private static float beam(float distance) {
        final float d = Math.abs(distance - Math.round(distance)) / 0.11f;
        return (float) Math.exp(-d * d);
    }

    private void drawRunning(Canvas canvas, long time) {
        final float moved = (time % RUNNING_MS) / (float) RUNNING_MS;
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < LIGHTS; i++) {
                final float down = (i + 0.5f) / LIGHTS;
                final float place = (side == 0 ? down : 1 - down) * 3 - moved;
                final float wave = place - (float) Math.floor(place);
                // Bright at the head, which goes forward, and dark behind it
                drawLight(canvas, mLights[side][i], side, i, LIGHTS,
                        side == 0 ? mLeftColor : mRightColor, Math.max(0, wave * 1.8f - 0.8f));
            }
        }
    }

    /** The light with this index, counted from above, of the {@code count} that a side has. */
    private void drawLight(Canvas canvas, Path path, int side, int index, int count, int color,
            float brightness) {
        if (brightness < 0.02f) return;
        if (mShape != null) {
            final int save = canvas.save();
            canvas.clipRect(0, mHeight * index / count, mWidth, mHeight * (index + 1) / count);
            mShape.draw(canvas, side, color, 1, brightness);
            canvas.restoreToCount(save);
            return;
        }
        mPaint.setColor(color);
        if (mGlow > 0) {
            final float reach = Math.min(mWidth, mHeight) * 0.12f * mGlow;
            for (int pass = 4; pass >= 1; pass--) {
                mPaint.setStrokeWidth(mStroke + reach * pass / 2);
                mPaint.setAlpha((int) (brightness * (5 - pass) * 14));
                canvas.drawPath(path, mPaint);
            }
        }
        mPaint.setStrokeWidth(mStroke);
        mPaint.setAlpha((int) (255 * brightness));
        canvas.drawPath(path, mPaint);
    }

    /** From the upper edge over both corners to the lower edge. */
    private void buildSide(int side) {
        final float half = mStroke / 2;
        final float round = Math.max(0, Math.min(mRadius, Math.min(mWidth, mHeight) / 2) - half);
        final float x = side == 0 ? half : mWidth - half;
        final float inward = side == 0 ? 1 : -1;
        final float top = half;
        final float bottom = mHeight - half;
        final Path path = new Path();
        path.moveTo(mFrame ? mWidth / 2 : x + inward * round, top);
        path.lineTo(x + inward * round, top);
        arc(path, x, top, inward, 1, round, 270, -inward * 90);
        path.lineTo(x, bottom - round);
        arc(path, x, bottom, inward, -1, round, side == 0 ? 180 : 0, -inward * 90);
        if (mFrame) path.lineTo(mWidth / 2, bottom);

        mMeasure.setPath(path, false);
        final float length = mMeasure.getLength();
        for (int i = 0; i < 2; i++) {
            segment(mHalves[side * 2 + i], length * i / 2, length * (i + 1) / 2);
        }
        for (int i = 0; i < LIGHTS; i++) {
            segment(mLights[side][i], length * i / LIGHTS, length * (i + 1) / LIGHTS);
        }
    }

    private void arc(Path path, float x, float y, float inward, float down, float radius,
            float start, float sweep) {
        if (radius <= 0) return;
        final float x2 = x + inward * radius * 2;
        final float y2 = y + down * radius * 2;
        mArc.set(Math.min(x, x2), Math.min(y, y2), Math.max(x, x2), Math.max(y, y2));
        path.arcTo(mArc, start, sweep);
    }

    private void segment(Path out, float from, float to) {
        out.rewind();
        mMeasure.getSegment(from, to, out, true);
    }
}
