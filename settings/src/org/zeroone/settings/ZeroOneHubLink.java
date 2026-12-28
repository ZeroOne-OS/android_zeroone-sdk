/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.UserHandle;

import androidx.annotation.Nullable;

/** Opens ZeroOne Hub, which has the ZeroOne settings, at one of its pages (null: its home). */
public final class ZeroOneHubLink {
    public static final String ACTION = "org.zeroone.hub.OPEN";
    public static final String EXTRA_PAGE = "org.zeroone.hub.extra.PAGE";

    private ZeroOneHubLink() {}

    public static Intent intent(String page) {
        Intent intent = new Intent(ACTION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (page != null) intent.putExtra(EXTRA_PAGE, page);
        return intent;
    }

    /**
     * Opens the rules of one app, or null when the Hub does not list it: apps of another profile,
     * which its rules do not cover, and system packages without an icon.
     */
    @Nullable
    public static Intent appRules(Context context, @Nullable ApplicationInfo app) {
        if (app == null || !UserHandle.getUserHandleForUid(app.uid).isSystem()
                || context.getUserId() != UserHandle.USER_SYSTEM
                || (app.flags & ApplicationInfo.FLAG_INSTALLED) == 0) {
            return null;
        }
        PackageManager pm = context.getPackageManager();
        boolean listed = (app.flags & ApplicationInfo.FLAG_SYSTEM) == 0
                || pm.getLaunchIntentForPackage(app.packageName) != null;
        if (!listed) return null;
        Intent intent = intent("app_rules_app/" + app.packageName);
        return pm.resolveActivity(intent, 0) != null ? intent : null;
    }
}
