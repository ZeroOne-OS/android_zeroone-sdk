/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.annotation.WorkerThread;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Arrays;

/**
 * The picture on the always-on display in one of the styles of {@link AmbientLook}. Making it takes
 * a moment and is done once; drawing it is cheap. SystemUI and the preview in ZeroOne Hub use the
 * same class. Places are given in dp on a page of 390 by 844, which stands for the screen.
 */
public final class AmbientPicture {
    private static final float PAGE_WIDTH = 390;
    private static final float PAGE_HEIGHT = 844;
    /** The lines are found at this size, which the numbers in {@link #outline} are for. */
    private static final int OUTLINE_WIDTH = 780;
    private static final float CLOCK_TOP = 130;
    private static final float CLOCK_HEIGHT = 440;
    private static final float STRIP_MIDDLE = 560;
    /** Where the sticker goes, one place after the other. */
    private static final float[][] PLACES = {
        {195, 560}, {118, 610}, {262, 520}, {150, 500}, {250, 640}, {195, 590},
    };

    private final AmbientLook mLook;
    private final Bitmap mBitmap;
    /** How wide the screen was that it was made for. */
    private final int mMadeWidth;
    private final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint mCover = new Paint();
    private final Paint mDigits = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF mRect = new RectF();
    private final Rect mPart = new Rect();
    private final Matrix mMatrix = new Matrix();

    private AmbientPicture(AmbientLook look, Bitmap bitmap, int width) {
        mLook = look;
        mBitmap = bitmap;
        mMadeWidth = width;
    }

    /**
     * Makes the picture of a style.
     *
     * @param photo any size, it is cut to the screen
     * @param subject the same picture with everything but its subject transparent, or null
     * @param accent the color of the theme
     * @param width of the result, usually that of the screen
     */
    @WorkerThread
    @NonNull
    public static AmbientPicture make(@NonNull AmbientLook look, @NonNull Bitmap photo,
            @Nullable Bitmap subject, int accent, int width, int height) {
        final Bitmap result = switch (look.style) {
            case AmbientLook.STYLE_SUBJECT -> subject(look, photo, subject, accent, width, height);
            case AmbientLook.STYLE_OUTLINE -> outline(look, photo, subject, accent, width, height);
            case AmbientLook.STYLE_DOTS -> dots(look, photo, accent, width, height);
            case AmbientLook.STYLE_WINDOW -> window(look, photo, subject, accent, width, height);
            case AmbientLook.STYLE_CLOCK -> clock(look, photo, subject, accent, width, height);
            case AmbientLook.STYLE_STRIP -> tint(fill(photo, width, height), look.color, accent);
            case AmbientLook.STYLE_STICKER -> sticker(look, photo, subject, accent, width, height);
            default -> picture(look, photo, accent, width, height);
        };
        return new AmbientPicture(look, result, width);
    }

    public AmbientLook getLook() {
        return mLook;
    }

    // --- Drawing -------------------------------------------------------------------------------

    /** What changes while the picture is on the screen. */
    public static final class Moment {
        /** How far the picture has come in, from 0 to 1. */
        public float shown = 1;
        /** Counts the minutes. In between, the strip and the sticker are on their way. */
        public float minute;
        /** In pixels, against burn-in. */
        public float shiftX;
        public float shiftY;
        /** The digits of {@link AmbientLook#STYLE_CLOCK}. */
        public String hour = "";
        public String minutes = "";
        /** Where the digits start at the earliest, in pixels, as something may be above them. */
        public float clockTop;
    }

    /** Draws onto a screen that is black. */
    public void draw(@NonNull Canvas canvas, float width, float height, @NonNull Moment now,
            @NonNull Typeface font, int brightness) {
        final float shown = Math.max(0, Math.min(1, now.shown));
        final float light = brightness / 100f;
        // The lines and the dots come in from one side, everything else as a whole
        final boolean wipes = mLook.style == AmbientLook.STYLE_OUTLINE
                || mLook.style == AmbientLook.STYLE_DOTS;
        mPaint.setAlpha(Math.round(255 * light * (wipes ? 1 : shown)));
        if (shown == 0 || mPaint.getAlpha() == 0) return;
        final float dp = width / PAGE_WIDTH;
        final float top = (height / dp - PAGE_HEIGHT) / 2;
        switch (mLook.style) {
            case AmbientLook.STYLE_CLOCK -> drawClock(canvas, width, dp, top, now, font);
            case AmbientLook.STYLE_STRIP -> drawStrip(canvas, width, dp, top, now);
            case AmbientLook.STYLE_STICKER -> drawSticker(canvas, width, dp, top, now,
                    light * shown);
            default -> {
                mRect.set(now.shiftX, now.shiftY, width + now.shiftX, height + now.shiftY);
                canvas.drawBitmap(mBitmap, null, mRect, mPaint);
                if (wipes && shown < 1) drawCover(canvas, width, height, shown);
            }
        }
    }

