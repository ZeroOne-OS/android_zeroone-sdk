/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.graphics.fonts;

import android.annotation.Nullable;
import android.system.Os;
import android.system.OsConstants;
import android.util.Slog;

import com.android.internal.security.VerityUtils;

import java.io.File;
import java.io.IOException;

/**
 * Asks the kernel whether fs-verity works for fonts, on devices whose first Android is too old to
 * tell. Used with the lock of the font directory held.
 */
final class FontVerityProbe {
    private static final String TAG = "FontVerityProbe";

    private final String mFontFilesDir;

    FontVerityProbe(String fontFilesDir) {
        mFontFilesDir = fontFilesDir;
    }

    /** Prefix of the throwaway file used to test fs-verity. Must stay out of font loading. */
    private static final String FSVERITY_PROBE_PREFIX = ".fsverity_probe";

    /**
     * Definite fs-verity probe result for {@link #mFontFilesDir} on devices that shipped
     * before Android 11. Null until the probe can determine support.
     */
    @Nullable
    private Boolean mFontDirFsverityAvailable;

    /** Whether the file system of the font directory can do fs-verity. */
    boolean isAvailable() {
        if (VerityUtils.isFsVeritySupported()) return true;
        if (mFontDirFsverityAvailable != null) return mFontDirFsverityAvailable;
        Boolean probed = probeFontDirFsverity();
        if (probed != null) {
            mFontDirFsverityAvailable = probed;
            Slog.i(TAG, "fs-verity on " + mFontFilesDir + " is "
                    + (probed ? "supported" : "not supported"));
        }
        return Boolean.TRUE.equals(probed);
    }

    /**
     * Enables fs-verity on a throwaway file in the font directory.
     *
     * @return {@code TRUE} or {@code FALSE} when support is known, or {@code null} when the
     *         directory could not be tested
     */
    @Nullable
    private Boolean probeFontDirFsverity() {
        File dir = new File(mFontFilesDir);
        if (!dir.isDirectory() && !dir.mkdirs()) {
            Slog.w(TAG, "Font directory is not available for fs-verity probe: " + dir);
            return null;
        }
        if (!deleteFsverityProbes(dir)) return null;
        File probe = null;
        try {
            probe = File.createTempFile(FSVERITY_PROBE_PREFIX, null, dir);
            int errno = VerityUtils.enableFsverity(probe.getAbsolutePath());
            if (errno == 0) {
                return deleteFsverityProbes(dir) ? Boolean.TRUE : null;
            }
            if (errno == OsConstants.EOPNOTSUPP || errno == OsConstants.ENOTTY
                    || errno == OsConstants.ENOSYS) {
                Slog.i(TAG, "fs-verity is not supported on " + dir + ": " + Os.strerror(errno));
                deleteFsverityProbes(dir);
                return Boolean.FALSE;
            }
            Slog.w(TAG, "fs-verity probe failed on " + dir + ": " + Os.strerror(errno));
            deleteFsverityProbes(dir);
            return null;
        } catch (IOException e) {
            Slog.w(TAG, "Unable to probe fs-verity in " + dir, e);
            if (probe != null) deleteFsverityProbes(dir);
            return null;
        }
    }

    /** Returns whether every probe file was removed. A leftover aborts font loading. */
    private static boolean deleteFsverityProbes(File dir) {
        File[] probes = dir.listFiles((unused, name) -> name.startsWith(FSVERITY_PROBE_PREFIX));
        if (probes == null) return false;
        boolean removed = true;
        for (File probe : probes) {
            if (probe.exists() && !probe.delete()) {
                Slog.w(TAG, "Failed to delete fs-verity probe " + probe);
                removed = false;
            }
        }
        return removed;
    }
}
