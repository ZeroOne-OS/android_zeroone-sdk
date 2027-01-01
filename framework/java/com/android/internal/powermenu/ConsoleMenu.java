/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.SOFT_RED;

import android.graphics.RectF;
import android.os.Build;

import java.util.ArrayList;
import java.util.List;

/** A console with the commands for everything. It types the chosen one, then runs it. */
final class ConsoleMenu extends PowerMenuStyle {
    private static final int GROUND = 0xFF07090C;
    private static final int TEXT = 0xFFE9EDF3;
    private static final int COMMAND = 0xFF8F99A8;
    private static final int LETTER_MS = 32;
    private static final int RUN_MS = 320;
    private static final int BLINK_MS = 550;
    private static final int MOST = 12;

    private final List<PowerMenuItem> mItems = new ArrayList<>();
    private float mPromptY;
    private PowerMenuItem mTyped;
    private long mSince;
    private MenuGraphics mMono;

    @Override
    protected void onItems() {
        mMono = mView.createMonoGraphics();
        if (mOff != null) mItems.add(mOff);
        if (mRestart != null) mItems.add(mRestart);
        final List<PowerMenuItem> others = new ArrayList<>(mAdvanced);
        others.addAll(mSmall);
        mItems.addAll(limit(others, MOST - mItems.size() - (mEmergency == null ? 0 : 1)));
        if (mEmergency != null) mItems.add(mEmergency);
    }

    @Override
    protected void onLayout() {
        mPromptY = mHeight > 700 ? 88 : 40;
        final float top = mPromptY + 32;
        final float room = mHeight - mInset - top - 70;
        final float row = Math.min(54, room / Math.max(1, mItems.size()));
        for (int i = 0; i < mItems.size(); i++) {
            mTargets.add(new Target(mItems.get(i))
                    .at(mLeft + 14, top + i * row, mLeft + PAGE_WIDTH - 14, top + (i + 1) * row));
        }
    }

    private static String getCommand(PowerMenuItem item) {
        switch (item.kind) {
            case PowerMenuItem.POWER_OFF: return "reboot -p";
            case PowerMenuItem.RESTART: return "reboot";
            case PowerMenuItem.RECOVERY: return "reboot recovery";
            case PowerMenuItem.BOOTLOADER: return "reboot bootloader";
            case PowerMenuItem.FASTBOOT: return "reboot fastboot";
            case PowerMenuItem.DOWNLOAD: return "reboot download";
            case PowerMenuItem.SYSTEM_UI: return "pkill systemui";
            case PowerMenuItem.SCREENSHOT: return "screencap -p";
            case PowerMenuItem.LOCK: return "input keyevent 223";
            case PowerMenuItem.USERS: return "am switch-user";
            case PowerMenuItem.AIRPLANE: return "airplane-mode";
            case PowerMenuItem.EMERGENCY: return "sos";
            case PowerMenuItem.MORE: return "help";
            default: return "run";
        }
    }

    @Override
    boolean isMoving(long now) {
        // The cursor blinks as long as the menu is there
        return true;
    }

    @Override
    int getPause() {
        return mTyped == null ? BLINK_MS : 0;
    }

    @Override
    void onFrame(long now) {
        if (mTyped == null) return;
        final int typing = getCommand(mTyped).length() * LETTER_MS;
        if (now - mSince < (mView.isCalm() ? 0 : typing + RUN_MS)) return;
        final PowerMenuItem item = mTyped;
        mTyped = null;
        mView.choose(item);
    }

    @Override
    void draw(long now, float shown) {
        mMono.start(mG.canvas());
        mMono.setAlpha(shown);
        final int accent = mView.getAccent();
        mMono.round(0, 0, mWidth, mHeight, 0, GROUND);
        final float left = mLeft + 28;
        final String prompt = Build.DEVICE + ":/ $ ";
        final float wide = mMono.width(prompt, 17, 400);
        mMono.left(prompt, left, mPromptY, 17, 400, accent, 260);
        mMono.left("power", left + wide, mPromptY, 17, 400, TEXT, 80);

        float end = mPromptY;
        for (int i = 0; i < mTargets.size(); i++) {
            final PowerMenuItem item = mTargets.get(i).item;
            final RectF r = mTargets.get(i).bounds;
            final boolean active = item == mTyped || isPressed(item);
            if (active) mMono.round(r.left, r.top + 1, r.right, r.bottom - 1, 6, accent);
            final int ink = active ? MenuGraphics.inkOn(accent)
                    : item == mOff || item == mEmergency ? SOFT_RED : TEXT;
            final String number = Integer.toString(i + 1);
            mMono.left(number, r.left + 14, r.centerY(), 17, 400,
                    MenuGraphics.withAlpha(ink, 0.62f), 30);
            final String command = getCommand(item);
            final float room = mMono.width(command, 13, 400);
            mMono.right(command, r.right - 14, r.centerY(), 13, 400, active ? ink : COMMAND,
                    room + 2);
            mMono.left(item.label, r.left + 46, r.centerY(), 17, 500, ink,
                    r.width() - 72 - room);
            end = r.bottom;
        }

        final float y = end + 38;
        mMono.left(prompt, left, y, 17, 400, accent, 260);
        float x = left + wide;
        if (mTyped != null) {
            final String command = getCommand(mTyped);
            final int letters = mView.isCalm() ? command.length()
                    : (int) Math.min(command.length(), (now - mSince) / LETTER_MS + 1);
            final String typed = command.substring(0, letters);
            mMono.left(typed, x, y, 17, 400, TEXT, 240);
            x += mMono.width(typed, 17, 400) + 1;
        }
        if (mTyped != null || (now / BLINK_MS) % 2 == 0) {
            mMono.round(x, y - 10, x + 10, y + 10, 0, accent);
        }
    }

    @Override
    boolean onDown(float x, float y, long now) {
        // One command at a time
        return mTyped != null || super.onDown(x, y, now);
    }

    @Override
    protected void onTap(PowerMenuItem item, long now) {
        if (mTyped != null) return;
        mTyped = item;
        mSince = now;
    }

    @Override
    void onSelect(PowerMenuItem item, long now) {
        mView.choose(item);
    }
}
