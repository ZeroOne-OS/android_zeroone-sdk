/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.pm;

import android.annotation.Nullable;
import android.os.SystemProperties;

import java.io.File;

/** Installs and updates that ZeroOne OS refuses. */
final class ZeroOneInstallGuard {
    private ZeroOneInstallGuard() {
    }

    /**
     * Blocks Google Play Store from auto-installing or updating Tensor-only Pixel Camera
     * ({@code com.google.android.GoogleCamera}) when the device tree opts in via
     * {@code ro.zeroone.block_play_gcam=true}. Manual sideloading (e.g. Snapdragon GCam mods)
     * from non-Play-Store installers remains allowed.
     */
    static boolean shouldBlockPlayStorePixelCamera(
            @Nullable String packageName,
            @Nullable String installerPackageName,
            @Nullable String initiatingPackageName) {
        if (!"com.google.android.GoogleCamera".equals(packageName)) {
            return false;
        }
        if (!SystemProperties.getBoolean("ro.zeroone.block_play_gcam", false)) {
            return false;
        }
        return "com.android.vending".equals(installerPackageName)
                || "com.android.vending".equals(initiatingPackageName);
    }

    // ReVanced (vendor/revanced) bind-mounts a patched APK over these system apps. It only runs
    // while the system copy is in use: an update from a store replaces it with the stock app.
    private static final String PROP_REVANCED = "persist.sys.revan.mod";
    private static final String PROP_REVANCED_BLOCK_UPDATES = "persist.sys.revan.block_updates";

    private static final String[][] REVANCED_PATCHED_APKS = {
        {"com.google.android.youtube", "/product/etc/rv/YTPatched.apk"},
        {"com.google.android.apps.youtube.music", "/product/etc/rv/YTMusicPatched.apk"},
    };

    /**
     * Whether an install of {@code packageName} is refused because ReVanced patches it. Holds
     * while both ReVanced and its update guard are on in ZeroOne Hub ({@link #PROP_REVANCED}
     * and {@link #PROP_REVANCED_BLOCK_UPDATES}, each on unless false); turning either off lets
     * updates through again. ADB installs are never refused.
     */
    static boolean shouldBlockReVancedUpdate(@Nullable String packageName, boolean fromAdb) {
        if (packageName == null || fromAdb) {
            return false;
        }
        for (String[] entry : REVANCED_PATCHED_APKS) {
            if (entry[0].equals(packageName)) {
                return SystemProperties.getBoolean(PROP_REVANCED, true)
                        && SystemProperties.getBoolean(PROP_REVANCED_BLOCK_UPDATES, true)
                        && new File(entry[1]).isFile();
            }
        }
        return false;
    }
}
