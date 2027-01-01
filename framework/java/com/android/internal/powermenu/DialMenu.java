/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.INK;
import static com.android.internal.powermenu.MenuGraphics.RED;
import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.graphics.Canvas;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.List;

/** Everything on a dial. What is at the top is chosen, a tap on the middle does it. */
final class DialMenu extends PowerMenuStyle {
    private static final float DISC = 170;
    private static final float RING = 132;
    private static final float MIDDLE = 70;
    private static final int TURN_MS = 450;
    /** More than this would touch each other. */
    private static final int MOST = 10;

    private final List<PowerMenuItem> mItems = new ArrayList<>();
    private final Tween mTurn = new Tween();
    private final Path mPointer = new Path();
    private float mStep;
    private float mX;
    private float mY;

    private boolean mTurning;
    private boolean mTurned;
    private float mLastAngle;
    private int mLastChosen;
    /** An item that the finger came down on, or -1. */
    private int mTouched = -1;
    private boolean mMiddlePressed;

    @Override
    protected void onItems() {
        if (mOff != null) mItems.add(mOff);
        if (mRestart != null) mItems.add(mRestart);
        final List<PowerMenuItem> others = new ArrayList<>(mAdvanced);
        others.addAll(mSmall);
        mItems.addAll(limit(others, MOST - mItems.size() - (mEmergency == null ? 0 : 1)));
        if (mEmergency != null) mItems.add(mEmergency);
        mStep = 360f / Math.max(1, mItems.size());
    }

    @Override
    protected void onLayout() {
        mX = mWidth / 2;
        mY = mTop + 432;
        layoutTargets(0);
        mPointer.reset();
        mPointer.moveTo(mX - 9, mY - 208);
        mPointer.lineTo(mX + 9, mY - 208);
        mPointer.lineTo(mX, mY - 195);
        mPointer.close();
    }

    /** They turn with the dial, and a screen reader has to find them. */
    private void layoutTargets(float turn) {
        mTargets.clear();
        for (int i = 0; i < mItems.size(); i++) {
            final float x = getX(i, turn);
            final float y = getY(i, turn);
            mTargets.add(new Target(mItems.get(i)).at(x - 34, y - 34, x + 34, y + 34));
        }
    }

    private float getX(int item, float turn) {
        return mX + RING * (float) Math.sin(Math.toRadians(item * mStep + turn));
    }

    private float getY(int item, float turn) {
        return mY - RING * (float) Math.cos(Math.toRadians(item * mStep + turn));
    }

    private int getChosen(float turn) {
        return mItems.isEmpty() ? -1 : Math.floorMod(Math.round(-turn / mStep), mItems.size());
    }

    @Override
    int getEnterMs() {
        return 550;
    }

    @Override
    boolean isMoving(long now) {
        return mTurn.isMoving(now);
    }