    /** Black over the part that has not come in yet. */
    private void drawCover(Canvas canvas, float width, float height, float shown) {
        final int[] colors;
        if (mLook.style == AmbientLook.STYLE_OUTLINE) {
            // From below
            final float edge = height * (1.15f - 1.3f * shown);
            colors = new int[] {0xFF000000, 0};
            mCover.setShader(new LinearGradient(0, edge - height * 0.15f, 0, edge + height * 0.04f,
                    colors, null, Shader.TileMode.CLAMP));
        } else {
            // From the middle
            final float radius = height * 1.25f * shown + 1;
            colors = new int[] {0, 0, 0xFF000000};
            mCover.setShader(new RadialGradient(width / 2, height * 0.55f, radius, colors,
                    new float[] {0, 0.72f, 1}, Shader.TileMode.CLAMP));
        }
        canvas.drawRect(0, 0, width, height, mCover);
    }

    private void drawStrip(Canvas canvas, float width, float dp, float top, Moment now) {
        final float high = mLook.stripHeight * dp;
        final float middle = (STRIP_MIDDLE + top) * dp + now.shiftY;
        final float scale = mBitmap.getWidth() / width;
        // Up and down over the part of a picture that usually matters
        final float from = mBitmap.getHeight()
                * (0.30f + 0.28f * (0.5f + 0.5f * (float) Math.sin(now.minute * 0.7f)));
        final int start = Math.round(Math.min(from, mBitmap.getHeight() - high * scale));
        mPart.set(0, Math.max(0, start), mBitmap.getWidth(),
                Math.min(mBitmap.getHeight(), start + Math.round(high * scale)));
        mRect.set(0, middle - high / 2, width, middle + high / 2);
        canvas.drawBitmap(mBitmap, mPart, mRect, mPaint);
    }

    private void drawSticker(Canvas canvas, float width, float dp, float top, Moment now,
            float light) {
        final int minute = (int) Math.floor(now.minute);
        final float way = now.minute - minute;
        // It leaves the old place before it appears at the new one
        final float[] place = PLACES[Math.floorMod(way < 0.5f ? minute : minute + 1,
                PLACES.length)];
        mPaint.setAlpha(Math.round(255 * light * Math.abs(1 - 2 * way)));
        final float scale = width / mMadeWidth;
        final float halfWidth = mBitmap.getWidth() * scale / 2;
        final float halfHeight = mBitmap.getHeight() * scale / 2;
        final float x = place[0] * dp + now.shiftX;
        final float y = (place[1] + top) * dp + now.shiftY;
        mRect.set(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight);
        canvas.drawBitmap(mBitmap, null, mRect, mPaint);
    }

