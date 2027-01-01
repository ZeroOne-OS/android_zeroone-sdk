/*
 * SPDX-FileCopyrightText: 2026 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.policy;

import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.InputDevice;
import android.view.KeyCharacterMap;
import android.view.KeyEvent;

import org.lineageos.internal.util.DeviceKeysConstants.Action;

/**
 * The actions of the gestures that are not keys: shaking the phone and swiping with three fingers.
 * An action is stored as the number that {@link Action} of the hardware buttons has.
 */
final class ZeroOneGestureActions {
    private final PhoneWindowManager mPolicy;

    ZeroOneGestureActions(PhoneWindowManager policy) {
        mPolicy = policy;
    }

    /** Runs the action that is stored at the key, if it is not "nothing". */
    void perform(String key, Action fallback, String reason) {
        final Action action = Action.fromIntSafe(Settings.System.getIntForUser(
                mPolicy.mContext.getContentResolver(), key, fallback.ordinal(),
                UserHandle.USER_CURRENT));
        // In a pocket nothing may happen by itself
        if (action == Action.NOTHING || mPolicy.mPocketMode.mPocketLockShowing
                || (mPolicy.keyguardOn() && !worksWhenLocked(action))) {
            return;
        }
        final long now = SystemClock.uptimeMillis();
        mPolicy.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, reason);
        mPolicy.performKeyAction(action, new KeyEvent(now, now, KeyEvent.ACTION_DOWN,
                KeyEvent.KEYCODE_UNKNOWN, 0, 0, KeyCharacterMap.VIRTUAL_KEYBOARD, 0,
                KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_TOUCHSCREEN));
    }

    /** A gesture on the lock screen must not touch what is behind it. */
    private static boolean worksWhenLocked(Action action) {
        return switch (action) {
            case LAUNCH_CAMERA, SLEEP, PLAY_PAUSE_MUSIC, SCREENSHOT, TORCH, VOLUME_PANEL,
                    RINGER_MODES -> true;
            default -> false;
        };
    }
}
