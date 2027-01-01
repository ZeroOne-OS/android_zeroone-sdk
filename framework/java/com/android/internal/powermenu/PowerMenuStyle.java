/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_GROUND;
import static com.android.internal.powermenu.MenuGraphics.EMERGENCY_INK;
import static com.android.internal.powermenu.MenuGraphics.GLASS;
import static com.android.internal.powermenu.MenuGraphics.INK;
import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.graphics.RectF;

import java.util.ArrayList;
import java.util.List;

/**
 * One look of the power menu: where things are, how they are drawn and what a finger does. It works
 * in dp on a page of 390 by 844 in the middle of the screen, which larger screens have room around.
 */
abstract class PowerMenuStyle {
    static final float PAGE_WIDTH = 390;
    static final float PAGE_HEIGHT = 844;

    private static final int COMPLETE_MS = 380;
    private static final float ROUND = 32;

    /** Something to tap. */
    static final class Target {
        final RectF bounds = new RectF();
        final PowerMenuItem item;

        Target(PowerMenuItem item) {
            this.item = item;
        }

        Target at(float left, float top, float right, float bottom) {
            bounds.set(left, top, right, bottom);
            return this;
        }
    }

    protected PowerMenuView mView;
    protected MenuGraphics mG;
    /** The size of the screen and where the page is on it. */
    protected float mWidth;
    protected float mHeight;
    protected float mLeft;
    protected float mTop;
    /** What the system bars cover at the bottom. */
    protected float mInset;

    @Nullable
    protected PowerMenuItem mOff;
    @Nullable
    protected PowerMenuItem mRestart;
    @Nullable
    protected PowerMenuItem mEmergency;
    protected final List<PowerMenuItem> mAdvanced = new ArrayList<>();
    /** What is neither of those, in the order of the user. */
    protected final List<PowerMenuItem> mSmall = new ArrayList<>();
    protected final List<Target> mTargets = new ArrayList<>();

    private PowerMenuItem mPressed;
    private PowerMenuItem mAsking;

    final void attach(PowerMenuView view, MenuGraphics graphics, List<PowerMenuItem> items) {
        mView = view;
        mG = graphics;
        for (PowerMenuItem item : items) {
            if (item.kind == PowerMenuItem.POWER_OFF && mOff == null) {
                mOff = item;
            } else if (item.kind == PowerMenuItem.RESTART && mRestart == null) {
                mRestart = item;
            } else if (item.kind == PowerMenuItem.EMERGENCY && mEmergency == null) {
                mEmergency = item;
            } else if (item.isAdvanced()) {
                mAdvanced.add(item);
            } else {
                mSmall.add(item);
            }
        }
        onItems();
    }

    final void setSize(float width, float height, float inset) {
        mWidth = width;
        mHeight = height;
        mInset = inset;
        mLeft = (width - PAGE_WIDTH) / 2;
        mTop = (height - PAGE_HEIGHT) / 2;
        mTargets.clear();
        onLayout();
    }

    /** The items are known now. */
    protected void onItems() {}

    /** Fills {@link #mTargets}. */
    protected abstract void onLayout();

    /** @param shown how much of the menu has come in, from 0 to 1 */
    abstract void draw(long now, float shown);

    /** How long the menu takes to come in. */
    int getEnterMs() {
        return COMPLETE_MS;
    }

    /** Whether the next picture looks different from this one. */
    boolean isMoving(long now) {
        return false;
    }

    /** How many milliseconds the next picture can wait while the style {@link #isMoving}. */
    int getPause() {
        return 0;
    }

    /** Called with every picture, for what happens by itself after a while. */
    void onFrame(long now) {}

    // --- Fingers -------------------------------------------------------------------------------

    /** @return whether the finger is on something, otherwise it closes the menu */
    boolean onDown(float x, float y, long now) {
        final Target target = find(x, y);
        mPressed = target == null ? null : target.item;
        return target != null;
    }

    void onMove(float x, float y, long now) {
        if (mPressed == null) return;
        final Target target = find(x, y);
        if (target == null || target.item != mPressed) mPressed = null;
    }

    void onUp(float x, float y, long now) {
        final PowerMenuItem pressed = mPressed;
        mPressed = null;
        if (pressed != null) onTap(pressed, now);
    }