    private void drawClock(Canvas canvas, float width, float dp, float top, Moment now,
            Typeface font) {
        final float scale = width / mBitmap.getWidth();
        final float start = getClockTop(top, dp, now);
        mMatrix.setScale(scale, scale);
        // The picture stays with the digits wherever they are
        mMatrix.postTranslate(0, (start - CLOCK_TOP - top) * dp);
        final BitmapShader shader =
                new BitmapShader(mBitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        shader.setLocalMatrix(mMatrix);
        mDigits.setShader(shader);
        mDigits.setAlpha(mPaint.getAlpha());
        mDigits.setTypeface(font);
        mDigits.setTextSize(292 * dp);
        mDigits.setLetterSpacing(-0.048f);
        mDigits.setTextAlign(Paint.Align.LEFT);
        canvas.save();
        canvas.translate(now.shiftX, now.shiftY);
        drawDigits(canvas, now.hour, width, (start + 208) * dp, dp);
        drawDigits(canvas, now.minutes, width, (start + 436) * dp, dp);
        canvas.restore();
    }

    private static float getClockTop(float top, float dp, Moment now) {
        final float lowest = CLOCK_TOP + top + 160;
        return Math.min(lowest, Math.max(CLOCK_TOP + top, now.clockTop / dp));
    }

    /** Where the digits of {@link AmbientLook#STYLE_CLOCK} end, in pixels. */
    public static float getClockBottom(float width, float height, @NonNull Moment now) {
        final float dp = width / PAGE_WIDTH;
        return (getClockTop((height / dp - PAGE_HEIGHT) / 2, dp, now) + CLOCK_HEIGHT) * dp;
    }

    private void drawDigits(Canvas canvas, String digits, float width, float baseline, float dp) {
        if (digits.isEmpty()) return;
        mDigits.setTextScaleX(1);
        final float wide = mDigits.measureText(digits);
        // As wide as the screen allows, but not out of shape
        mDigits.setTextScaleX(Math.min(1.1f, 342 * dp / wide));
        mDigits.getTextBounds(digits, 0, digits.length(), mPart);
        canvas.drawText(digits, width / 2 - mPart.exactCenterX(), baseline, mDigits);
    }

    // --- Making: the photo as it is ------------------------------------------------------------

    /** The middle of the photo in the shape of the screen. */
    private static Bitmap fill(Bitmap source, int width, int height) {
        final Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        new Canvas(result).drawBitmap(source, null, cover(source, width, height),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        return result;
    }

    private static RectF cover(Bitmap source, float width, float height) {
        final float scale = Math.max(width / source.getWidth(), height / source.getHeight());
        final float x = (width - source.getWidth() * scale) / 2;
        final float y = (height - source.getHeight() * scale) / 2;
        return new RectF(x, y, x + source.getWidth() * scale, y + source.getHeight() * scale);
    }

    /** All of it in grey, or from black over the color of the theme to nearly white. */
    private static Bitmap tint(Bitmap bitmap, int mode, int accent) {
        if (mode == AmbientLook.COLOR_ORIGINAL) return bitmap;
        final int[] map = new int[256];
        for (int i = 0; i < 256; i++) {
            final float v = i / 255f;
            int color = 0;
            for (int shift = 0; shift < 24; shift += 8) {
                final int tone = accent >> shift & 0xFF;
                final float out = mode == AmbientLook.COLOR_GREY ? i
                        : v < 0.6f ? tone * v / 0.6f
                        : tone + (255 - tone) * (v - 0.6f) / 0.4f * 0.8f;
                color |= Math.round(out) << shift;
            }
            map[i] = color;
        }
        final int width = bitmap.getWidth();
        final int[] row = new int[width];
        for (int y = 0; y < bitmap.getHeight(); y++) {
            bitmap.getPixels(row, 0, width, 0, y, width, 1);
            for (int x = 0; x < width; x++) {
                row[x] = row[x] & 0xFF000000 | map[Math.round(255 * luma(row[x]))];
            }
            bitmap.setPixels(row, 0, width, 0, y, width, 1);
        }
        return bitmap;
    }

    private static float luma(int color) {
        return (0.299f * (color >> 16 & 0xFF) + 0.587f * (color >> 8 & 0xFF)
                + 0.114f * (color & 0xFF)) / 255;
    }

    private static Bitmap picture(AmbientLook look, Bitmap photo, int accent, int width,
            int height) {
        final Bitmap result = tint(fill(photo, width, height), look.color, accent);
        final Paint shade = new Paint();
        shade.setShader(new LinearGradient(0, 0, 0, height,
                new int[] {0xFF777777, 0xFFAAAAAA, 0xFFFFFFFF, 0xFFDDDDDD, 0xFF333333},
                new float[] {0, 0.34f, 0.52f, 0.82f, 1}, Shader.TileMode.CLAMP));
        shade.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.MULTIPLY));
        new Canvas(result).drawRect(0, 0, width, height, shade);
        return result;
    }

