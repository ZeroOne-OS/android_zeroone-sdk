/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_GROUND;
import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_INK;
import static com.android.internal.powermenu.MenuGraphics.RED;

import android.graphics.Path;
import android.graphics.RectF;

import java.util.List;

/** A sheet from below: the two large tiles first, everything else under them. */
final class SheetMenu extends PowerMenuStyle {
    private static final int GROUND = 0xFF16191E;
    private static final int TILE = 0xFF2A3039;
    private static final int TEXT = 0xFFE4E8EF;
    private static final int DARK_RED = 0xFF2B0603;
    private static final int COLUMNS = 4;
    private static final float GAP = 8;

    private final Path mSheet = new Path();
    private float mSheetTop;
    private float mX;
    private float mSheetWidth;
    /** Where the name of the advanced tiles is, or -1 without them. */
    private float mAdvancedY;

    private boolean mDragging;
    private float mFromY;
    private final Tween mPull = new Tween();

    @Override
    protected void onLayout() {
        mSheetWidth = Math.min(480, mWidth);
        mX = (mWidth - mSheetWidth) / 2;
        final float left = mX + 16;
        final float width = mSheetWidth - 32;
        // From below, as the sheet is as high as what is on it
        float bottom = mHeight - mInset - 20;
        if (mEmergency != null) {
            mTargets.add(new Target(mEmergency).at(left, bottom - 58, left + width, bottom));
            bottom -= 58 + 20;
        }
        mAdvancedY = -1;
        if (!mAdvanced.isEmpty()) {
            bottom = layoutGrid(limit(mAdvanced, COLUMNS), left, width, bottom);
            mAdvancedY = bottom - 14;
            bottom -= 28 + 12;
        }
        if (!mSmall.isEmpty()) {
            bottom = layoutGrid(limit(mSmall, 2 * COLUMNS), left, width, bottom) - 12;
        }
        final float half = (width - 10) / 2;
        if (mOff != null) {
            final float right = mRestart == null ? left + width : left + half;
            mTargets.add(new Target(mOff).at(left, bottom - 116, right, bottom));
        }
        if (mRestart != null) {
            final float start = mOff == null ? left : left + half + 10;
            mTargets.add(new Target(mRestart).at(start, bottom - 116, left + width, bottom));
        }
        if (mOff != null || mRestart != null) bottom -= 116;
        mSheetTop = bottom - 30;
        mSheet.reset();
        mSheet.addRoundRect(new RectF(mX, mSheetTop, mX + mSheetWidth, mHeight + 60), 36, 36,
                Path.Direction.CW);
    }

    /** @return the top of the grid whose bottom is given */
    private float layoutGrid(List<PowerMenuItem> items, float left, float width, float bottom) {
        final int rows = (items.size() + COLUMNS - 1) / COLUMNS;
        final float top = bottom - rows * 84 - (rows - 1) * GAP;
        for (int i = 0; i < items.size(); i++) {
            final int row = i / COLUMNS;
            // A single row shares the width, so that three tiles are as good as four
            final int columns = rows == 1 ? items.size() : COLUMNS;
            final float tile = (width - GAP * (columns - 1)) / columns;
            final float x = left + (i % COLUMNS) * (tile + GAP);
            final float y = top + row * (84 + GAP);
            mTargets.add(new Target(items.get(i)).at(x, y, x + tile, y + 84));
        }
        return top;
    }

    @Override
    int getEnterMs() {
        return 500;
    }

    @Override
    boolean isMoving(long now) {
        return mPull.isMoving(now);
    }

    @Override
    void draw(long now, float shown) {
        mG.setAlpha(1);
        final int accent = mView.getAccent();
        final int accentInk = MenuGraphics.inkOn(accent);
        mG.canvas().save();
        mG.canvas().translate(0, (mHeight - mSheetTop) * 1.05f * (1 - shown) + mPull.get(now));
        mG.canvas().drawPath(mSheet, mG.fill(GROUND));
        mG.round(mWidth / 2 - 18, mSheetTop + 12, mWidth / 2 + 18, mSheetTop + 17, 2.5f,
                0xFF59616D);
        if (mAdvancedY >= 0) {
            mG.left(mView.getTexts().advanced, mX + 20, mAdvancedY, 15, 600, 0xFFA9B2BF,
                    mSheetWidth - 40);
        }
        for (Target target : mTargets) {
            final PowerMenuItem item = target.item;
            final RectF r = target.bounds;
            if (item == mOff || item == mRestart) {
                final int ink = item == mOff ? DARK_RED : accentInk;
                mG.round(r.left, r.top, r.right, r.bottom, 28,
                        pressed(item, item == mOff ? RED : accent));
                mG.sign(item, r.left + 34, r.top + 34, 32, ink);
                mG.left(label(item), r.left + 18, r.bottom - 29, 19, 700, ink, r.width() - 32);
            } else if (item == mEmergency) {
                mG.round(r.left, r.top, r.right, r.bottom, 29, pressed(item, EMERGENCY_GROUND));
                final float wide = mG.width(item.label, 18, 700);
                final float start = r.centerX() - (wide + 34) / 2;
                mG.sign(item, start + 12, r.centerY(), 24, EMERGENCY_INK);
                mG.left(item.label, start + 34, r.centerY(), 18, 700, EMERGENCY_INK,
                        r.width() - 80);
            } else {
                mG.round(r.left, r.top, r.right, r.bottom, 22,
                        pressed(item, item.isOn ? accent : TILE));
                final int ink = item.isOn ? accentInk : TEXT;
                mG.sign(item, r.centerX(), r.top + 31, 24, ink);
                mG.center(label(item), r.centerX(), r.bottom - 23, 13, 600, ink, r.width() - 10);
            }
        }
        mG.canvas().restore();
    }

    @Override
    boolean onDown(float x, float y, long now) {
        mDragging = false;
        mFromY = y;
        return super.onDown(x, y, now)
                || (y > mSheetTop && x > mX && x < mX + mSheetWidth);
    }

    @Override
    void onMove(float x, float y, long now) {
        // The sheet goes away the way it came
        if (!mDragging && y - mFromY > 14) {
            mDragging = true;
            super.onCancel(now);
        }
        if (mDragging) {
            mPull.set(Math.max(0, y - mFromY - 14));
        } else {
            super.onMove(x, y, now);
        }
    }

    @Override
    void onUp(float x, float y, long now) {
        if (!mDragging) {
            super.onUp(x, y, now);
        } else if (mPull.get(now) > 90) {
            mView.close();
        } else {
            mPull.go(0, now, 220, false);
        }
        mDragging = false;
    }

    @Override
    void onCancel(long now) {
        super.onCancel(now);
        if (mDragging) mPull.go(0, now, 220, false);
        mDragging = false;
    }
}
