/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

/** A number on its way to another one. */
final class Tween {
    private float mFrom;
    private float mTo;
    private long mStart;
    private int mDuration;
    private boolean mSpringy;

    void set(float value) {
        mFrom = value;
        mTo = value;
        mDuration = 0;
    }

    void go(float to, long now, int duration, boolean springy) {
        mFrom = get(now);
        mTo = to;
        mStart = now;
        mDuration = duration;
        mSpringy = springy;
    }

    float get(long now) {
        if (!isMoving(now)) return mTo;
        final float t = (now - mStart) / (float) mDuration;
        return mFrom + (mTo - mFrom) * (mSpringy ? spring(t) : ease(t));
    }

    boolean isMoving(long now) {
        return now - mStart < mDuration;
    }

    /** Fast at first, slow at the end. */
    static float ease(float t) {
        final float left = 1 - Math.max(0, Math.min(1, t));
        return 1 - left * left * left;
    }

    /** A little too far, then back. */
    static float spring(float t) {
        final float left = Math.max(0, Math.min(1, t)) - 1;
        return 1 + left * left * (2.3f * left + 1.3f);
    }
}