    private static Bitmap subject(AmbientLook look, Bitmap photo, Bitmap subject, int accent,
            int width, int height) {
        if (subject != null) return tint(fill(subject, width, height), look.color, accent);
        // Without a cutout only the middle of the picture is left
        final Bitmap result = tint(fill(photo, width, height), look.color, accent);
        final Paint mask = new Paint();
        mask.setShader(new RadialGradient(width / 2f, height * 0.6f, width * 0.52f,
                new int[] {0xFF000000, 0xFF000000, 0}, new float[] {0, 0.35f, 1},
                Shader.TileMode.CLAMP));
        mask.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_IN));
        new Canvas(result).drawRect(0, 0, width, height, mask);
        return result;
    }

    /** Where the subject is on the screen, or null without one. */
    @Nullable
    private static RectF findSubject(@Nullable Bitmap subject, int width, int height) {
        if (subject == null) return null;
        // A small copy is enough to find it
        final int w = 90;
        final int h = Math.max(1, Math.round(w * height / (float) width));
        final Bitmap small = fill(subject, w, h);
        final int[] pixels = new int[w * h];
        small.getPixels(pixels, 0, w, 0, 0, w, h);
        small.recycle();
        int left = w;
        int top = h;
        int right = -1;
        int bottom = -1;
        for (int i = 0; i < pixels.length; i++) {
            if (pixels[i] >>> 24 < 128) continue;
            left = Math.min(left, i % w);
            right = Math.max(right, i % w);
            top = Math.min(top, i / w);
            bottom = Math.max(bottom, i / w);
        }
        if (right < 0) return null;
        final float scale = width / (float) w;
        return new RectF(left * scale, top * scale, (right + 1) * scale, (bottom + 1) * scale);
    }

    /** Draws the photo so that it covers a part of the screen and the subject is in its middle. */
    private static void drawAround(Canvas canvas, Bitmap photo, RectF area, float scale,
            @Nullable RectF subject, int width, int height) {
        final float w = Math.max(area.width(), width * scale);
        final float h = Math.max(area.height(), height * scale);
        final float k = Math.max(w / width, h / height);
        final float focusX = (subject == null ? width / 2f : subject.centerX()) * k;
        final float focusY = (subject == null ? height / 2f : subject.centerY()) * k;
        final float x = Math.min(area.left, Math.max(area.right - width * k,
                area.centerX() - focusX));
        final float y = Math.min(area.top, Math.max(area.bottom - height * k,
                area.centerY() - focusY));
        canvas.drawBitmap(photo, null, new RectF(x, y, x + width * k, y + height * k),
                new Paint(Paint.FILTER_BITMAP_FLAG));
    }

    private static Bitmap window(AmbientLook look, Bitmap photo, Bitmap subject, int accent,
            int width, int height) {
        final float dp = width / PAGE_WIDTH;
        final Path shape = getShape(look.shape);
        final Matrix matrix = new Matrix();
        matrix.setScale(dp, dp);
        matrix.postTranslate(0, height - PAGE_HEIGHT * dp - (height - PAGE_HEIGHT * dp) / 2);
        shape.transform(matrix);
        final RectF area = new RectF();
        shape.computeBounds(area, true);
        final Bitmap all = tint(fill(photo, width, height), look.color, accent);
        final Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(result);
        drawAround(canvas, all, area, 0.8f, findSubject(subject, width, height), width, height);
        all.recycle();
        // Cut the shape out at the end, as the edge of a clip is not smooth
        final Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
        cut.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
        final Path outside = new Path();
        outside.addRect(-2, -2, width + 2, height + 2, Path.Direction.CW);
        outside.op(shape, Path.Op.DIFFERENCE);
        canvas.drawPath(outside, cut);
        return result;
    }

    private static Path getShape(int shape) {
        final Path path = new Path();
        switch (shape) {
            case AmbientLook.SHAPE_CIRCLE -> path.addCircle(195, 560, 140, Path.Direction.CW);
            case AmbientLook.SHAPE_SQUIRCLE ->
                    path.addRoundRect(new RectF(61, 426, 329, 694), 76, 76, Path.Direction.CW);
            case AmbientLook.SHAPE_ZERO_ONE -> {
                path.addRoundRect(new RectF(40, 372, 236, 722), 98, 98, Path.Direction.CW);
                final Path hole = new Path();
                hole.addRoundRect(new RectF(94, 426, 182, 668), 44, 44, Path.Direction.CW);
                path.op(hole, Path.Op.DIFFERENCE);
                path.addPath(roundCorners(9, 300, 372, 350, 372, 350, 722, 290, 722, 290, 452,
                        252, 468, 252, 404));
            }
            default -> {
                // An arch: a half circle on a rectangle
                path.addRoundRect(new RectF(75, 372, 315, 752), 120, 120, Path.Direction.CW);
                final Path foot = new Path();
                foot.addRoundRect(new RectF(75, 560, 315, 752), 26, 26, Path.Direction.CW);
                path.op(foot, Path.Op.UNION);
            }
        }
        return path;
    }

    /** A polygon whose corners are a little round. */
    private static Path roundCorners(float radius, float... points) {
        final Path path = new Path();
        final int corners = points.length / 2;
        for (int i = 0; i < corners; i++) {
            final float x = points[2 * i];
            final float y = points[2 * i + 1];
            final int before = (i + corners - 1) % corners;
            final int after = (i + 1) % corners;
            final float inX = points[2 * before] - x;
            final float inY = points[2 * before + 1] - y;
            final float outX = points[2 * after] - x;
            final float outY = points[2 * after + 1] - y;
            final float in = radius / (float) Math.hypot(inX, inY);
            final float out = radius / (float) Math.hypot(outX, outY);
            if (i == 0) {
                path.moveTo(x + inX * in, y + inY * in);
            } else {
                path.lineTo(x + inX * in, y + inY * in);
            }
            path.quadTo(x, y, x + outX * out, y + outY * out);
        }
        path.close();
        return path;
    }

    private static Bitmap clock(AmbientLook look, Bitmap photo, Bitmap subject, int accent,
            int width, int height) {
        final float dp = width / PAGE_WIDTH;
        final float top = (height / dp - PAGE_HEIGHT) / 2 + CLOCK_TOP;
        final Bitmap all = tint(fill(photo, width, height), look.color, accent);
        final Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(result);
        final RectF area = new RectF(0, (top - 10) * dp, width, (top + CLOCK_HEIGHT + 10) * dp);
        drawAround(canvas, all, area, 1.02f, findSubject(subject, width, height), width, height);
        all.recycle();
        // A dark corner of the picture would make a digit unreadable, so some color lies over it
        final int tone = look.color == AmbientLook.COLOR_GREY ? 0xFFFFFF : accent & 0xFFFFFF;
        final Paint veil = new Paint();
        veil.setShader(new LinearGradient(0, top * dp, 0, (top + CLOCK_HEIGHT) * dp,
                new int[] {0x33000000 | tone, 0x38000000 | tone, 0x75000000 | tone},
                new float[] {0, 0.5f, 1}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, width, height, veil);
        return result;
    }

    private static Bitmap sticker(AmbientLook look, Bitmap photo, Bitmap subject, int accent,
            int width, int height) {
        final float dp = width / PAGE_WIDTH;
        final RectF found = findSubject(subject, width, height);
        final int rim = Math.round(4.5f * dp);
        final int room = 2 * rim;
        final int paper = look.color == AmbientLook.COLOR_THEME ? accent | 0xFF000000 : 0xFFF4F1EA;
        if (found == null) {
            // Without a cutout it is a round one
            final int size = Math.round(184 * dp);
            final Bitmap result = Bitmap.createBitmap(size + room, size + room,
                    Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(result);
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            final float middle = result.getWidth() / 2f;
            paint.setColor(paper);
            canvas.drawCircle(middle, middle, size / 2f + rim, paint);
            final Bitmap inside = tint(fill(photo, size, size), look.color, accent);
            paint.setShader(new BitmapShader(inside, Shader.TileMode.CLAMP,
                    Shader.TileMode.CLAMP));
            canvas.save();
            canvas.translate(rim, rim);
            canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint);
            canvas.restore();
            return result;
        }
        final float scale = Math.min(230 * dp / found.height(), 250 * dp / found.width());
        final int w = Math.round(found.width() * scale);
        final int h = Math.round(found.height() * scale);
        final Bitmap one = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        final RectF all = cover(subject, width, height);
        new Canvas(one).drawBitmap(subject, null, new RectF(
                (all.left - found.left) * scale, (all.top - found.top) * scale,
                (all.right - found.left) * scale, (all.bottom - found.top) * scale),
                new Paint(Paint.FILTER_BITMAP_FLAG));
        tint(one, look.color, accent);
        // The rim of a sticker: the subject in the color of paper, moved into every direction
        final Bitmap result = Bitmap.createBitmap(w + room, h + room, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(result);
        for (int i = 0; i < 36; i++) {
            final double angle = i * Math.PI / 18;
            canvas.drawBitmap(one, rim + rim * (float) Math.cos(angle),
                    rim + rim * (float) Math.sin(angle), null);
        }
        final Paint fill = new Paint();
        fill.setColor(paper);
        fill.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_IN));
        canvas.drawRect(0, 0, w + room, h + room, fill);
        canvas.drawBitmap(one, rim, rim, null);
        one.recycle();
        return result;
    }

    // --- Making: dots --------------------------------------------------------------------------

    private static Bitmap dots(AmbientLook look, Bitmap photo, int accent, int width, int height) {
        // Three samples in each direction for a dot
        final float dp = width / PAGE_WIDTH;
        final float step = look.spacing * dp;
        final float rowStep = step * 0.866f;
        final int w = Math.max(3, Math.round(width / step * 3));
        final int h = Math.max(3, Math.round(height / step * 3));
        final Bitmap half = fill(photo, width / 2, height / 2);
        final Bitmap small = Bitmap.createScaledBitmap(half, w, h, true);
        final int[] pixels = new int[w * h];
        small.getPixels(pixels, 0, w, 0, 0, w, h);
        half.recycle();
        small.recycle();

        final Bitmap result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        final Canvas canvas = new Canvas(result);
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int row = 0;
        for (float y = rowStep / 2; y < height; y += rowStep, row++) {
            // The dots step back behind the clock
            final float way = Math.max(0, Math.min(1, (y / height - 0.285f) / 0.10f));
            if (way == 0) continue;
            for (float x = row % 2 * step / 2 + step / 4; x < width; x += step) {
                int r = 0;
                int g = 0;
                int b = 0;
                final int px = Math.round(x / step * 3);
                final int py = Math.round(y / step * 3);
                for (int v = -1; v <= 1; v++) {
                    for (int u = -1; u <= 1; u++) {
                        final int color = pixels[Math.max(0, Math.min(h - 1, py + v)) * w
                                + Math.max(0, Math.min(w - 1, px + u))];
                        r += color >> 16 & 0xFF;
                        g += color >> 8 & 0xFF;
                        b += color & 0xFF;
                    }
                }
                r /= 9;
                g /= 9;
                b /= 9;
                final int most = Math.max(1, Math.max(r, Math.max(g, b)));
                final float light = (0.299f * r + 0.587f * g + 0.114f * b) / 255 * 0.62f
                        + most / 255f * 0.38f;
                final float radius = step * 0.47f * way
                        * (float) Math.sqrt(Math.max(0, Math.min(1, (light - 0.10f) / 0.80f)));
                if (radius < 0.35f * dp) continue;
                if (look.color == AmbientLook.COLOR_THEME) {
                    paint.setColor(accent | 0xFF000000);
                } else if (look.color == AmbientLook.COLOR_GREY) {
                    paint.setColor(0xFFE8E8E8);
                } else {
                    // The hue of the picture, as the size of the dot shows how bright it is
                    final float strong = (0.55f + 0.45f * light) * 255 / most;
                    paint.setColor(rgb(r * strong + 20, g * strong + 20, b * strong + 20));
                }
                canvas.drawCircle(x, y, radius, paint);
            }
        }
        return result;
    }

    private static int rgb(float r, float g, float b) {
        return 0xFF000000 | Math.min(255, Math.round(r)) << 16 | Math.min(255, Math.round(g)) << 8
                | Math.min(255, Math.round(b));
    }

    // --- Making: lines -------------------------------------------------------------------------

    /**
     * Lines one pixel wide where the brightness changes most, as Canny finds them, then drawn as
     * thick as the user wants with a faint glow.
     */
    private static Bitmap outline(AmbientLook look, Bitmap photo, Bitmap subject, int accent,
            int width, int height) {
        final int w = Math.min(OUTLINE_WIDTH, width);
        final int h = Math.round(height * w / (float) width);
        final int[] row = new int[w];
        final Bitmap scaled = fill(photo, w, h);
        final float[] light = new float[w * h];
        for (int y = 0; y < h; y++) {
            scaled.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) {
                light[y * w + x] = (0.30f * (row[x] >> 16 & 0xFF) + 0.55f * (row[x] >> 8 & 0xFF)
                        + 0.15f * (row[x] & 0xFF)) / 255;
            }
        }
        // A change counts for more where it is dark around it
        final Small around = new Small(light, w, h, 4, 6.5f);
        final float[] buffer = new float[w * h];
        blur(light, buffer, w, h, 2.6f);
        final float[] cut = subject == null ? null : alpha(subject, w, h);
        if (cut != null) blur(cut, buffer, w, h, 2.2f);

        final float[] strength = buffer;
        final byte[] way = new byte[w * h];
        findSlopes(light, cut, around, strength, way, w, h);
        final byte[] line = findLines(strength, way, w, h, look.detail);

        final float[] ink = strength;
        for (int i = 0; i < ink.length; i++) ink[i] = line[i] == STRONG ? 1 : 0;
        final Small glow = new Small(ink, w, h, 2, 3.5f);
        blur(ink, light, w, h, 0.9f + look.thickness * 0.62f);
        final float gain = 2.5f + look.thickness * 1.5f;

        // The colors come from a tiny copy, which is blurred as it is
        final int cw = Math.max(1, w / 6);
        final int ch = Math.max(1, h / 6);
        final Bitmap tiny = Bitmap.createScaledBitmap(scaled, cw, ch, true);
        final int[] colors = new int[cw * ch];
        tiny.getPixels(colors, 0, cw, 0, 0, cw, ch);
        tiny.recycle();

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                final float a = Math.min(1, Math.min(1, ink[y * w + x] * gain)
                        + glow.get(x, y) * 0.55f);
                if (a < 0.004f) {
                    row[x] = 0;
                    continue;
                }
                final int color;
                if (look.color == AmbientLook.COLOR_THEME) {
                    color = accent & 0xFFFFFF;
                } else if (look.color == AmbientLook.COLOR_GREY) {
                    color = 0xEBEBEB;
                } else {
                    final int c = colors[Math.min(ch - 1, y / 6) * cw + Math.min(cw - 1, x / 6)];
                    final int r = c >> 16 & 0xFF;
                    final int g = c >> 8 & 0xFF;
                    final int b = c & 0xFF;
                    final float most = Math.max(1, Math.max(r, Math.max(g, b)));
                    color = rgb(70 + 185 * r / most, 70 + 185 * g / most, 70 + 185 * b / most)
                            & 0xFFFFFF;
                }
                row[x] = Math.round(255 * a) << 24 | color;
            }
            scaled.setPixels(row, 0, w, 0, y, w, 1);
        }
        return scaled;
    }

    private static float[] alpha(Bitmap subject, int w, int h) {
        final Bitmap scaled = fill(subject, w, h);
        final float[] alpha = new float[w * h];
        final int[] row = new int[w];
        for (int y = 0; y < h; y++) {
            scaled.getPixels(row, 0, w, 0, y, w, 1);
            for (int x = 0; x < w; x++) alpha[y * w + x] = (row[x] >>> 24) / 255f;
        }
        scaled.recycle();
        return alpha;
    }

    /** How steep each place is, and into which of four directions. */
    private static void findSlopes(float[] light, @Nullable float[] cut, Small around,
            float[] strength, byte[] way, int w, int h) {
        // The edges of the screen stay empty
        Arrays.fill(strength, 0);
        for (int y = 1; y < h - 1; y++) {
            for (int x = 1; x < w - 1; x++) {
                final int i = y * w + x;
                final float a = light[i - w - 1];
                final float c = light[i - w + 1];
                final float g = light[i + w - 1];
                final float k = light[i + w + 1];
                float dx = c + 2 * light[i + 1] + k - a - 2 * light[i - 1] - g;
                float dy = g + 2 * light[i + w] + k - a - 2 * light[i - w] - c;
                float steep = (float) Math.sqrt(dx * dx + dy * dy) / (0.24f + around.get(x, y));
                if (cut != null) {
                    final float cx = cut[i + 1] - cut[i - 1];
                    final float cy = cut[i + w] - cut[i - w];
                    final float edge = (float) Math.sqrt(cx * cx + cy * cy);
                    if (edge > 0.05f && y < h * 0.93f) {
                        // The edge of the subject is always a line
                        dx = cx;
                        dy = cy;
                        steep = edge * 3;
                    } else if (cut[i] > 0.97f) {
                        steep *= 1.7f;
                    }
                }
                strength[i] = steep;
                way[i] = (byte) (Math.round((Math.atan2(dy, dx) + Math.PI) / Math.PI * 4) % 4);
            }
        }
    }

    private static final byte WEAK = 1;
    private static final byte STRONG = 2;

    private static byte[] findLines(float[] strength, byte[] way, int w, int h, boolean detail) {
        final int[] across = {1, w + 1, w, w - 1};
        final int[] near = {-w - 1, -w, -w + 1, -1, 1, w - 1, w, w + 1};
        final float weak = detail ? 0.08f : 0.115f;
        final float strong = weak * 2.2f;
        final byte[] line = new byte[w * h];
        int[] queue = new int[w * 8];
        int size = 0;
        for (int y = 2; y < h - 2; y++) {
            for (int x = 2; x < w - 2; x++) {
                final int i = y * w + x;
                final int step = across[way[i]];
                if (strength[i] <= weak || strength[i] < strength[i - step]
                        || strength[i] <= strength[i + step]) {
                    continue;
                }
                line[i] = WEAK;
                if (strength[i] > strong) {
                    line[i] = STRONG;
                    if (size == queue.length) queue = Arrays.copyOf(queue, size * 2);
                    queue[size++] = i;
                }
            }
        }
        // A weak part stays if it goes on from a strong one
        while (size > 0) {
            final int i = queue[--size];
            for (int step : near) {
                if (line[i + step] != WEAK) continue;
                line[i + step] = STRONG;
                if (size == queue.length) queue = Arrays.copyOf(queue, size * 2);
                queue[size++] = i + step;
            }
        }
        // Short scraps only make the picture restless
        final int least = detail ? 34 : 70;
        final boolean[] seen = new boolean[line.length];
        for (int start = 0; start < line.length; start++) {
            if (line[start] != STRONG || seen[start]) continue;
            size = 0;
            queue[size++] = start;
            seen[start] = true;
            for (int n = 0; n < size; n++) {
                for (int step : near) {
                    final int i = queue[n] + step;
                    if (line[i] != STRONG || seen[i]) continue;
                    seen[i] = true;
                    if (size == queue.length) queue = Arrays.copyOf(queue, size * 2);
                    queue[size++] = i;
                }
            }
            if (size >= least) continue;
            for (int n = 0; n < size; n++) line[queue[n]] = 0;
        }
        return line;
    }

    /** A wide blur, which a smaller copy shows just as well. */
    private static final class Small {
        private final float[] mValues;
        private final int mWidth;
        private final int mHeight;
        private final int mStep;

        Small(float[] values, int w, int h, int step, float sigma) {
            mStep = step;
            mWidth = (w + step - 1) / step;
            mHeight = (h + step - 1) / step;
            mValues = new float[mWidth * mHeight];
            for (int y = 0; y < mHeight; y++) {
                for (int x = 0; x < mWidth; x++) {
                    float sum = 0;
                    int count = 0;
                    for (int v = y * step; v < Math.min(h, (y + 1) * step); v++) {
                        for (int u = x * step; u < Math.min(w, (x + 1) * step); u++) {
                            sum += values[v * w + u];
                            count++;
                        }
                    }
                    mValues[y * mWidth + x] = sum / count;
                }
            }
            blur(mValues, new float[mValues.length], mWidth, mHeight, sigma);
        }

        float get(int x, int y) {
            final float fx = Math.max(0, (x + 0.5f) / mStep - 0.5f);
            final float fy = Math.max(0, (y + 0.5f) / mStep - 0.5f);
            final int x0 = Math.min(mWidth - 1, (int) fx);
            final int y0 = Math.min(mHeight - 1, (int) fy);
            final int x1 = Math.min(mWidth - 1, x0 + 1);
            final int y1 = Math.min(mHeight - 1, y0 + 1);
            final float wx = fx - x0;
            final float wy = fy - y0;
            final float top = mValues[y0 * mWidth + x0] * (1 - wx) + mValues[y0 * mWidth + x1] * wx;
            final float low = mValues[y1 * mWidth + x0] * (1 - wx) + mValues[y1 * mWidth + x1] * wx;
            return top * (1 - wy) + low * wy;
        }
    }

    /** Three box blurs, which are as good as a gaussian one. */
    private static void blur(float[] values, float[] buffer, int w, int h, float sigma) {
        final int radius =
                Math.max(1, Math.round(((float) Math.sqrt(4 * sigma * sigma + 1) - 1) / 2));
        for (int i = 0; i < 3; i++) {
            blurLines(values, buffer, w, h, 1, w, radius);
            blurLines(buffer, values, h, w, w, 1, radius);
        }
    }

    private static void blurLines(float[] from, float[] to, int length, int lines, int step,
            int lineStep, int radius) {
        final int size = 2 * radius + 1;
        for (int line = 0; line < lines; line++) {
            final int start = line * lineStep;
            float sum = from[start] * (radius + 1);
            for (int i = 0; i < radius; i++) sum += from[start + Math.min(i, length - 1) * step];
            for (int i = 0; i < length; i++) {
                sum += from[start + Math.min(i + radius, length - 1) * step];
                sum -= i == 0 ? from[start] : from[start + Math.max(i - radius - 1, 0) * step];
                to[start + i * step] = sum / size;
            }
        }
    }
}
