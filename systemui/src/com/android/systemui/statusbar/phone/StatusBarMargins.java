/*
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone;

import android.content.ContentResolver;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.MathUtils;
import android.view.View;

/**
 * The margins of the status bar that the user adds to those of the device, for screens with very
 * round corners. All are in pixels.
 */
final class StatusBarMargins {
    private static final int MAX_SIDE_DP = 40;
    private static final int MAX_TOP_DP = 16;

    private final View mView;
    private final Runnable mOnChanged;

    private int mStartDp;
    private int mEndDp;
    private int mTopDp;

    /** Calls {@code onChanged} while the view is on the screen and a margin has changed. */
    StatusBarMargins(View view, Runnable onChanged) {
        mView = view;
        mOnChanged = onChanged;
        read();

        final ContentObserver observer = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                update();
            }
        };
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                final ContentResolver resolver = mView.getContext().getContentResolver();
                for (String key : new String[] {
                        Settings.System.STATUS_BAR_MARGIN_START,
                        Settings.System.STATUS_BAR_MARGIN_END,
                        Settings.System.STATUS_BAR_MARGIN_TOP }) {
                    resolver.registerContentObserver(Settings.System.getUriFor(key),
                            false /* notifyForDescendants */, observer, UserHandle.USER_ALL);
                }
                update();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                mView.getContext().getContentResolver().unregisterContentObserver(observer);
            }
        });
    }

    int getStart() {
        return toPixels(mStartDp);
    }

    int getEnd() {
        return toPixels(mEndDp);
    }

    int getTop() {
        return toPixels(mTopDp);
    }

    private void update() {
        final int start = mStartDp;
        final int end = mEndDp;
        final int top = mTopDp;
        read();
        if (start != mStartDp || end != mEndDp || top != mTopDp) {
            mOnChanged.run();
        }
    }

    private void read() {
        mStartDp = read(Settings.System.STATUS_BAR_MARGIN_START, MAX_SIDE_DP);
        mEndDp = read(Settings.System.STATUS_BAR_MARGIN_END, MAX_SIDE_DP);
        mTopDp = read(Settings.System.STATUS_BAR_MARGIN_TOP, MAX_TOP_DP);
    }

    private int read(String key, int max) {
        return MathUtils.constrain(Settings.System.getIntForUser(
                mView.getContext().getContentResolver(), key, 0, UserHandle.USER_CURRENT), 0, max);
    }

    // With the density of now: it can change while the view stays
    private int toPixels(int dp) {
        return Math.round(dp * mView.getResources().getDisplayMetrics().density);
    }
}
