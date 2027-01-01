/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.RED;
import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.graphics.Canvas;
import android.graphics.Path;
import android.graphics.RectF;

/** The 0 and the 1 of ZeroOne: they fill under the finger, and do their thing when full. */
final class HoldMenu extends PowerMenuStyle {
    private static final float SIGNS_TOP = 160;
    private static final float SIGN_HEIGHT = 316;
    private static final int HOLD_MS = 850;
    private static final int EMPTY_MS = 220;

    private final Path mZero = new Path();
    private final Path mOne = new Path();
    private final Path mWave = new Path();
    private final RectF mZeroBounds = new RectF();
    private final RectF mOneBounds = new RectF();

    private PowerMenuItem mHeld;
    private long mSince;
    private PowerMenuItem mEmptying;
    private final Tween mEmpty = new Tween();

    HoldMenu() {
        // The ring of the zero, cut by a stroke, and a thinner stroke in the cut
        mZero.setFillType(Path.FillType.EVEN_ODD);
        mZero.addRoundRect(new RectF(4, 4, 160, 312), 78, 78, Path.Direction.CW);
        mZero.addRoundRect(new RectF(46, 46, 118, 270), 36, 36, Path.Direction.CW);
        mZero.op(stroke(-6, 298, 170, 18, 44), Path.Op.DIFFERENCE);
        mZero.op(stroke(8, 276, 156, 40, 20), Path.Op.UNION);
        // The one, with a gap between its stem and its flag
        mOne.addRect(71, 4, 113, 312, Path.Direction.CW);
        final Path flag = new Path();
        flag.moveTo(64, 24);
        flag.lineTo(64, 84);
        flag.lineTo(20, 154);
        flag.lineTo(20, 94);
        flag.close();
        mOne.addPath(flag);
    }

    private static Path stroke(float x1, float y1, float x2, float y2, float width) {
        final float length = (float) Math.hypot(x2 - x1, y2 - y1);
        final float dx = -(y2 - y1) / length * width / 2;
        final float dy = (x2 - x1) / length * width / 2;
        final Path path = new Path();
        path.moveTo(x1 + dx, y1 + dy);
        path.lineTo(x2 + dx, y2 + dy);
        path.lineTo(x2 - dx, y2 - dy);
        path.lineTo(x1 - dx, y1 - dy);
        path.close();
        return path;
    }

    @Override
    protected void onLayout() {
        final float top = mTop + SIGNS_TOP;
        mZeroBounds.set(mWidth / 2 - 164, top, mWidth / 2, top + SIGN_HEIGHT);
        mOneBounds.set(mWidth / 2 + 28, top, mWidth / 2 + 28 + 133, top + SIGN_HEIGHT);
        if (mOff != null) {
            mTargets.add(new Target(mOff)
                    .at(mZeroBounds.left, top - 10, mWidth / 2 + 10, mZeroBounds.bottom + 50));
        }
        if (mRestart != null) {
            mTargets.add(new Target(mRestart)
                    .at(mWidth / 2 + 10, top - 10, mOneBounds.right + 20, mOneBounds.bottom + 50));
        }
        layoutRounds(limitSmall(4), mTop + 592);
        layoutPills(limit(mAdvanced, 4), mTop + 712);
    }

    private float getFill(PowerMenuItem item, long now) {
        if (mHeld == item) return Math.min(1, (now - mSince) / (float) HOLD_MS);
        return mEmptying == item ? mEmpty.get(now) : 0;
    }

    @Override
    boolean isMoving(long now) {
        return mHeld != null || mEmpty.isMoving(now);
    }

    @Override
    void onFrame(long now) {
        if (mHeld == null || now - mSince < HOLD_MS) return;
        final PowerMenuItem item = mHeld;
        release(now);
        mView.tick();
        mView.choose(item);
    }

    @Override
    void draw(long now, float shown) {
        mG.setAlpha(shown);
        final Canvas canvas = mG.canvas();
        canvas.save();
        final float scale = 0.92f + 0.08f * shown;
        canvas.scale(scale, scale, mWidth / 2, mHeight / 2);
        mG.center(mView.getTexts().hold, mWidth / 2, mTop + 102, 19, 500, WHITE, 350);
        if (mOff != null) drawSign(mOff, mZero, mZeroBounds, RED, now);
        if (mRestart != null) drawSign(mRestart, mOne, mOneBounds, mView.getAccent(), now);
        for (Target target : mTargets) {
            if (target.item == mOff || target.item == mRestart) continue;
            if (target.bounds.height() < 60) {
                drawPill(target);
            } else {
                drawRound(target);
            }
        }
        canvas.restore();
    }

    private void drawSign(PowerMenuItem item, Path sign, RectF bounds, int color, long now) {
        final Canvas canvas = mG.canvas();
        final float fill = getFill(item, now);
        canvas.save();
        final float press = mHeld == item ? 0.965f : 1;
        canvas.scale(press, press, bounds.centerX(), bounds.centerY());
        mG.center(item.label, bounds.centerX(), bounds.bottom + 32, 20, 600, WHITE, 176);
        canvas.translate(bounds.left, bounds.top);
        canvas.drawPath(sign, mG.fill(0x52FFFFFF));
        if (fill > 0) {
            canvas.clipPath(wave(fill));
            canvas.drawPath(sign, mG.fill(color));
        }
        canvas.restore();
    }

    /** Everything below a surface that gets calmer the fuller it is. */
    private Path wave(float fill) {
        final float level = 320 - 328 * fill;
        final float height = 7 * (1 - Math.abs(fill - 0.5f) * 1.4f);
        mWave.rewind();
        mWave.moveTo(-10, level);
        for (int x = -10; x <= 180; x += 10) {
            mWave.lineTo(x, level + height * (float) Math.sin(x / 24f + fill * 11));
        }
        mWave.lineTo(180, 330);
        mWave.lineTo(-10, 330);
        mWave.close();
        return mWave;
    }

    private void release(long now) {
        if (mHeld == null) return;
        final float fill = getFill(mHeld, now);
        mEmptying = mHeld;
        mHeld = null;
        mEmpty.set(fill);
        mEmpty.go(0, now, EMPTY_MS, false);
    }

    @Override
    boolean onDown(float x, float y, long now) {
        for (Target target : mTargets) {
            if ((target.item == mOff || target.item == mRestart) && target.bounds.contains(x, y)) {
                mHeld = target.item;
                mSince = now;
                return true;
            }
        }
        return super.onDown(x, y, now);
    }

    @Override
    void onMove(float x, float y, long now) {
        if (mHeld == null) {
            super.onMove(x, y, now);
            return;
        }
        for (Target target : mTargets) {
            if (target.item == mHeld && !target.bounds.contains(x, y)) release(now);
        }
    }

    @Override
    void onUp(float x, float y, long now) {
        release(now);
        super.onUp(x, y, now);
    }

    @Override
    void onCancel(long now) {
        release(now);
        super.onCancel(now);
    }

    @Override
    void onSelect(PowerMenuItem item, long now) {
        mView.choose(item);
    }
}
