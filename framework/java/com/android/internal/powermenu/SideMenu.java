/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_GROUND;
import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_INK;
import static com.android.internal.powermenu.MenuGraphics.INK;
import static com.android.internal.powermenu.MenuGraphics.RED;
import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.List;

/** The items come out of the edge next to the power key, in a bow around it. */
final class SideMenu extends PowerMenuStyle {
    private static final float PITCH = 80;
    private static final float ROUND = 33;
    private static final int ENTER_MS = 500;
    private static final int STEP_MS = 40;
    private static final int MOST = 7;

    private final List<PowerMenuItem> mFirst = new ArrayList<>();
    private final List<PowerMenuItem> mSecond = new ArrayList<>();
    private final Paint mGround = new Paint();
    private boolean mOnSecond;
    private float mMiddle;
    /** When the list on the screen began to come in, or -1 while the menu itself does. */
    private long mListStart = -1;

    @Override
    protected void onItems() {
        // Restart is next to the key, so a screenshot goes above and the others below
        final List<PowerMenuItem> others = new ArrayList<>(mSmall);
        if (!others.isEmpty()) mFirst.add(others.remove(0));
        if (mOff != null) mFirst.add(mOff);
        if (mRestart != null) mFirst.add(mRestart);
        mFirst.addAll(limit(others, MOST - mFirst.size() - (mEmergency == null ? 0 : 1)));
        if (mEmergency != null) mFirst.add(mEmergency);

        mSecond.add(mView.back());
        if (mRestart != null) mSecond.add(mRestart);
        mSecond.addAll(limit(mAdvanced, MOST - mSecond.size()));
    }

    private List<PowerMenuItem> getItems() {
        return mOnSecond ? mSecond : mFirst;
    }

    private boolean isDoor(PowerMenuItem item) {
        return item == mRestart && !mOnSecond && !mAdvanced.isEmpty();
    }

    @Override
    protected void onLayout() {
        final List<PowerMenuItem> items = getItems();
        final float half = items.size() * PITCH / 2;
        final float key = mView.getKeyY();
        // As close to the key as the screen allows
        mMiddle = Math.max(half + 70, Math.min(mHeight - mInset - half - 30,
                key < 0 ? mTop + 341 : key));
        mTargets.clear();
        for (int i = 0; i < items.size(); i++) {
            final float y = mMiddle - half + PITCH * (i + 0.5f);
            mTargets.add(new Target(items.get(i))
                    .at(mWidth - 300, y - PITCH / 2, mWidth, y + PITCH / 2));
        }
        mGround.setShader(new LinearGradient(mWidth, 0, Math.max(0, mWidth - PAGE_WIDTH), 0,
                new int[] {0xEB040810, 0x9E040810, 0x00040810}, new float[] {0, 0.45f, 1},
                Shader.TileMode.CLAMP));
    }

    @Override
    int getEnterMs() {
        return ENTER_MS + MOST * STEP_MS;
    }

    @Override
    boolean isMoving(long now) {
        return mListStart >= 0 && now - mListStart < getEnterMs();
    }

    @Override
    void draw(long now, float shown) {
        mGround.setAlpha(Math.round(255 * Math.min(1, shown * 1.6f)));
        mG.canvas().drawRect(0, 0, mWidth, mHeight, mGround);
        mG.setAlpha(1);
        final float key = mView.getKeyY() < 0 ? mMiddle : mView.getKeyY();
        final float bar = 6 * Math.min(1, shown * 2);
        mG.round(mWidth - bar, key - 46, mWidth + 8, key + 46, 8, mView.getAccent());

        final float middle = (mTargets.size() - 1) / 2f;
        for (int i = 0; i < mTargets.size(); i++) {
            final Target target = mTargets.get(i);
            final float in;
            if (mListStart >= 0) {
                in = mView.isCalm() ? 1 : (now - mListStart - i * STEP_MS) / (float) ENTER_MS;
            } else {
                in = (shown * getEnterMs() - i * STEP_MS) / ENTER_MS;
            }
            final float off = middle == 0 ? 0 : (i - middle) / middle;
            final float margin = 20 + 36 * off * off;
            final float x = mWidth - margin - ROUND + 120 * (1 - Tween.spring(in));
            final float y = target.bounds.centerY();
            mG.setAlpha(in * 2);
            drawItem(target.item, x, y);
        }
    }

    private void drawItem(PowerMenuItem item, float x, float y) {
        int ground = 0x2EFFFFFF;
        int ink = WHITE;
        if (item == mOff) {
            ground = RED;
            ink = INK;
        } else if (item == mRestart || item.isOn) {
            ground = mView.getAccent();
            ink = INK;
        } else if (item == mEmergency) {
            ground = EMERGENCY_GROUND;
            ink = EMERGENCY_INK;
        }
        mG.circle(x, y, ROUND, pressed(item, ground));
        mG.sign(item, x, y, 28, ink);
        mG.right(label(item), x - ROUND - 14, y, 19, 600, WHITE, 190);
    }

    @Override
    boolean onDown(float x, float y, long now) {
        // The names of the items differ in width, so only the part near them counts
        return x > mWidth - 260 && super.onDown(x, y, now);
    }

    @Override
    protected void onTap(PowerMenuItem item, long now) {
        if (isDoor(item) || item.kind == PowerMenuItem.BACK) {
            mOnSecond = !mOnSecond;
            mListStart = now;
            onLayout();
            mView.onTargetsChanged();
        } else {
            super.onTap(item, now);
        }
    }
}
