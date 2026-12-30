/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.am;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;

/** Knows whether the screenshot gesture with three fingers is on. */
class SwipeToScreenshotObserver extends ContentObserver {
    private final Context mContext;
    private volatile boolean mEnabled;

    SwipeToScreenshotObserver(Handler handler, Context context) {
        super(handler);
        mContext = context;
    }

    void registerObserver() {
        mContext.getContentResolver().registerContentObserver(
                Settings.System.getUriFor(Settings.System.THREE_FINGER_GESTURE),
                false, this, UserHandle.USER_ALL);
        update();
    }

    boolean isEnabled() {
        return mEnabled;
    }

    private void update() {
        mEnabled = Settings.System.getIntForUser(mContext.getContentResolver(),
                Settings.System.THREE_FINGER_GESTURE, 0, UserHandle.USER_CURRENT) == 1;
    }

    @Override
    public void onChange(boolean selfChange) {
        update();
    }
}
