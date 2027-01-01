/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import android.annotation.NonNull;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.PathParser;
import android.util.SparseArray;

/** What the styles of the power menu draw with. All lengths are in dp. */
final class MenuGraphics {
    static final int WHITE = 0xFFFFFFFF;
    static final int INK = 0xFF14181D;
    static final int GLASS = 0x29FFFFFF;
    static final int RED = 0xFFFF6B5E;
    static final int SOFT_RED = 0xFFFF9A90;
    static final int EMERGENCY_GROUND = 0xFFFFDAD5;
    static final int EMERGENCY_INK = 0xFF7A1610;

    private static final int LEFT = -1;
    private static final int CENTER = 0;
    private static final int RIGHT = 1;

    /** The signs, drawn with a round pen into a square of 24. */
    private static final SparseArray<String> SIGNS = new SparseArray<>();

    static {
        SIGNS.put(PowerMenuItem.POWER_OFF, "M12 3v9M6.3 7.2a8 8 0 1 0 11.4 0");
        SIGNS.put(PowerMenuItem.RESTART, "M20 12a8 8 0 1 1-2.6-5.9M20.5 3v4.5H16");
        SIGNS.put(PowerMenuItem.RECOVERY,
                "M14.6 6.3a4 4 0 0 0-5.3 5.3L4 16.9 7.1 20l5.3-5.3a4 4 0 0 0 5.3-5.3"
                + "l-2.4 2.4-2.6-.5-.5-2.6z");
        SIGNS.put(PowerMenuItem.BOOTLOADER,
                "M9 7h6a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2M10 3.5"
                + "V7M14 3.5V7M10 17v3.5M14 17v3.5M3.5 10H7M3.5 14H7M17 10h3.5M17 14h3.5");
        SIGNS.put(PowerMenuItem.FASTBOOT, "M13 3L5.5 13.2h5L10 21l8-10.6h-5.2z");
        SIGNS.put(PowerMenuItem.DOWNLOAD, "M12 4v11M7.5 10.8L12 15.3l4.5-4.5M5 20h14");
        SIGNS.put(PowerMenuItem.SYSTEM_UI,
                "M8 3.5h8a3 3 0 0 1 3 3v11a3 3 0 0 1-3 3H8a3 3 0 0 1-3-3v-11a3 3 0 0 1 3-3"
                + "M14.8 10.2a3.4 3.4 0 1 0 .5 2.6M15.6 8.4v2.2h-2.2");
        SIGNS.put(PowerMenuItem.SCREENSHOT,
                "M4 8.5V6a2 2 0 0 1 2-2h2.5M15.5 4H18a2 2 0 0 1 2 2v2.5M20 15.5V18"
                + "a2 2 0 0 1-2 2h-2.5M8.5 20H6a2 2 0 0 1-2-2v-2.5M15 12a3 3 0 1 1-6 0"
                + "a3 3 0 1 1 6 0");
        SIGNS.put(PowerMenuItem.LOCK,
                "M7.5 11h9a2.5 2.5 0 0 1 2.5 2.5V18a2.5 2.5 0 0 1-2.5 2.5"
                + "h-9A2.5 2.5 0 0 1 5 18v-4.5A2.5 2.5 0 0 1 7.5 11M8 11V8a4 4 0 0 1 8 0v3");
        SIGNS.put(PowerMenuItem.USERS,
                "M15.8 8.5a3.8 3.8 0 1 1-7.6 0a3.8 3.8 0 1 1 7.6 0M4.8 20"
                + "a7.4 7.4 0 0 1 14.4 0");
        SIGNS.put(PowerMenuItem.AIRPLANE,
                "M10.6 9.2V5a1.4 1.4 0 0 1 2.8 0v4.2L21 14v2l-7.6-2.2v4l2.2 1.7V21L12 20"
                + "l-3.6 1v-1.5l2.2-1.7v-4L3 16v-2z");
        SIGNS.put(PowerMenuItem.EMERGENCY, "M12 4v16M5.1 8l13.8 8M18.9 8L5.1 16");
        SIGNS.put(PowerMenuItem.MORE, "M5 12h.01M12 12h.01M19 12h.01");
        SIGNS.put(PowerMenuItem.BACK, "M14.5 5.5L8 12l6.5 6.5");
    }

    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint mText = new TextPaint(
            Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final RectF mRect = new RectF();
    private final Matrix mMatrix = new Matrix();
    private final Path mSign = new Path();
    private final SparseArray<Path> mSigns = new SparseArray<>();
    private final SparseArray<Typeface> mFonts = new SparseArray<>();
    private final Typeface mFont;

    private Canvas mCanvas;
    private float mAlpha = 1;

    MenuGraphics(@NonNull Typeface font) {
        mFont = font;
    }

    void start(@NonNull Canvas canvas) {
        mCanvas = canvas;
        mAlpha = 1;
    }

    Canvas canvas() {
        return mCanvas;
    }

    /** How strong everything is from now on, from 0 to 1. */
    void setAlpha(float alpha) {
        mAlpha = Math.max(0, Math.min(1, alpha));
    }

    int fade(int color) {
        return color & 0xFFFFFF | Math.round((color >>> 24) * mAlpha) << 24;
    }

    static int withAlpha(int color, float alpha) {
        return color & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, alpha))) << 24;
    }

    static int mix(int from, int to, float way) {
        int result = 0;
        for (int shift = 0; shift < 32; shift += 8) {
            final int a = from >>> shift & 0xFF;
            final int b = to >>> shift & 0xFF;
            result |= Math.round(a + (b - a) * way) << shift;
        }
        return result;
    }

    /** A dark tint of the color, or white if the color is dark itself. */
    static int inkOn(int color) {
        final float light = 0.299f * (color >> 16 & 0xFF) + 0.587f * (color >> 8 & 0xFF)
                + 0.114f * (color & 0xFF);
        return light > 120 ? mix(color, 0xFF000000, 0.84f) : WHITE;
    }

    Paint fill(int color) {
        mPaint.reset();
        mPaint.setAntiAlias(true);
        mPaint.setColor(fade(color));
        return mPaint;
    }

    Paint pen(int color, float width) {
        final Paint paint = fill(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        return paint;
    }

    void round(float left, float top, float right, float bottom, float radius, int color) {
        mRect.set(left, top, right, bottom);
        mCanvas.drawRoundRect(mRect, radius, radius, fill(color));
    }

    void circle(float x, float y, float radius, int color) {
        mCanvas.drawCircle(x, y, radius, fill(color));
    }

    void sign(@NonNull PowerMenuItem item, float x, float y, float size, int color) {
        final String data = SIGNS.get(item.kind);
        if (data == null) {
            if (item.icon != null) picture(item.icon, x, y, size, color);
            return;
        }
        Path path = mSigns.get(item.kind);
        if (path == null) {
            path = PathParser.createPathFromPathData(data);
            mSigns.put(item.kind, path);
        }
        final float scale = size / 24;
        mMatrix.setScale(scale, scale);
        mMatrix.postTranslate(x - size / 2, y - size / 2);
        path.transform(mMatrix, mSign);
        final float width = (item.kind == PowerMenuItem.MORE ? 3.4f : 2.1f) * scale;
        mCanvas.drawPath(mSign, pen(color, width));
    }

    private void picture(Drawable icon, float x, float y, float size, int color) {
        // In a canvas of dp a drawable would round its edges to whole dp
        final int whole = Math.round(size * 10);
        mCanvas.save();
        mCanvas.translate(x - size / 2, y - size / 2);
        mCanvas.scale(0.1f, 0.1f);
        icon.setBounds(0, 0, whole, whole);
        icon.setTintMode(PorterDuff.Mode.SRC_IN);
        icon.setTint(color | 0xFF000000);
        icon.setAlpha(Math.round((color >>> 24) * mAlpha));
        icon.draw(mCanvas);
        mCanvas.restore();
    }

    private TextPaint font(float size, int weight, int color, int align) {
        Typeface font = mFonts.get(weight);
        if (font == null) {
            font = Typeface.create(mFont, weight, false);
            mFonts.put(weight, font);
        }
        mText.setTypeface(font);
        mText.setTextSize(size);
        mText.setColor(fade(color));
        mText.setTextAlign(align == LEFT ? Paint.Align.LEFT
                : align == RIGHT ? Paint.Align.RIGHT : Paint.Align.CENTER);
        return mText;
    }

    /** The size at which a text fits, at least 70% of the one it should have. */
    float fit(String text, float size, int weight, float width) {
        final float wide = font(size, weight, WHITE, CENTER).measureText(text);
        return wide <= width ? size : Math.max(size * 0.7f, size * width / wide);
    }

    private void text(String text, float x, float middle, float size, int weight, int color,
            float width, int align) {
        final TextPaint paint = font(fit(text, size, weight, width), weight, color, align);
        final CharSequence shown =
                TextUtils.ellipsize(text, paint, width + 1, TextUtils.TruncateAt.END);
        final float baseline = middle - (paint.ascent() + paint.descent()) / 2;
        mCanvas.drawText(shown, 0, shown.length(), x, baseline, paint);
    }

    /** A line of text with its middle at the given height, made smaller if it is too wide. */
    void center(String text, float x, float middle, float size, int weight, int color,
            float width) {
        text(text, x, middle, size, weight, color, width, CENTER);
    }

    void left(String text, float x, float middle, float size, int weight, int color, float width) {
        text(text, x, middle, size, weight, color, width, LEFT);
    }

    void right(String text, float x, float middle, float size, int weight, int color,
            float width) {
        text(text, x, middle, size, weight, color, width, RIGHT);
    }

    float width(String text, float size, int weight) {
        return font(size, weight, WHITE, LEFT).measureText(text);
    }
}
