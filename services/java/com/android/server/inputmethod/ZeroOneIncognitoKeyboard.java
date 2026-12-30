/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.inputmethod;

import android.annotation.Nullable;
import android.content.Context;
import android.database.ContentObserver;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.ArraySet;
import android.view.inputmethod.EditorInfo;

/** Asks the keyboard not to learn in the apps that were chosen in ZeroOne Hub. */
final class ZeroOneIncognitoKeyboard {
    private final Context mContext;

    ZeroOneIncognitoKeyboard(Context context) {
        mContext = context;
    }

    private volatile boolean mZeroOneIncognitoInit;
    private volatile java.util.Set<String> mZeroOneIncognitoPkgs = java.util.Collections.emptySet();

    void applyLocked(@Nullable EditorInfo editorInfo) {
        if (editorInfo == null || TextUtils.isEmpty(editorInfo.packageName)) return;
        if (!mZeroOneIncognitoInit && mContext != null) {
            mZeroOneIncognitoInit = true;
            reloadZeroOneIncognitoPkgs();
            try {
                mContext.getContentResolver().registerContentObserver(
                        Settings.System.getUriFor(Settings.System.ZEROONE_INCOGNITO_IME_PACKAGES),
                        false,
                        new ContentObserver(com.android.internal.os.BackgroundThread.getHandler()) {
                            @Override
                            public void onChange(boolean selfChange) {
                                reloadZeroOneIncognitoPkgs();
                            }
                        },
                        UserHandle.USER_ALL);
            } catch (Throwable ignored) {
            }
        }
        if (mZeroOneIncognitoPkgs.contains(editorInfo.packageName)) {
            editorInfo.imeOptions |= EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING;
        }
    }

    private void reloadZeroOneIncognitoPkgs() {
        try {
            String raw = Settings.System.getStringForUser(
                    mContext.getContentResolver(),
                    Settings.System.ZEROONE_INCOGNITO_IME_PACKAGES,
                    UserHandle.USER_CURRENT);
            if (TextUtils.isEmpty(raw)) {
                mZeroOneIncognitoPkgs = java.util.Collections.emptySet();
            } else {
                ArraySet<String> set = new ArraySet<>();
                for (String token : raw.split(",")) {
                    String pkg = token.trim();
                    if (!pkg.isEmpty()) set.add(pkg);
                }
                mZeroOneIncognitoPkgs = set;
            }
        } catch (Throwable ignored) {
        }
    }
}
