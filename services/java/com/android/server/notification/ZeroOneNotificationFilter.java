/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.notification;

import android.app.Notification;
import android.content.ContentResolver;
import android.content.Context;
import android.os.UserHandle;
import android.provider.Settings;

/** Mutes notifications by keyword, and the ones that follow too soon after the last one. */
final class ZeroOneNotificationFilter {
    private final Context mContext;
    // The lock of the notifications
    private final Object mLock;

    ZeroOneNotificationFilter(Context context, Object lock) {
        mContext = context;
        mLock = lock;
    }

    /** Whether the app of this notification may alert as often as it likes. */
    boolean isCooldownExempt(NotificationRecord record) {
        return mCooldownExempt.contains(record.getSbn().getPackageName());
    }

    // ZeroOne Smart Notification Cooldown & Promo Keyword Mute
    private volatile int mCooldownSec = 0;
    private volatile String[] mMuteKeywords = new String[0];

    private final android.util.ArraySet<String> mCooldownExempt =
            new android.util.ArraySet<>();

    private final android.util.ArrayMap<String, Long> mLastAlertUptimeMs =
            new android.util.ArrayMap<>();

    boolean shouldMuteLocked(NotificationRecord record) {
        final Notification notif = record.getNotification();
        if (notif == null) return false;
        // Always exempt calls, alarms, full-screen intents, and ongoing/foreground alerts.
        final String category = notif.category;
        if (Notification.CATEGORY_CALL.equals(category)
                || Notification.CATEGORY_ALARM.equals(category)
                || notif.fullScreenIntent != null
                || record.getSbn().isOngoing()
                || (notif.flags & Notification.FLAG_FOREGROUND_SERVICE) != 0) {
            return false;
        }
        final android.os.Bundle extras = notif.extras;
        if (extras != null && (extras.containsKey(Notification.EXTRA_ANSWER_INTENT)
                || extras.containsKey(Notification.EXTRA_DECLINE_INTENT)
                || extras.containsKey(Notification.EXTRA_HANG_UP_INTENT))) {
            return false;
        }

        // 1. Promo / spam keyword filter (case-insensitive substring match on title + text)
        final String[] keywords = mMuteKeywords;
        if (keywords.length > 0 && extras != null) {
            final StringBuilder hay = new StringBuilder();
            final CharSequence t = extras.getCharSequence(Notification.EXTRA_TITLE);
            final CharSequence body = extras.getCharSequence(Notification.EXTRA_TEXT);
            final CharSequence big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
            if (t != null) hay.append(t).append(' ');
            if (body != null) hay.append(body).append(' ');
            if (big != null) hay.append(big);
            if (hay.length() > 0) {
                final String lower = hay.toString().toLowerCase(java.util.Locale.ROOT);
                for (String kw : keywords) {
                    if (!kw.isEmpty() && lower.contains(kw)) {
                        return true;
                    }
                }
            }
        }

        // 2. Per-package notification alert cooldown
        final int cooldownSec = mCooldownSec;
        if (cooldownSec > 0) {
            final String pkg = record.getSbn().getPackageName();
            if (pkg != null && !mCooldownExempt.contains(pkg)) {
                final long now = android.os.SystemClock.uptimeMillis();
                final Long prev = mLastAlertUptimeMs.get(pkg);
                if (prev != null && (now - prev) < (cooldownSec * 1000L)) {
                    return true;
                }
                mLastAlertUptimeMs.put(pkg, now);
            }
        }
        return false;
    }

    void reload() {
        final ContentResolver cr = mContext.getContentResolver();
        final int cooldown = Math.max(0, Math.min(300, Settings.System.getIntForUser(
                cr, Settings.System.ZEROONE_NOTIF_COOLDOWN_SEC, 0, UserHandle.USER_CURRENT)));
        final String kwRaw = Settings.System.getStringForUser(
                cr, Settings.System.ZEROONE_NOTIF_MUTE_KEYWORDS, UserHandle.USER_CURRENT);
        final String exemptRaw = Settings.System.getStringForUser(
                cr, Settings.System.ZEROONE_NOTIF_COOLDOWN_EXEMPT, UserHandle.USER_CURRENT);
        final java.util.ArrayList<String> kwList = new java.util.ArrayList<>();
        if (kwRaw != null && !kwRaw.isEmpty()) {
            for (String token : kwRaw.split("\\|")) {
                final String clean = token.trim().toLowerCase(java.util.Locale.ROOT);
                if (clean.length() >= 2) {
                    kwList.add(clean);
                }
            }
        }
        synchronized (mLock) {
            mCooldownSec = cooldown;
            mMuteKeywords = kwList.toArray(new String[0]);
            mCooldownExempt.clear();
            if (exemptRaw != null && !exemptRaw.isEmpty()) {
                for (String p : exemptRaw.split(",")) {
                    final String pkg = p.trim();
                    if (!pkg.isEmpty()) mCooldownExempt.add(pkg);
                }
            }
            if (cooldown == 0) {
                mLastAlertUptimeMs.clear();
            }
        }
    }
}
