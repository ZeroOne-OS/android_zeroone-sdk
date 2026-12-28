/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.applications.appinfo;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.text.TextUtils;

import androidx.preference.Preference;

import com.android.settings.core.BasePreferenceController;

import org.zeroone.settings.ZeroOneHubLink;

/** Opens the rules of this app (network, sensors, autostart, refresh rate) in ZeroOne Hub. */
public class ZeroOneAppRulesPreferenceController extends BasePreferenceController {
    private String mPackageName;

    public ZeroOneAppRulesPreferenceController(Context context, String key) {
        super(context, key);
    }

    public void setPackageName(String packageName) {
        mPackageName = packageName;
    }

    private Intent getIntent() {
        if (TextUtils.isEmpty(mPackageName)) return null;
        try {
            return ZeroOneHubLink.appRules(mContext,
                    mContext.getPackageManager().getApplicationInfo(mPackageName, 0));
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    @Override
    public int getAvailabilityStatus() {
        return getIntent() != null ? AVAILABLE : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public boolean handlePreferenceTreeClick(Preference preference) {
        if (!TextUtils.equals(preference.getKey(), getPreferenceKey())) return false;
        final Intent intent = getIntent();
        if (intent != null) mContext.startActivity(intent);
        return true;
    }
}
