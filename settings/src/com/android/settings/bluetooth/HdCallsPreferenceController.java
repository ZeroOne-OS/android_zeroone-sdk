/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.bluetooth;

import android.content.Context;
import android.media.AudioManager;
import android.os.SystemProperties;
import android.util.Log;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.TogglePreferenceController;

/**
 * Offers the 32 kHz call codecs, LC3 and aptX Voice, to Bluetooth earbuds. Only init may set the
 * properties of the Bluetooth stack, so it copies the choice (init.lineage-system_ext.rc). The stack
 * tells earbuds what it can do when it starts, so a change counts from the next start on.
 */
public class HdCallsPreferenceController extends TogglePreferenceController {
    private static final String TAG = "HdCallsPrefController";
    // Set by IS_DEVICE_SUPPORT_BLUETOOTH_HD_CALLS in the device tree
    private static final String PROP_SUPPORTED = "ro.zeroone.bluetooth_hd_calls.supported";
    private static final String PROPERTY = "persist.sys.zeroone.bt_hd_calls";

    private final AudioManager mAudioManager;

    public HdCallsPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
        mAudioManager = context.getSystemService(AudioManager.class);
    }

    @Override
    public int getAvailabilityStatus() {
        return SystemProperties.getBoolean(PROP_SUPPORTED, false)
                ? AVAILABLE
                : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean isChecked() {
        return SystemProperties.getBoolean(PROPERTY, false);
    }

    @Override
    public boolean setChecked(boolean isChecked) {
        // The stack reads the properties during a call too
        if (isInCall()) {
            return false;
        }
        try {
            SystemProperties.set(PROPERTY, Boolean.toString(isChecked));
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to set " + PROPERTY, e);
            return false;
        }
        return true;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        final boolean inCall = isInCall();
        preference.setEnabled(!inCall);
        preference.setSummary(inCall
                ? R.string.zeroone_bluetooth_hd_calls_in_call
                : R.string.zeroone_bluetooth_hd_calls_summary);
    }

    @Override
    public int getSliceHighlightMenuRes() {
        return R.string.menu_key_connected_devices;
    }

    /** Also true for calls of apps such as WhatsApp. */
    private boolean isInCall() {
        return mAudioManager != null && mAudioManager.getMode() != AudioManager.MODE_NORMAL;
    }
}
