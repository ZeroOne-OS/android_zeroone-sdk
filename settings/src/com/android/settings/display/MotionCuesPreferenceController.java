/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.display;

import android.content.Context;
import android.provider.Settings;
import android.text.TextUtils;

import androidx.preference.Preference;

import com.android.settings.R;
import com.android.settings.core.BasePreferenceController;

import org.zeroone.settings.ZeroOneHubLink;

/**
 * Shortcut in Settings -> Display that opens ZeroOne Motion Cues (anti-motion sickness vehicle
 * cues) directly inside ZeroOne Hub.
 */
public class MotionCuesPreferenceController extends BasePreferenceController {

    private static final String KEY_ENABLED = "zeroone_motion_cues_enabled";

    public MotionCuesPreferenceController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE;
    }

    @Override
    public CharSequence getSummary() {
        boolean on = Settings.System.getInt(mContext.getContentResolver(), KEY_ENABLED, 0) == 1;
        if (on) {
            return mContext.getString(R.string.zeroone_state_on);
        }
        return mContext.getString(R.string.zeroone_motion_cues_summary);
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (TextUtils.equals(preference.getKey(), getPreferenceKey())) {
            mContext.startActivity(ZeroOneHubLink.intent("motion_cues"));
            return true;
        }
        return super.handlePreferenceTreeClick(preference);
    }
}
