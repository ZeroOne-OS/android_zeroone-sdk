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
 * Draws the {@link PolicePatterns} along the edges of the screen or as a light bar. It is drawn
 * from a time that the caller gives, so that SystemUI and the preview in the settings show the
 * same.
 */
public final class PoliceLight {
    /** Along the left and the right edge, or around the screen. */
    public static final int PLACE_EDGES = 0;
    /** A light bar at the upper edge. */
    public static final int PLACE_TOP = 1;
    /** A light bar at the lower edge. */
    public static final int PLACE_BOTTOM = 2;
    public static final int PLACE_TOP_AND_BOTTOM = 3;

    private static final int MODULES = PolicePatterns.MODULES;
    private static final int LIGHTS = PolicePatterns.SMOOTH_LIGHTS;
    /** The part of a module that is dark, so that one can tell them apart. */
    private static final float GAP = 0.16f;
    /** What an LED that is off still shows. */
    private static final float DARK_MODULE = 0.07f;
    private static final int GLOW_PASSES = 8;
    /** The many small lights lie next to each other, so each one gets by with less. */
    private static final int SMALL_GLOW_PASSES = 4;
    private static final int AMBER = 0xFFFF9500;

    private final Paint mLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mFill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mArc = new RectF();
    private final PathMeasure mMeasure = new PathMeasure();
    /** The sides, cut into halves, modules and small lights. */
    private final Path[][] mHalves = new Path[2][2];
    private final Path[][] mModules = new Path[2][MODULES];
    private final Path[][] mLights = new Path[2][LIGHTS];
    private final Path[] mSides = {new Path(), new Path()};
    private final int[] mColor = new int[1];
    private final float[] mPosition = new float[2];
    private final float[] mTangent = new float[2];

    private float mWidth;
    private float mHeight;
    private float mRadius;
    private float mStroke;
    private boolean mFrame;
    private float mGlow;
    private int mPlace;
    /** Takes the place of the line along the edge when it is not null. */
    private SideLight mShape;
    private int mLeftColor = 0xFFFF0000;
    private int mRightColor = 0xFF0030FF;

