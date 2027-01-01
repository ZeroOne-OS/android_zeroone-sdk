/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.INK;
import static com.android.internal.powermenu.MenuGraphics.RED;
import static com.android.internal.powermenu.MenuGraphics.SOFT_RED;
import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.graphics.Paint;

/** A knob in the middle: up restarts, down powers off, and letting go earlier does nothing. */
final class SliderMenu extends PowerMenuStyle {
    private static final float TRACK_TOP = 105;
    private static final float TRACK_HEIGHT = 440;
    private static final float TRACK_RADIUS = 52;
    private static final float KNOB_RADIUS = 44;
    private static final float TRAVEL = 168;
    /** So much of the way is enough. */
    private static final float ENOUGH = 0.8f;
    private static final int BACK_MS = 450;

    private final Tween mPull = new Tween();
    private boolean mDragging;
    private float mFromY;
    private boolean mWasEnough;
    private float mMiddle;

    @Override
    protected void onLayout() {
        mMiddle = mTop + TRACK_TOP + TRACK_HEIGHT / 2;
        final float x = mWidth / 2;
        if (mRestart != null) {
            mTargets.add(new Target(mRestart).at(x - 110, mMiddle - 262, x + 110, mMiddle - 60));
        }
        if (mOff != null) {
            mTargets.add(new Target(mOff).at(x - 110, mMiddle + 60, x + 110, mMiddle + 262));
        }
        layoutRounds(limitSmall(4), mTop + 628);
        layoutPills(limit(mAdvanced, 4), mTop + 744);
    }

    @Override
    void draw(long now, float shown) {
        mG.setAlpha(shown);
        final float x = mWidth / 2;
        final float middle = mMiddle + 24 * (1 - shown);
        final float pull = mPull.get(now);
        final float top = middle - TRACK_HEIGHT / 2;
        final float bottom = middle + TRACK_HEIGHT / 2;
        mG.round(x - TRACK_RADIUS, top, x + TRACK_RADIUS, bottom, TRACK_RADIUS, 0x24FFFFFF);
        if (Math.abs(pull) > 0.01f) {
            // The way that the knob has gone fills with the color of what is coming
            final int color = MenuGraphics.withAlpha(
                    pull < 0 ? mView.getAccent() : RED, Math.abs(pull) * 1.6f);
            final float end = middle + pull * (TRACK_HEIGHT / 2);
            final float start = middle - Math.signum(pull) * KNOB_RADIUS;
            mG.round(x - TRACK_RADIUS, Math.min(start, end), x + TRACK_RADIUS,
                    Math.max(start, end), TRACK_RADIUS, color);
        }
        if (mRestart != null) {
            final boolean ready = pull < -ENOUGH;
            mG.center(mRestart.label, x, top - 27, 22, 600, ready ? mView.getAccent() : WHITE, 340);
            mG.sign(mRestart, x, top + 52, 36, WHITE);
            drawArrows(x, middle - 90, -1);
        }
        if (mOff != null) {
            final boolean ready = pull > ENOUGH;
            mG.center(mOff.label, x, bottom + 27, 22, 600, ready ? SOFT_RED : WHITE, 340);
            mG.sign(mOff, x, bottom - 52, 36, WHITE);
            drawArrows(x, middle + 90, 1);
        }
        final float knob = middle + pull * TRAVEL;
        mG.circle(x, knob, mDragging ? KNOB_RADIUS + 2 : KNOB_RADIUS, WHITE);
        final Paint pen = mG.pen(INK, 3);
        mG.canvas().drawLine(x - 12, knob - 4, x + 12, knob - 4, pen);
        mG.canvas().drawLine(x - 12, knob + 4, x + 12, knob + 4, pen);
        for (Target target : mTargets) {
            if (target.item == mOff || target.item == mRestart) continue;
            if (target.item.isAdvanced() || target.bounds.height() < 60) {
                drawPill(target);
            } else {
                drawRound(target);
            }
        }
    }

    /** Three arrows that get stronger towards the end. */
    private void drawArrows(float x, float y, int way) {
        for (int i = 0; i < 3; i++) {
            final float tip = y + way * (i * 14 - 10);
            final Paint pen = mG.pen(MenuGraphics.withAlpha(WHITE, 0.25f + 0.27f * i), 3);
            mG.canvas().drawLine(x - 8, tip - way * 7, x, tip, pen);
            mG.canvas().drawLine(x, tip, x + 8, tip - way * 7, pen);
        }
    }

    @Override
    boolean isMoving(long now) {
        return mPull.isMoving(now);
    }

    @Override
    boolean onDown(float x, float y, long now) {
        final float knob = mMiddle + mPull.get(now) * TRAVEL;
        if (Math.hypot(x - mWidth / 2, y - knob) < KNOB_RADIUS + 16) {
            mDragging = true;
            mWasEnough = false;
            mFromY = y - mPull.get(now) * TRAVEL;
            return true;
        }
        // On the track a tap does nothing, but it does not close the menu either
        final boolean onTrack =
                Math.abs(x - mWidth / 2) < TRACK_RADIUS + 20 && Math.abs(y - mMiddle) < 262;
        return onTrack || super.onDown(x, y, now);
    }

    @Override
    void onMove(float x, float y, long now) {
        if (!mDragging) {
            super.onMove(x, y, now);
            return;
        }
        final float pull = (y - mFromY) / TRAVEL;
        mPull.set(Math.max(mRestart == null ? 0 : -1, Math.min(mOff == null ? 0 : 1, pull)));
        final boolean enough = Math.abs(mPull.get(now)) > ENOUGH;
        if (enough != mWasEnough) mView.tick();
        mWasEnough = enough;
    }

    @Override
    void onUp(float x, float y, long now) {
        if (!mDragging) {
            super.onUp(x, y, now);
            return;
        }
        mDragging = false;
        final float pull = mPull.get(now);
        if (Math.abs(pull) > ENOUGH) {
            mPull.go(Math.signum(pull), now, 120, false);
            mView.choose(pull < 0 ? mRestart : mOff);
        } else {
            mPull.go(0, now, BACK_MS, true);
        }
    }

    @Override
    void onCancel(long now) {
        super.onCancel(now);
        if (mDragging) mPull.go(0, now, BACK_MS, true);
        mDragging = false;
    }

    @Override
    void onSelect(PowerMenuItem item, long now) {
        mView.choose(item);
    }
}
