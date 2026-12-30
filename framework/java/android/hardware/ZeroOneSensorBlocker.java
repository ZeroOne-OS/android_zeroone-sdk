/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.hardware;

import android.content.Context;
import android.os.Process;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.TextUtils;

/**
 * Keeps the motion sensors from the apps that were chosen in ZeroOne Hub.
 * @hide
 */
final class ZeroOneSensorBlocker {
    private final Context mContext;

    ZeroOneSensorBlocker(Context context) {
        mContext = context;
    }

    private volatile long mZeroOneSensorCheckMs;
    private volatile boolean mZeroOneSensorBlocked;

    boolean isBlocked(Sensor sensor) {
        if (mContext == null || Process.myUid() < Process.FIRST_APPLICATION_UID) {
            return false;
        }
        final int type = sensor.getType();
        if (type != Sensor.TYPE_ACCELEROMETER
                && type != Sensor.TYPE_GYROSCOPE
                && type != Sensor.TYPE_LINEAR_ACCELERATION
                && type != Sensor.TYPE_GRAVITY
                && type != Sensor.TYPE_ROTATION_VECTOR
                && type != Sensor.TYPE_GAME_ROTATION_VECTOR
                && type != Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR
                && type != Sensor.TYPE_SIGNIFICANT_MOTION
                && type != Sensor.TYPE_STEP_DETECTOR
                && type != Sensor.TYPE_STEP_COUNTER
                && type != Sensor.TYPE_ACCELEROMETER_UNCALIBRATED
                && type != Sensor.TYPE_GYROSCOPE_UNCALIBRATED) {
            return false;
        }
        final String pkg = mContext.getOpPackageName();
        if (TextUtils.isEmpty(pkg) || "android".equals(pkg)
                || "com.android.systemui".equals(pkg) || "com.android.settings".equals(pkg)) {
            return false;
        }
        final long now = SystemClock.elapsedRealtime();
        if (now - mZeroOneSensorCheckMs >= 5_000L) {
            mZeroOneSensorCheckMs = now;
            boolean blocked = false;
            try {
                String raw = Settings.System.getString(
                        mContext.getContentResolver(),
                        Settings.System.ZEROONE_SENSOR_BLOCK_PACKAGES);
                if (!TextUtils.isEmpty(raw)) {
                    for (String token : raw.split(",")) {
                        if (pkg.equals(token.trim())) {
                            blocked = true;
                            break;
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            mZeroOneSensorBlocked = blocked;
        }
        return mZeroOneSensorBlocked;
    }
}