    public PoliceLight() {
        mLine.setStyle(Paint.Style.STROKE);
        mLine.setStrokeCap(Paint.Cap.BUTT);
        for (Path[][] paths : new Path[][][] {mHalves, mModules, mLights}) {
            for (Path[] side : paths) {
                for (int i = 0; i < side.length; i++) side[i] = new Path();
            }
        }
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

    /** @param place one of the PLACE_ constants */
    public void setPlace(int place) {
        mPlace = place;
    }

    /**
     * The lights along the edges get the shape of a {@link SideLight}, or are lines again with
     * null. A light bar keeps its own shape.
     */
    public void setShape(SideLight shape) {
        mShape = shape;
    }

    /** @param time in milliseconds since the light is on, already with the speed of the user */
    public void draw(Canvas canvas, int style, long time) {
        if (!PolicePatterns.isStyle(style) || mWidth <= 0 || mHeight <= 0) return;
        final int shown = PolicePatterns.resolve(style, time);
        if (mPlace == PLACE_EDGES) {
            drawEdges(canvas, shown, time);
        } else {
            if ((mPlace & PLACE_TOP) != 0) drawBar(canvas, shown, time, true);
            if ((mPlace & PLACE_BOTTOM) != 0) drawBar(canvas, shown, time, false);
        }
    }

    private void drawEdges(Canvas canvas, int style, long time) {
        final int count = PolicePatterns.lightsOf(style);
        final Path[][] paths = count == 2 ? mHalves : count == MODULES ? mModules : mLights;
        for (int side = 0; side < 2; side++) {
            if (count == 2 && mShape == null && drawWholeSide(canvas, style, side, time)) continue;
            for (int i = 0; i < count; i++) {
                final float brightness = PolicePatterns.light(style, side, (i + 0.5f) / count,
                        mFrame && mShape == null, time, mColor);
                if (brightness < 0.02f) continue;
                if (mShape != null) {
                    drawShape(canvas, side, i, count, brightness);
                } else {
                    drawLine(canvas, paths[side][i], colorOf(mColor[0]), brightness,
                            count == LIGHTS);
                }
            }
        }
    }

    /** Two halves with the same light are one line, without a bright spot where they meet. */
    private boolean drawWholeSide(Canvas canvas, int style, int side, long time) {
        final float upper = PolicePatterns.light(style, side, 0.25f, mFrame, time, mColor);
        final int color = mColor[0];
        final float lower = PolicePatterns.light(style, side, 0.75f, mFrame, time, mColor);
        if (upper != lower || color != mColor[0]) return false;
        if (upper >= 0.02f) drawLine(canvas, mSides[side], colorOf(color), upper, false);
        return true;
    }

    private int colorOf(int light) {
        switch (light) {
            case PolicePatterns.LEFT_COLOR: return mLeftColor;
            case PolicePatterns.RIGHT_COLOR: return mRightColor;
            case PolicePatterns.AMBER: return AMBER;
            default: return 0xFFFFFFFF;
        }
    }

    /** The slice of the shape with this index, counted from above. */
    private void drawShape(Canvas canvas, int side, int index, int count, float brightness) {
        final int save = canvas.save();
        canvas.clipRect(0, mHeight * index / count, mWidth, mHeight * (index + 1) / count);
        mShape.draw(canvas, side, colorOf(mColor[0]), 1, brightness);
        canvas.restoreToCount(save);
    }

    private void drawLine(Canvas canvas, Path path, int color, float brightness, boolean small) {
        final int passes = small ? SMALL_GLOW_PASSES : GLOW_PASSES;
        mLine.setColor(color);
        // Light does not end with a straight cut
        mLine.setStrokeCap(small ? Paint.Cap.BUTT : Paint.Cap.ROUND);
        for (int pass = mGlow > 0 ? passes : 0; pass >= 1; pass--) {
            mLine.setStrokeWidth(mStroke + glowReach(pass, passes) * 2);
            mLine.setAlpha(glowAlpha(pass, passes, brightness));
            canvas.drawPath(path, mLine);
        }
        mLine.setStrokeCap(Paint.Cap.BUTT);
        mLine.setStrokeWidth(mStroke);
        mLine.setAlpha((int) (255 * brightness));
        canvas.drawPath(path, mLine);
        mLine.setColor(core(color));
        mLine.setStrokeWidth(mStroke * 0.35f);
        mLine.setAlpha((int) (255 * brightness * brightness));
        canvas.drawPath(path, mLine);
    }

    /** Twice as many modules as a side has, next to each other. */
    private void drawBar(Canvas canvas, int style, long time, boolean top) {
        final float height = mStroke * 1.9f;
        final float margin = mStroke * 0.6f;
        // Where the round corner of the screen leaves room for it
        final float round = Math.max(0, mRadius - margin);
        final float inset = margin + mRadius
                - (float) Math.sqrt(Math.max(0, mRadius * mRadius - round * round));
        final float width = (mWidth - 2 * inset) / (2 * MODULES);
        final float y = top ? margin : mHeight - margin - height;
        for (int i = 0; i < 2 * MODULES; i++) {
            final int side = i < MODULES ? 0 : 1;
            final float place = (side == 0 ? MODULES - i - 0.5f : i - MODULES + 0.5f) / MODULES;
            final float brightness =
                    PolicePatterns.light(style, side, place, true, time, mColor);
            final int color = mColor[0] != PolicePatterns.NONE ? colorOf(mColor[0])
                    : side == 0 ? mLeftColor : mRightColor;
            final float x = inset + width * (i + GAP / 2);
            drawModule(canvas, x, y, width * (1 - GAP), height, color, brightness);
        }
    }

    private void drawModule(Canvas canvas, float x, float y, float width, float height, int color,
            float brightness) {
        mFill.setColor(color);
        if (brightness >= 0.02f) {
            for (int pass = mGlow > 0 ? GLOW_PASSES : 0; pass >= 1; pass--) {
                final float reach = glowReach(pass, GLOW_PASSES);
                mFill.setAlpha(glowAlpha(pass, GLOW_PASSES, brightness));
                canvas.drawRoundRect(x - reach / 2, y - reach, x + width + reach / 2,
                        y + height + reach, reach / 2 + height / 3, reach / 2 + height / 3, mFill);
            }
        }
        mFill.setAlpha((int) (255 * Math.max(brightness, DARK_MODULE)));
        canvas.drawRoundRect(x, y, x + width, y + height, height / 3, height / 3, mFill);
        if (brightness < 0.02f) return;
        mFill.setColor(core(color));
        mFill.setAlpha((int) (255 * brightness * brightness));
        canvas.drawRoundRect(x + width * 0.16f, y + height * 0.28f, x + width * 0.84f,
                y + height * 0.72f, height / 5, height / 5, mFill);
    }

    private float glowReach(int pass, int passes) {
        final float most = Math.min(mWidth, mHeight) * 0.3f * mGlow;
        return most * pass * pass / (passes * passes);
    }

    private static int glowAlpha(int pass, int passes, float brightness) {
        // With half as many passes each one has to do more
        final float share = 56f * GLOW_PASSES / (GLOW_PASSES + 2 * passes) * 3;
        return (int) (brightness * share / (pass * GLOW_PASSES / (float) passes + 0.8f));
    }

    /** The middle of a lamp is nearly white. */
    private static int core(int color) {
        int mixed = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            final int part = color >> shift & 0xFF;
            mixed |= part + (255 - part) * 45 / 100 << shift;
        }
        return mixed;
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
        cut(mHalves[side], 0);
        cut(mModules[side], GAP);
        cut(mLights[side], 0);
        mSides[side].rewind();
        mMeasure.getSegment(0, mMeasure.getLength(), mSides[side], true);
    }

    private void arc(Path path, float x, float y, float inward, float down, float radius,
            float start, float sweep) {
        if (radius <= 0) return;
        final float x2 = x + inward * radius * 2;
        final float y2 = y + down * radius * 2;
        mArc.set(Math.min(x, x2), Math.min(y, y2), Math.max(x, x2), Math.max(y, y2));
        path.arcTo(mArc, start, sweep);
    }

    private void cut(Path[] out, float gap) {
        final float length = mMeasure.getLength() / out.length;
        for (int i = 0; i < out.length; i++) {
            out[i].rewind();
            mMeasure.getSegment(wholePixel(length * (i + gap / 2)),
                    wholePixel(length * (i + 1 - gap / 2)), out[i], true);
        }
    }

    /** Where the line is straight, cuts are between two pixels, or one would see them. */
    private float wholePixel(float distance) {
        mMeasure.getPosTan(distance, mPosition, mTangent);
        for (int axis = 0; axis < 2; axis++) {
            if (Math.abs(mTangent[axis]) > 0.999f) {
                final float off = Math.round(mPosition[axis]) - mPosition[axis];
                return Math.max(0, distance + off * mTangent[axis]);
            }
        }
        return distance;
    }
}
