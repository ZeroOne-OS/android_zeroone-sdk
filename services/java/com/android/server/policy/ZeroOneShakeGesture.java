/*
 * SPDX-FileCopyrightText: 2026 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.policy;

import android.database.ContentObserver;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;

import org.lineageos.internal.util.DeviceKeysConstants.Action;

/**
 * Runs an action when the phone is shaken. The accelerometer is only read while the screen is on
 * and the gesture is switched on, so it costs nothing in the pocket.
 */
final class ZeroOneShakeGesture implements SensorEventListener {
    private static final int SAMPLING_PERIOD_US = 50_000;

    /** A shake goes back and forth: that many peaks in this time. */
    private static final int PEAKS = 3;
    private static final long PEAK_WINDOW_MS = 700;
    private static final long PEAK_GAP_MS = 60;

    /** Extra acceleration for a peak, in m/s²: from a light shake (1) to a hard one (10). */
    private static final float LIGHTEST = 8f;
    private static final float PER_STEP = 2.5f;

    private final PhoneWindowManager mPolicy;
    private final ZeroOneGestureActions mActions;
    private final Handler mHandler;

    private SensorManager mSensorManager;
    private Sensor mAccelerometer;
    private boolean mEnabled;
    private boolean mScreenOn;
    private boolean mListening;
    private float mThreshold;
    private long mPauseMs;
    private int mPeaks;
    private long mFirstPeak;
    private long mLastPeak;
    private long mLastShake;

    ZeroOneShakeGesture(PhoneWindowManager policy, ZeroOneGestureActions actions,
            Handler handler) {
        mPolicy = policy;
        mActions = actions;
        mHandler = handler;
    }

    /** Called once the system services are there. */
    void systemReady() {
        mSensorManager = mPolicy.mContext.getSystemService(SensorManager.class);
        mAccelerometer = mSensorManager == null ? null
                : mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (mAccelerometer == null) {
            return;
        }
        final ContentObserver observer = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange) {
                readSettings();
            }
        };
        for (String key : new String[] {
                Settings.System.SHAKE_GESTURE_ENABLED,
                Settings.System.SHAKE_GESTURE_STRENGTH,
                Settings.System.SHAKE_GESTURE_PAUSE}) {
            mPolicy.mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(key), false, observer, UserHandle.USER_ALL);
        }
        mHandler.post(() -> {
            mScreenOn = mPolicy.mPowerManager.isInteractive();
            readSettings();
        });
    }

    void onUserSwitched() {
        mHandler.post(this::readSettings);
    }

    void onScreenOn(boolean on) {
        mHandler.post(() -> {
            mScreenOn = on;
            update();
        });
    }

    private int setting(String key, int fallback) {
        return Settings.System.getIntForUser(mPolicy.mContext.getContentResolver(), key, fallback,
                UserHandle.USER_CURRENT);
    }

    private void readSettings() {
        if (mAccelerometer == null) {
            return;
        }
        mEnabled = setting(Settings.System.SHAKE_GESTURE_ENABLED, 0) != 0;
        mThreshold = LIGHTEST
                + PER_STEP * Math.clamp(setting(Settings.System.SHAKE_GESTURE_STRENGTH, 4), 1, 10);
        mPauseMs = Math.clamp(setting(Settings.System.SHAKE_GESTURE_PAUSE, 1500), 500, 10_000);
        update();
    }

    private void update() {
        final boolean listen = mEnabled && mScreenOn && mAccelerometer != null;
        if (listen == mListening) {
            return;
        }
        mListening = listen;
        mPeaks = 0;
        if (listen) {
            mSensorManager.registerListener(this, mAccelerometer, SAMPLING_PERIOD_US, mHandler);
        } else {
            mSensorManager.unregisterListener(this);
        }
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        final float x = event.values[0];
        final float y = event.values[1];
        final float z = event.values[2];
        final double strength =
                Math.abs(Math.sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH);
        if (strength < mThreshold) {
            return;
        }
        final long now = SystemClock.uptimeMillis();
        if (now - mLastShake < mPauseMs || now - mLastPeak < PEAK_GAP_MS) {
            return;
        }
        if (mPeaks == 0 || now - mFirstPeak > PEAK_WINDOW_MS) {
            mPeaks = 0;
            mFirstPeak = now;
        }
        mLastPeak = now;
        if (++mPeaks < PEAKS) {
            return;
        }
        mPeaks = 0;
        mLastShake = now;
        mActions.perform(Settings.System.SHAKE_GESTURE_ACTION, Action.TORCH, "Shake");
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }
}
