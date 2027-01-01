/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.notification.row;

import android.app.ActivityManager;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Process;
import android.os.RemoteException;
import android.os.UserHandle;
import android.provider.Settings;
import android.service.notification.StatusBarNotification;
import android.util.Log;
import android.view.View;

import com.android.settingslib.utils.ThreadUtils;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.phone.SystemUIDialog;

/** The button behind a long press on a notification that force stops its app. */
final class NotificationForceStop {
    private static final String TAG = "NotificationForceStop";

    // 1 asks first
    private static final int OFF = 0;
    private static final int AT_ONCE = 2;

    private NotificationForceStop() {
    }

    static void bind(View content, NotificationGuts guts, StatusBarNotification sbn) {
        final View button = content.findViewById(R.id.force_stop);
        if (button == null) {
            return;
        }
        final Context context = content.getContext();
        final int mode = Settings.System.getIntForUser(context.getContentResolver(),
                Settings.System.NOTIFICATION_GUTS_KILL_APP_BUTTON, OFF, UserHandle.USER_CURRENT);
        final ApplicationInfo app = mode == OFF ? null : stoppable(context, sbn);
        button.setVisibility(app != null ? View.VISIBLE : View.GONE);
        if (app == null) {
            return;
        }
        button.setOnClickListener(v -> {
            // Not for whoever picks up a locked phone
            if (context.getSystemService(KeyguardManager.class).isKeyguardLocked()) {
                return;
            }
            final Runnable stop = () -> {
                stop(app);
                if (guts != null) {
                    guts.closeControls(content, false /* save */);
                }
            };
            if (mode == AT_ONCE) {
                stop.run();
                return;
            }
            final AlertDialog dialog =
                    new AlertDialog.Builder(context, SystemUIDialog.DEFAULT_THEME)
                            .setTitle(context.getString(R.string.notification_force_stop_question,
                                    context.getPackageManager().getApplicationLabel(app)))
                            .setMessage(R.string.notification_force_stop_text)
                            .setPositiveButton(R.string.notification_force_stop,
                                    (d, which) -> stop.run())
                            .setNegativeButton(android.R.string.cancel, null)
                            .create();
            SystemUIDialog.applyFlags(dialog);
            dialog.show();
        });
    }

    /** The app of the notification, or null if it is a part of the system that has to run. */
    private static ApplicationInfo stoppable(Context context, StatusBarNotification sbn) {
        try {
            final ApplicationInfo app = context.getPackageManager().getApplicationInfoAsUser(
                    sbn.getPackageName(), 0, sbn.getNormalizedUserId());
            final boolean needed = UserHandle.getAppId(app.uid) < Process.FIRST_APPLICATION_UID
                    || (app.flags & ApplicationInfo.FLAG_PERSISTENT) != 0
                    || app.packageName.equals(context.getPackageName());
            return needed ? null : app;
        } catch (PackageManager.NameNotFoundException e) {
            return null;
        }
    }

    private static void stop(ApplicationInfo app) {
        ThreadUtils.postOnBackgroundThread(() -> {
            try {
                ActivityManager.getService().forceStopPackage(app.packageName,
                        UserHandle.getUserId(app.uid));
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Cannot force stop " + app.packageName, e);
            }
        });
    }
}