    @Override
    void draw(long now, float shown) {
        if (mItems.isEmpty()) return;
        final float turn = mTurn.get(now);
        final int chosen = getChosen(turn);
        final PowerMenuItem item = mItems.get(chosen);
        final int accent = mView.getAccent();
        mG.setAlpha(shown);
        mG.center(item.label, mX, mTop + 115, 30, 600, WHITE, 340);
        mG.center(mView.getTexts().turn, mX, mTop + 686, 17, 400, WHITE, 340);

        final Canvas canvas = mG.canvas();
        canvas.save();
        final float scale = 0.8f + 0.2f * shown;
        canvas.scale(scale, scale, mX, mY);
        canvas.drawPath(mPointer, mG.fill(accent));
        canvas.rotate(-70 * (1 - shown), mX, mY);
        mG.circle(mX, mY, DISC, 0x1FFFFFFF);
        for (int i = 0; i < 60; i++) {
            final double angle = Math.toRadians(i * 6 + turn);
            final float sin = (float) Math.sin(angle);
            final float cos = (float) Math.cos(angle);
            final float from = i % 10 == 0 ? 178 : 182;
            canvas.drawLine(mX + from * sin, mY - from * cos, mX + 190 * sin, mY - 190 * cos,
                    mG.pen(i % 10 == 0 ? WHITE : 0x73FFFFFF, 2.5f));
        }
        final float size = mItems.size() > 8 ? 30 : 34;
        for (int i = 0; i < mItems.size(); i++) {
            final float x = getX(i, turn);
            final float y = getY(i, turn);
            final boolean isChosen = i == chosen;
            mG.circle(x, y, size, isChosen ? WHITE : mItems.get(i).isOn ? accent : 0x57000000);
            mG.sign(mItems.get(i), x, y, 28,
                    isChosen || mItems.get(i).isOn ? INK : WHITE);
        }
        final boolean red = item.kind == PowerMenuItem.POWER_OFF
                || item.kind == PowerMenuItem.EMERGENCY;
        final int ground = red ? RED : accent;
        mG.circle(mX, mY, MIDDLE,
                mMiddlePressed ? MenuGraphics.mix(ground, WHITE, 0.25f) : ground);
        mG.center(mView.getTexts().go, mX, mY, 20, 700, INK, 2 * MIDDLE - 24);
        canvas.restore();
    }

    @Override
    boolean onDown(float x, float y, long now) {
        final double distance = Math.hypot(x - mX, y - mY);
        mTurned = false;
        mTouched = -1;
        mMiddlePressed = distance < MIDDLE;
        mTurning = !mMiddlePressed && distance < DISC + 30;
        if (mTurning) {
            final float turn = mTurn.get(now);
            mTurn.set(turn);
            mLastAngle = angle(x, y);
            mLastChosen = getChosen(turn);
            for (int i = 0; i < mItems.size(); i++) {
                if (Math.hypot(x - getX(i, turn), y - getY(i, turn)) < 36) mTouched = i;
            }
        }
        return mMiddlePressed || mTurning;
    }

    private float angle(float x, float y) {
        return (float) Math.toDegrees(Math.atan2(y - mY, x - mX));
    }

    @Override
    void onMove(float x, float y, long now) {
        if (mMiddlePressed && Math.hypot(x - mX, y - mY) > MIDDLE) mMiddlePressed = false;
        if (!mTurning) return;
        final float angle = angle(x, y);
        float way = angle - mLastAngle;
        if (way > 180) way -= 360;
        if (way < -180) way += 360;
        // A finger that means a tap is never quite still
        if (!mTurned && Math.abs(way) < 4) return;
        mTurned = true;
        mLastAngle = angle;
        mTurn.set(mTurn.get(now) + way);
        final int chosen = getChosen(mTurn.get(now));
        if (chosen != mLastChosen) mView.tick();
        mLastChosen = chosen;
    }

    @Override
    void onUp(float x, float y, long now) {
        if (mMiddlePressed) {
            mMiddlePressed = false;
            mView.choose(mItems.get(getChosen(mTurn.get(now))));
        } else if (mTurning) {
            mTurning = false;
            if (!mTurned && mTouched >= 0) {
                turnTo(mTouched, now);
            } else {
                settle(Math.round(mTurn.get(now) / mStep) * mStep, now);
            }
        }
    }

    private void turnTo(int item, long now) {
        final float turn = mTurn.get(now);
        float way = (-item * mStep - turn) % 360;
        if (way > 180) way -= 360;
        if (way < -180) way += 360;
        mView.tick();
        settle(turn + way, now);
    }

    private void settle(float turn, long now) {
        mTurn.go(turn, now, mView.isCalm() ? 0 : TURN_MS, true);
        layoutTargets(turn);
        mView.onTargetsChanged();
    }

    @Override
    void onCancel(long now) {
        if (mTurning) settle(Math.round(mTurn.get(now) / mStep) * mStep, now);
        mTurning = false;
        mMiddlePressed = false;
    }

    @Override
    void onSelect(PowerMenuItem item, long now) {
        mView.choose(item);
    }
}
