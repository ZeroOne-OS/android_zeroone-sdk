/*
 * SPDX-FileCopyrightText: 2026 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.policy;

import android.content.Intent;
import android.hardware.display.AmbientDisplayConfiguration;
import android.os.PowerManager;
import android.os.UserHandle;
import android.view.Display;
import android.view.KeyEvent;

import com.android.server.FgThread;

import java.util.function.BooleanSupplier;

/**
 * Shows the ambient display for a double tap on the dark screen, on a device whose touchscreen
 * reports that double tap as KEYCODE_WAKEUP and not with a sensor.
 */
final class ZeroOneDoubleTapPulse {
    /** Received by DozeTriggers of SystemUI, which checks the proximity sensor as well. */
    private static final String ACTION_PULSE = "com.android.systemui.doze.pulse";
    private static final String SYSTEMUI_PACKAGE = "com.android.systemui";

    /** Until SystemUI has the broadcast and holds a wake lock of its own. */
    private static final long WAKE_LOCK_TIMEOUT_MS = 1000;

    private final PhoneWindowManager mPolicy;
    private AmbientDisplayConfiguration mConfig;
    private PowerManager.WakeLock mWakeLock;
    // The key that is down has shown the ambient display, so letting it go does not wake either.
    private boolean mPulsed;

    ZeroOneDoubleTapPulse(PhoneWindowManager policy) {
        mPolicy = policy;
    }

    /**
     * Handles KEYCODE_WAKEUP.
     *
     * @param dozing asked only when everything else fits
     * @return true if the key must not wake the device
     */
    boolean onWakeUpKey(KeyEvent event, boolean interactive, boolean injected,
            BooleanSupplier dozing) {
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            // With the ambient display already on the screen, the double tap wakes the device. It
            // does so as well when nothing dozes, as nothing would show the ambient display then.
            mPulsed = !interactive && !injected
                    && Display.isOffState(mPolicy.mDefaultDisplay.getState())
                    && isEnabled() && dozing.getAsBoolean();
            if (mPulsed) {
                pulse();
            }
        }
        return mPulsed;
    }

    private boolean isEnabled() {
        if (mConfig == null) {
            mConfig = new AmbientDisplayConfiguration(mPolicy.mContext);
        }
        return mConfig.pulseOnDoubleTapWakeKeyEnabled(UserHandle.USER_CURRENT);
    }

    private void pulse() {
        if (mWakeLock == null) {
            mWakeLock = mPolicy.mPowerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,
                    "ZeroOneDoubleTapPulse");
            mWakeLock.setReferenceCounted(false);
        }
        mWakeLock.acquire(WAKE_LOCK_TIMEOUT_MS);
        FgThread.getHandler().post(() -> mPolicy.mContext.sendBroadcastAsUser(new Intent(ACTION_PULSE)
                .setPackage(SYSTEMUI_PACKAGE)
                .addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_FOREGROUND),
                UserHandle.SYSTEM));
    }
}
