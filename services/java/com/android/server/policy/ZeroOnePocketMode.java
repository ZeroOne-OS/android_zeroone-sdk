/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.policy;

import android.pocket.IPocketCallback;
import android.pocket.PocketManager;
import android.util.Log;

import com.android.server.policy.pocket.PocketLock;

/** Locks the touch screen while the phone is in a pocket. */
final class ZeroOnePocketMode {
    private static final String TAG = "ZeroOnePocketMode";
    private static final boolean DEBUG = false;

    private final PhoneWindowManager mPolicy;

    ZeroOnePocketMode(PhoneWindowManager policy) {
        mPolicy = policy;
    }

    PocketManager mPocketManager;
    PocketLock mPocketLock;

    boolean mPocketLockShowing;
    boolean mIsDeviceInPocket;

    final IPocketCallback mPocketCallback = new IPocketCallback.Stub() {

        @Override
        public void onStateChanged(boolean isDeviceInPocket, int reason) {
            boolean wasDeviceInPocket = mIsDeviceInPocket;
            if (reason == PocketManager.REASON_SENSOR) {
                mIsDeviceInPocket = isDeviceInPocket;
            } else {
                mIsDeviceInPocket = false;
            }
            if (wasDeviceInPocket != mIsDeviceInPocket) {
                handleDevicePocketStateChanged();
                //if (mKeyHandler != null) {
                    //mKeyHandler.setIsInPocket(mIsDeviceInPocket);
                //}
            }
        }

    };

    /**
     * Perform operations if needed on pocket mode state changed.
     * @see com.android.server.pocket.PocketService
     * @see PocketLock
     * @see this.mPocketCallback;
     * @author Carlo Savignano
     */
    private void handleDevicePocketStateChanged() {
        final boolean interactive = mPolicy.mPowerManager.isInteractive();
        if (mIsDeviceInPocket) {
            showPocketLock(interactive);
        } else {
            hidePocketLock(interactive);
        }
    }

    /**
     * Check if we can show pocket lock once requested.
     * @see com.android.server.pocket.PocketService
     * @see PocketLock
     * @see this.mPocketCallback;
     * @author Carlo Savignano
     */
    private void showPocketLock(boolean animate) {
        if (!mPolicy.mSystemReady || !mPolicy.mSystemBooted || !mPolicy.mKeyguardDrawnOnce
                || mPocketLock == null || mPocketLockShowing) {
            return;
        }

        if (mPolicy.mPowerManager.isInteractive() && !mPolicy.isKeyguardShowingAndNotOccluded()){
            return;
        }

        if (DEBUG) {
            Log.d(TAG, "showPocketLock, animate=" + animate);
        }

        mPocketLock.show(animate);
        mPocketLockShowing = true;

        mPocketManager.setPocketLockVisible(true);
    }

    /**
     * Check if we can hide pocket lock once requested.
     * @see com.android.server.pocket.PocketService
     * @see PocketLock
     * @see this.mPocketCallback;
     * @author Carlo Savignano
     */
    void hidePocketLock(boolean animate) {
        if (!mPolicy.mSystemReady || !mPolicy.mSystemBooted || !mPolicy.mKeyguardDrawnOnce
                || mPocketLock == null || !mPocketLockShowing) {
            return;
        }

        if (DEBUG) {
            Log.d(TAG, "hidePocketLock, animate=" + animate);
        }

        mPocketLock.hide(animate);
        mPocketLockShowing = false;

        mPocketManager.setPocketLockVisible(false);
    }
}