    void onCancel(long now) {
        mPressed = null;
    }

    /** The item whose long press would be next, or null. */
    @Nullable
    PowerMenuItem getLongPressItem() {
        return mPressed != null && mPressed.hasLongPress ? mPressed : null;
    }

    protected void onTap(PowerMenuItem item, long now) {
        if (mView.getLook().confirm && item.isInterrupting() && mAsking != item) {
            mAsking = item;
            mView.tick();
            return;
        }
        mAsking = null;
        mView.choose(item);
    }

    /** What a screen reader does with an item, without a gesture. */
    void onSelect(PowerMenuItem item, long now) {
        onTap(item, now);
    }

    @Nullable
    private Target find(float x, float y) {
        for (int i = mTargets.size() - 1; i >= 0; i--) {
            if (mTargets.get(i).bounds.contains(x, y)) return mTargets.get(i);
        }
        return null;
    }

    // --- Shared pieces -------------------------------------------------------------------------

    protected boolean isPressed(PowerMenuItem item) {
        return mPressed == item;
    }

    protected String label(PowerMenuItem item) {
        return mAsking == item ? mView.getTexts().sure : item.label;
    }

    /** The color of a button, a little lighter under the finger. */
    protected int pressed(PowerMenuItem item, int color) {
        if (!isPressed(item)) return color;
        return (color >>> 24) < 0xFF
                ? MenuGraphics.withAlpha(color, Math.min(1, (color >>> 24) / 255f + 0.14f))
                : MenuGraphics.mix(color, WHITE, 0.25f);
    }

    /** As many of the items as there is room for, and a way to the others. */
    protected List<PowerMenuItem> limit(@NonNull List<PowerMenuItem> items, int room) {
        if (items.size() <= room) return new ArrayList<>(items);
        final List<PowerMenuItem> shown = new ArrayList<>(items.subList(0, room - 1));
        shown.add(mView.more(items.subList(room - 1, items.size())));
        return shown;
    }

    /** The small items and the emergency call, which always has a place. */
    protected List<PowerMenuItem> limitSmall(int room) {
        final List<PowerMenuItem> shown = limit(mSmall, mEmergency == null ? room : room - 1);
        if (mEmergency != null) shown.add(mEmergency);
        return shown;
    }

    /** Puts round buttons with a name below them next to each other. */
    protected void layoutRounds(List<PowerMenuItem> items, float top) {
        if (items.isEmpty()) return;
        final float pitch = Math.min(104, 374f / items.size());
        float x = mWidth / 2 - pitch * items.size() / 2;
        for (PowerMenuItem item : items) {
            mTargets.add(new Target(item).at(x, top - 6, x + pitch, top + 92));
            x += pitch;
        }
    }

    protected void drawRound(Target target) {
        final PowerMenuItem item = target.item;
        final float x = target.bounds.centerX();
        final float y = target.bounds.top + 6 + ROUND;
        final boolean emergency = item.kind == PowerMenuItem.EMERGENCY;
        final int ground = emergency ? EMERGENCY_GROUND : item.isOn ? mView.getAccent() : GLASS;
        mG.circle(x, y, ROUND, pressed(item, ground));
        mG.sign(item, x, y, 26, emergency ? EMERGENCY_INK : item.isOn ? INK : WHITE);
        mG.center(label(item), x, y + ROUND + 17, 14, 500, WHITE, target.bounds.width() - 6);
    }

    /** Puts pills with a name next to each other. */
    protected void layoutPills(List<PowerMenuItem> items, float top) {
        if (items.isEmpty()) return;
        final float gap = 6;
        final float width = Math.min(130, (358 - gap * (items.size() - 1)) / items.size());
        float x = mWidth / 2 - (width * items.size() + gap * (items.size() - 1)) / 2;
        for (PowerMenuItem item : items) {
            mTargets.add(new Target(item).at(x, top, x + width, top + 48));
            x += width + gap;
        }
    }

    protected void drawPill(Target target) {
        final RectF r = target.bounds;
        mG.round(r.left, r.top, r.right, r.bottom, 24, pressed(target.item, GLASS));
        mG.center(label(target.item), r.centerX(), r.centerY(), 14, 600, WHITE, r.width() - 12);
    }
}
