/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import java.util.ArrayList;
import java.util.List;

/** A page in the color of the theme with large words. The word under the finger gets heavier. */
final class LettersMenu extends PowerMenuStyle {
    private static final float HEADER = 56;
    private static final int HOLD_MS = 600;
    private static final int LIGHT = 340;
    private static final int HEAVY = 900;
    private static final int MOST = 8;

    private final List<PowerMenuItem> mItems = new ArrayList<>();
    private float mHeaderTop;
    private float mSize;
    private PowerMenuItem mHeld;
    private long mSince;
    private PowerMenuItem mFading;
    private final Tween mFade = new Tween();

    @Override
    protected void onItems() {
        if (mOff != null) mItems.add(mOff);
        if (mRestart != null) mItems.add(mRestart);
        // There is room for a few, so what is needed every day comes first
        final List<PowerMenuItem> others = new ArrayList<>(mSmall);
        others.addAll(mAdvanced);
        mItems.addAll(limit(others, MOST - mItems.size() - (mEmergency == null ? 0 : 1)));
        if (mEmergency != null) mItems.add(mEmergency);
    }

    @Override
    protected void onLayout() {
        mHeaderTop = mHeight > 700 ? 64 : 24;
        final float top = mHeaderTop + HEADER;
        final float row = (mHeight - mInset - 20 - top) / Math.max(1, mItems.size());
        // One size for all words, which the longest one of them still fits with
        mSize = Math.min(51, row * 0.62f);
        for (PowerMenuItem item : mItems) {
            mSize = Math.min(mSize, mG.fit(item.label, 51, HEAVY, mWidth - 40));
        }
        mSize = Math.max(26, mSize);
        for (int i = 0; i < mItems.size(); i++) {
            mTargets.add(new Target(mItems.get(i))
                    .at(0, top + i * row, mWidth, top + (i + 1) * row));
        }
    }

    @Override
    int getEnterMs() {
        return 500;
    }

    private float getFill(PowerMenuItem item, long now) {
        if (mHeld == item) return Math.min(1, (now - mSince) / (float) HOLD_MS);
        return mFading == item ? mFade.get(now) : 0;
    }

    @Override
    boolean isMoving(long now) {
        return mHeld != null || mFade.isMoving(now);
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
        final int page = mView.getAccent();
        final int ink = MenuGraphics.inkOn(page);
        mG.setAlpha(1);
        mG.canvas().save();
        mG.canvas().translate(0, -mHeight * 1.02f * (1 - shown));
        mG.round(0, 0, mWidth, mHeight, 0, page);
        mG.left(mView.getTexts().holdFinger, 20, mHeaderTop + 24, 18, 600, ink, mWidth - 40);
        for (Target target : mTargets) {
            final float fill = getFill(target.item, now);
            final float top = target.bounds.top;
            final float bottom = target.bounds.bottom;
            mG.round(0, top, mWidth, top + 2, 0, ink);
            if (fill > 0) {
                mG.round(0, top, mWidth * fill, bottom, 0, MenuGraphics.withAlpha(ink, 0.16f));
            }
            // In steps, as each weight is a font of its own
            final int weight = LIGHT + Math.round((HEAVY - LIGHT) * fill / 40) * 40;
            mG.left(target.item.label, 20, (top + bottom) / 2, mSize, weight, ink, mWidth - 36);
        }
        if (!mTargets.isEmpty()) {
            final float end = mTargets.get(mTargets.size() - 1).bounds.bottom;
            mG.round(0, end, mWidth, end + 2, 0, ink);
        }
        mG.canvas().restore();
    }

    private void release(long now) {
        if (mHeld == null) return;
        mFade.set(getFill(mHeld, now));
        mFade.go(0, now, 180, false);
        mFading = mHeld;
        mHeld = null;
    }

    @Override
    boolean onDown(float x, float y, long now) {
        for (Target target : mTargets) {
            if (!target.bounds.contains(x, y)) continue;
            mHeld = target.item;
            mSince = now;
            return true;
        }
        return false;
    }

    @Override
    void onMove(float x, float y, long now) {
        for (Target target : mTargets) {
            if (target.item == mHeld && !target.bounds.contains(x, y)) release(now);
        }
    }

    @Override
    void onUp(float x, float y, long now) {
        release(now);
    }

    @Override
    void onCancel(long now) {
        release(now);
    }

    @Override
    void onSelect(PowerMenuItem item, long now) {
        mView.choose(item);
    }
}
