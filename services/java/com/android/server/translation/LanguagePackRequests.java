/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.translation;

import static android.view.translation.TranslationManager.STATUS_SYNC_CALL_FAIL;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.icu.util.ULocale;
import android.net.ConnectivityManager;
import android.net.Network;
import android.os.Binder;
import android.os.Bundle;
import android.os.RemoteException;
import android.os.SystemClock;
import android.os.UserHandle;
import android.util.ArrayMap;
import android.util.Slog;
import android.view.translation.TranslationContext;
import android.view.translation.TranslationSpec;

import com.android.internal.annotations.GuardedBy;
import com.android.internal.os.IResultReceiver;

/** Downloads the languages that the on-device translation asks for and does not have. */
public final class LanguagePackRequests {
    private static final String TAG = "LanguagePackRequests";


    /**
     * Android System Intelligence reports a language pair as on-device while TranslateKit still
     * has a package in that pair outside the ENABLED state. Session creation does not download
     * it. The downloader is a non-exported receiver, so only the system process can reach it.
     */
    private static final String AI_TRANSLATE_PACKAGE = "com.google.android.as";

    private static final String AI_TRANSLATE_DOWNLOAD_RECEIVER =
            "com.google.android.apps.miphone.aiai.translate.settings.settingsui."
                    + "AutoTranslateFirstTimeUseIntentReceiver";

    private static final String AI_TRANSLATE_DOWNLOAD_ACTION =
            "com.google.android.apps.miphone.aiai.translate.DOWNLOAD_NOW";
    private static final long LANGUAGE_PACK_REQUEST_INTERVAL_MS = 10 * 60 * 1000L;

    private final Object mLanguagePackRequestsLock = new Object();

    @GuardedBy("mLanguagePackRequestsLock")
    private final ArrayMap<String, Long> mLanguagePackRequests = new ArrayMap<>();

    /**
     * When Android System Intelligence refuses the session, ask it to download the pair. The
     * receiver is not exported, and this process is the one ActivityManager allows through.
     */
    public IResultReceiver watch(@Nullable Context context, int userId,
            @Nullable String serviceName, @NonNull TranslationContext translationContext,
            @NonNull IResultReceiver resultReceiver) {
        final ComponentName service = serviceName == null
                ? null : ComponentName.unflattenFromString(serviceName);
        if (service == null || !AI_TRANSLATE_PACKAGE.equals(service.getPackageName())) {
            return resultReceiver;
        }
        return new IResultReceiver.Stub() {
            @Override
            public void send(int resultCode, Bundle resultData) throws RemoteException {
                if (resultCode == STATUS_SYNC_CALL_FAIL) {
                    requestLanguagePackDownload(context, translationContext, userId);
                }
                resultReceiver.send(resultCode, resultData);
            }
        };
    }

    private void requestLanguagePackDownload(@Nullable Context context,
            @NonNull TranslationContext translationContext, int userId) {
        final String source = packLanguage(translationContext.getSourceSpec());
        final String target = packLanguage(translationContext.getTargetSpec());
        if (source == null || target == null || source.equals(target)) {
            return;
        }
        if (context == null) {
            return;
        }
        final ConnectivityManager connectivity =
                context.getSystemService(ConnectivityManager.class);
        final Network network = connectivity == null ? null : connectivity.getActiveNetwork();
        if (network == null) {
            return;
        }
        final String key = source + "\0" + target;
        final long now = SystemClock.elapsedRealtime();
        synchronized (mLanguagePackRequestsLock) {
            final Long previous = mLanguagePackRequests.get(key);
            if (previous != null && now - previous < LANGUAGE_PACK_REQUEST_INTERVAL_MS) {
                return;
            }
            mLanguagePackRequests.put(key, now);
        }
        final Intent intent = new Intent(AI_TRANSLATE_DOWNLOAD_ACTION)
                .setComponent(new ComponentName(
                        AI_TRANSLATE_PACKAGE, AI_TRANSLATE_DOWNLOAD_RECEIVER))
                .putExtra("download_language_data_source_language_key", source)
                .putExtra("download_language_data_target_language_key", target)
                .putExtra("download_language_data_full_translate_key", true)
                .putExtra("download_language_data_wait_for_wifi_key", false)
                .putExtra("download_language_data_language_pair_ready_key", false);
        Slog.i(TAG, "Requesting Android System Intelligence language pack " + source
                + " -> " + target);
        final long identity = Binder.clearCallingIdentity();
        try {
            context.sendBroadcastAsUser(intent, UserHandle.of(userId));
        } finally {
            Binder.restoreCallingIdentity(identity);
        }
    }

    @Nullable
    private static String packLanguage(@Nullable TranslationSpec spec) {
        if (spec == null || spec.getLocale() == null) {
            return null;
        }
        final ULocale locale = spec.getLocale();
        if ("zh".equals(locale.getLanguage()) && "Hant".equals(locale.getScript())) {
            return "zh-Hant";
        }
        final String language = locale.getLanguage();
        return language.isEmpty() ? null : language;
    }
}
