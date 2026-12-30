/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.hardware.display.DisplayManagerInternal;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Message;
import android.os.Process;
import android.os.SystemProperties;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.ArraySet;
import android.util.MathUtils;
import android.util.Slog;
import android.util.Spline;
import android.view.Display;
import android.view.DisplayInfo;
import android.view.InputEvent;
import android.view.InputEventReceiver;
import android.view.InputMonitor;
import android.view.MotionEvent;
import android.view.Surface;

import com.android.server.LocalServices;

import java.io.PrintWriter;
import java.util.Arrays;
import java.util.List;

/**
 * Port of the HyperOS auto brightness policy of onyx (OS2.0.303, miui-services.jar:
 * HysteresisLevelsImpl, DualSensorPolicy, TouchCoverProtectionHelper and the
 * AutomaticBrightnessController changes in services.jar). Brightness follows the front
 * (under-display) ALS; the rear ALS only takes over when it is brighter than the front
 * brightening threshold, or when the front falls below it. Thresholds are absolute lux
 * splines, with a smaller brightening step behind a longer debounce.
 * Not from HyperOS: dim light on the rear ALS alone does not count, see
 * effectiveAssistLux().
 */
final class ZeroOneDualAlsPolicy implements SensorEventListener {
    private static final String TAG = "ZeroOneDualAls";

    // Dual ALS policy (opt-in per device via IS_DEVICE_SUPPORT_DUAL_ALS -> ro.zeroone.dual_als.*);
    // persist.sys.display.dual_sensor_policy=false acts as a runtime debug kill-switch.
    private static final String PROP_DUAL_ALS_SUPPORTED = "ro.zeroone.dual_als.supported";
    private static final String PROP_DUAL_ALS_SENSOR_TYPE = "ro.zeroone.dual_als.sensor_type";

    private static final String PROP_DUAL_ALS_HBM_MIN_LUX = "ro.zeroone.dual_als.hbm_min_lux";

    private static final String PROP_DUAL_ALS_TOUCH_COVER_RECT =
            "ro.zeroone.dual_als.touch_cover_rect";
    private static final String PROP_MIUI_AMBIENT_POLICY = "persist.sys.display.dual_sensor_policy";

    // Default rear ALS sensor type (Xiaomi xiaomi.sensor.back_lux)
    private static final int MIUI_ASSIST_LIGHT_SENSOR_TYPE = 33171055;
    private static final int MSG_UPDATE_ASSIST_LUX = 100;

    private static final int MIUI_LUX_INVALID = 0;
    private static final int MIUI_USE_MAIN_SENSOR = 1;

    private static final int MIUI_USE_ASSIST_SENSOR = 2;

    // framework-ext-res (android.miui) defaults, onyx does not overlay them:
    // config_ambientBrighteningLux/Thresholds, config_ambientDarkeningLux/Thresholds
    private static final float[] MIUI_BRIGHTENING_LUX = {0f, 3f, 4f, 6f, 7f, 8f, 9f, 15f, 30f,
            600f, 1677.4f, 2000f, 2500f, 3000f, 8500f};

    private static final float[] MIUI_BRIGHTENING_THRESHOLDS = {2f, 6f, 8.51f, 13.66f, 14.84f,
            15.46f, 17.22f, 28.44f, 160f, 992.58f, 3000f, 4038.77f, 5738.77f, 7538.77f, 13038.8f};

    private static final float[] MIUI_DARKENING_LUX = {0f, 1f, 7f, 8f, 9f, 10f, 11f, 12f, 13f,
            14f, 15f, 30f, 199f, 200f, 360f, 600f, 1010.47f, 3000f, 20000f};

    private static final float[] MIUI_DARKENING_THRESHOLDS = {0f, 0.32f, 3.53f, 3.8f, 4.1f,
            4.45f, 4.82f, 5.2f, 5.58f, 6.05f, 6.9f, 15.83f, 34.31f, 41.39f, 45.34f, 216.99f, 600f,
            2052.56f, 10012f};

    // config_ratioForBrightenSmallThreshold, config_autoBrightnessSmallBrighteningLightDebounce
    private static final float MIUI_RATIO_FOR_BRIGHTEN_SMALL_THRESHOLD = 0.6f;
    static final long MIUI_SMALL_BRIGHTENING_DEBOUNCE_MS = 5000;

    // highBrightnessMode minimumLux of the onyx displayconfig: above it every lux step counts
    private static final float MIUI_HBM_MINIMUM_LUX = 4475f;

    // HyperOS keeps 5 s of light samples, so a debounce may be longer than the horizon
    static final long MIUI_RING_BUFFER_HORIZON_MS = 5000;

    // config_allow_fast_rate_time (MiuiFrameworkResOverlay), config_allow_fast_rate_ratio,
    // config_skip_transition_lux_value
    static final long MIUI_ALLOW_FAST_RATE_TIME_MS = 3000;
    private static final float MIUI_ALLOW_FAST_RATE_RATIO = 0.6f;

    private static final float MIUI_SKIP_TRANSITION_LUX = 20f;

    // config_touch_cover_protection_rect (portrait, physical pixels) and
    // config_auto_brightness_touch_event_debounce of MiuiFrameworkResOverlay
    private static final int[] MIUI_TOUCH_COVER_RECT = {0, 0, 1440, 750};
    private static final long MIUI_TOUCH_EVENT_DEBOUNCE_MS = 1000;

    private static final long MIUI_TORCH_OFF_ASSIST_DELAY_MS = 1800;

    // How far the rear sensor may lift the lux above the front one, see effectiveAssistLux().
    // HyperOS takes the brighter sensor as it is, so a lamp behind the phone lights up the
    // screen in a dark room
    private static final float ASSIST_DIM_LUX = 30f;
    private static final float ASSIST_BRIGHT_LUX = 1000f;

    private static final float ASSIST_DARK_FRONT_MIN_LUX = 300f;
    private static final float ASSIST_DARK_FRONT_FULL_LUX = 3000f;

    private static final float ASSIST_LIT_FRONT_LUX = 10f;

    // In a game, darker front samples are dropped for 60 s after it starts and for 180 s after
    // the last touch over the ALS. HyperOS takes the games from a cloud list; here
    // ZeroEngine sets this while a game of its game list is in front
    private static final String MIUI_GAMING_MODE_ACTIVE = "ax_gaming_mode_active";
    private static final long MIUI_GAME_ENTER_DROP_MS = 60000;

    private static final long MIUI_GAME_TOUCH_DROP_MS = 180000;

    private static Handler sTouchCoverHandler;

    // One thread for every controller, which is set up again when the display config changes
    private static synchronized Handler getTouchCoverHandler() {
        if (sTouchCoverHandler == null) {
            final HandlerThread thread = new HandlerThread("abc-touch-cover",
                    Process.THREAD_PRIORITY_DISPLAY);
            thread.start();
            sTouchCoverHandler = new Handler(thread.getLooper());
        }
        return sTouchCoverHandler;
    }

    @Nullable
    private static Sensor resolveDualAlsAssistSensor(SensorManager sensorManager) {
        final String raw = SystemProperties.get(PROP_DUAL_ALS_SENSOR_TYPE, "").trim();
        if (raw.isEmpty()) {
            return sensorManager.getDefaultSensor(MIUI_ASSIST_LIGHT_SENSOR_TYPE);
        }
        try {
            final int sensorType = Integer.parseInt(raw);
            if (sensorType > 0) {
                return sensorManager.getDefaultSensor(sensorType);
            }
        } catch (NumberFormatException ignored) {
            // Non-numeric value: match against Sensor#getStringType() below.
        }
        final List<Sensor> sensors = sensorManager.getSensorList(Sensor.TYPE_ALL);
        for (int i = 0; i < sensors.size(); i++) {
            final Sensor s = sensors.get(i);
            if (raw.equals(s.getStringType())) {
                return s;
            }
        }
        return null;
    }

    private static float resolveDualAlsHbmMinLux() {
        final String raw = SystemProperties.get(PROP_DUAL_ALS_HBM_MIN_LUX, "").trim();
        if (raw.isEmpty()) {
            return MIUI_HBM_MINIMUM_LUX;
        }
        try {
            final float value = Float.parseFloat(raw);
            if (Float.isNaN(value) || Float.isInfinite(value)) {
                return MIUI_HBM_MINIMUM_LUX;
            }
            return value <= 0f ? Float.POSITIVE_INFINITY : value;
        } catch (NumberFormatException e) {
            Slog.w(TAG, "Invalid " + PROP_DUAL_ALS_HBM_MIN_LUX + "='" + raw
                    + "', falling back to default " + MIUI_HBM_MINIMUM_LUX);
            return MIUI_HBM_MINIMUM_LUX;
        }
    }

    private static int[] resolveDualAlsTouchCoverRect() {
        final String raw = SystemProperties.get(PROP_DUAL_ALS_TOUCH_COVER_RECT, "").trim();
        if (raw.isEmpty()) {
            return MIUI_TOUCH_COVER_RECT;
        }
        final String[] parts = raw.split(",");
        if (parts.length == 4) {
            try {
                return new int[] {
                        Integer.parseInt(parts[0].trim()),
                        Integer.parseInt(parts[1].trim()),
                        Integer.parseInt(parts[2].trim()),
                        Integer.parseInt(parts[3].trim())
                };
            } catch (NumberFormatException ignored) {
                // Fall through to warning + default
            }
        }
        Slog.w(TAG, "Invalid " + PROP_DUAL_ALS_TOUCH_COVER_RECT + "='" + raw
                + "', falling back to default");
        return MIUI_TOUCH_COVER_RECT;
    }

    private final AutomaticBrightnessController mController;
    private final Sensor mAssistSensor;
    private final float mHbmMinLux;
    private final int[] mTouchCoverRectConfig;
    private final Handler mPolicyHandler;
    private final AutomaticBrightnessController.AmbientLightRingBuffer mAssistRingBuffer;
    private final Spline mBrighteningSpline;
    private final Spline mBrighteningSmallSpline;
    private final Spline mDarkeningSpline;
    private final Rect mTouchCoverRect = new Rect();
    private boolean mEnabled;
    private boolean mAssistLuxValid;
    private long mAssistEnableTime;
    private int mUseSensor = MIUI_LUX_INVALID;
    private float mMainFastLux = -1f;
    private float mMainSlowLux = -1f;
    // The front lux after its debounce, which the rear one is weighed against
    private float mFrontLux = -1f;
    // What the rear sensor measures, and what counts of it
    private float mAssistRawFastLux = -1f;
    private float mAssistRawSlowLux = -1f;
    private float mAssistFastLux = -1f;
    private float mAssistSlowLux = -1f;
    private float mAssistBrighteningThreshold = -1f;
    private float mAssistBrighteningSmallThreshold = -1f;
    private float mAssistDarkeningThreshold = -1f;
    private CameraManager mCameraManager;
    private final ArraySet<String> mActiveTorchIds = new ArraySet<>();
    private long mTorchOffTime;
    private final CameraManager.TorchCallback mTorchCallback =
            new CameraManager.TorchCallback() {
                @Override
                public void onTorchModeChanged(@NonNull String cameraId, boolean enabled) {
                    final boolean wasOn = !mActiveTorchIds.isEmpty();
                    if (enabled) {
                        mActiveTorchIds.add(cameraId);
                    } else {
                        mActiveTorchIds.remove(cameraId);
                    }
                    final boolean isOn = !mActiveTorchIds.isEmpty();
                    if (!wasOn && isOn) {
                        Slog.i(TAG, "torch on (camera " + cameraId
                                + "), suppressing rear ALS");
                        resetAssistForTorch(true /* revertToMain */);
                    } else if (wasOn && !isOn) {
                        mTorchOffTime = mController.mClock.uptimeMillis();
                        Slog.i(TAG, "torch off (camera " + cameraId
                                + "), holding rear ALS for " + MIUI_TORCH_OFF_ASSIST_DELAY_MS
                                + "ms");
                        resetAssistForTorch(false /* revertToMain */);
                    }
                }

                @Override
                public void onTorchModeUnavailable(@NonNull String cameraId) {
                    if (mActiveTorchIds.remove(cameraId) && mActiveTorchIds.isEmpty()) {
                        mTorchOffTime = mController.mClock.uptimeMillis();
                        resetAssistForTorch(false /* revertToMain */);
                    }
                }
            };

    // Touches are tracked on their own thread, like the miui-gesture thread of HyperOS
    private final Handler mTouchHandler;
    private InputMonitor mInputMonitor;
    private InputEventReceiver mInputReceiver;
    private int mPointersInArea;
    private volatile boolean mTouchingInArea;
    private volatile long mLastTouchInAreaTime = -MIUI_GAME_TOUCH_DROP_MS;
    private final ContentObserver mGameObserver;
    private boolean mGameActive;
    private long mEnterGameTime;
    // Transient dim-lux spike guard (e.g. passing vehicle LED headlights at night)
    private static final float TRANSIENT_DIM_MAX_LUX = 30f;
    private static final float TRANSIENT_SPIKE_MIN_DELTA_LUX = 15f;
    private static final float TRANSIENT_SPIKE_MIN_RATIO = 2.5f;
    private static final long TRANSIENT_RETURN_WINDOW_MS = 8_000L;
    private static final long TRANSIENT_GUARD_HOLD_MS = 45_000L;
    private static final long TRANSIENT_DEBOUNCE_LEVEL1_MS = 3_500L;
    private static final long TRANSIENT_DEBOUNCE_LEVEL2_MS = 5_000L;
    private long mLastBrightenFromDimTime;
    private float mBrightenFromDimBaseLux = -1f;
    private long mLastTransientSpikeTime;
    private int mTransientSpikeCount;
    private final DisplayManager.DisplayListener mDisplayListener =
            new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int displayId) {
                }

                @Override
                public void onDisplayRemoved(int displayId) {
                }

                @Override
                public void onDisplayChanged(int displayId) {
                    if (displayId == Display.DEFAULT_DISPLAY) {
                        updateTouchCoverRect();
                    }
                }
            };

    /** The policy, or null if the device has no second sensor or it is turned off. */
    @Nullable
    static ZeroOneDualAlsPolicy create(AutomaticBrightnessController controller,
            SensorManager sensorManager, Looper looper) {
        if (!SystemProperties.getBoolean(PROP_DUAL_ALS_SUPPORTED, false)
                || !SystemProperties.getBoolean(PROP_MIUI_AMBIENT_POLICY, true)) {
            return null;
        }
        final Sensor assistSensor = resolveDualAlsAssistSensor(sensorManager);
        if (assistSensor == null) {
            Slog.w(TAG, "Dual ALS enabled but assist sensor not found (sensor_type="
                    + SystemProperties.get(PROP_DUAL_ALS_SENSOR_TYPE,
                            String.valueOf(MIUI_ASSIST_LIGHT_SENSOR_TYPE)) + ")");
            return null;
        }
        return new ZeroOneDualAlsPolicy(controller, assistSensor, looper);
    }

    private ZeroOneDualAlsPolicy(AutomaticBrightnessController controller, Sensor assistSensor,
            Looper looper) {
        mController = controller;
        mAssistSensor = assistSensor;
        mHbmMinLux = resolveDualAlsHbmMinLux();
        mTouchCoverRectConfig = resolveDualAlsTouchCoverRect();
        mPolicyHandler = new Handler(looper) {
            @Override
            public void handleMessage(Message msg) {
                if (msg.what == MSG_UPDATE_ASSIST_LUX) {
                    long time = mController.mClock.uptimeMillis();
                    if (isAssistSuppressedByTorch(time)) {
                        return;
                    }
                    mAssistRingBuffer.prune(time - MIUI_RING_BUFFER_HORIZON_MS);
                    updateAssistAmbientLux(time);
                }
            }
        };
        mTouchHandler = getTouchCoverHandler();
        mGameObserver = new ContentObserver(mPolicyHandler) {
            @Override
            public void onChange(boolean selfChange) {
                updateGameActive();
            }
        };
        mAssistRingBuffer = new AutomaticBrightnessController.AmbientLightRingBuffer(mController.mNormalLightSensorRate,
                mController.mAmbientLightHorizonLong, mController.mClock);
        float[] smallThresholds = new float[MIUI_BRIGHTENING_LUX.length];
        for (int i = 0; i < MIUI_BRIGHTENING_LUX.length; i++) {
            if (MIUI_BRIGHTENING_LUX[i] <= 10f) {
                smallThresholds[i] = MIUI_BRIGHTENING_THRESHOLDS[i];
            } else {
                smallThresholds[i] = Math.max(MIUI_BRIGHTENING_THRESHOLDS[i]
                        * MIUI_RATIO_FOR_BRIGHTEN_SMALL_THRESHOLD + MIUI_BRIGHTENING_LUX[i]
                        * (1f - MIUI_RATIO_FOR_BRIGHTEN_SMALL_THRESHOLD),
                        MIUI_BRIGHTENING_THRESHOLDS[i - 1]);
            }
        }
        mBrighteningSpline = Spline.createLinearSpline(MIUI_BRIGHTENING_LUX,
                MIUI_BRIGHTENING_THRESHOLDS);
        mBrighteningSmallSpline = Spline.createLinearSpline(MIUI_BRIGHTENING_LUX,
                smallThresholds);
        mDarkeningSpline = Spline.createLinearSpline(MIUI_DARKENING_LUX,
                MIUI_DARKENING_THRESHOLDS);
        Slog.i(TAG, "assist light sensor " + mAssistSensor.getName());
    }

    float brighteningThreshold(float lux) {
        return lux > mHbmMinLux ? lux + 1f : mBrighteningSpline.interpolate(lux);
    }

    float brighteningSmallThreshold(float lux) {
        return lux > mHbmMinLux ? lux + 1f
                : mBrighteningSmallSpline.interpolate(lux);
    }

    float darkeningThreshold(float lux) {
        return mDarkeningSpline.interpolate(lux);
    }

    boolean isUsingMainSensor() {
        return mUseSensor == MIUI_USE_MAIN_SENSOR;
    }

    void setEnabled(boolean enable) {
        if (enable && !mEnabled) {
            mEnabled = true;
            mAssistEnableTime = mController.mClock.uptimeMillis();
            mController.mSensorManager.registerListener(this, mAssistSensor,
                    mController.mNormalLightSensorRate * 1000, mPolicyHandler);
            try {
                mCameraManager = mController.mContext.getSystemService(CameraManager.class);
                mCameraManager.registerTorchCallback(mTorchCallback, mPolicyHandler);
            } catch (Exception e) {
                Slog.w(TAG, "torch callback unavailable", e);
                mCameraManager = null;
            }
            setTouchTrackingEnabled(true);
            mController.mContext.getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(MIUI_GAMING_MODE_ACTIVE), false,
                    mGameObserver, UserHandle.USER_ALL);
            updateGameActive();
        } else if (!enable && mEnabled) {
            mEnabled = false;
            mAssistLuxValid = false;
            mAssistRingBuffer.clear();
            mUseSensor = MIUI_LUX_INVALID;
            mMainFastLux = -1f;
            mMainSlowLux = -1f;
            mFrontLux = -1f;
            clearAssistLux();
            mLastBrightenFromDimTime = 0L;
            mBrightenFromDimBaseLux = -1f;
            mLastTransientSpikeTime = 0L;
            mTransientSpikeCount = 0;
            mPolicyHandler.removeMessages(MSG_UPDATE_ASSIST_LUX);
            mController.mSensorManager.unregisterListener(this);
            if (mCameraManager != null) {
                mCameraManager.unregisterTorchCallback(mTorchCallback);
                mCameraManager = null;
            }
            mActiveTorchIds.clear();
            setTouchTrackingEnabled(false);
            mController.mContext.getContentResolver().unregisterContentObserver(mGameObserver);
        }
    }

    private boolean isAssistSuppressedByTorch(long now) {
        return !mActiveTorchIds.isEmpty()
                || (mTorchOffTime > 0L
                        && now - mTorchOffTime <= MIUI_TORCH_OFF_ASSIST_DELAY_MS);
    }

    private void resetAssistForTorch(boolean revertToMain) {
        mPolicyHandler.removeMessages(MSG_UPDATE_ASSIST_LUX);
        mAssistRingBuffer.clear();
        mAssistLuxValid = false;
        clearAssistLux();
        if (revertToMain && mUseSensor == MIUI_USE_ASSIST_SENSOR && mMainFastLux >= 0f) {
            mUseSensor = MIUI_USE_MAIN_SENSOR;
            settleFrontLux();
            applyAmbientLux(true, mMainFastLux, true, true);
        }
    }

    private void clearAssistLux() {
        mAssistRawFastLux = -1f;
        mAssistRawSlowLux = -1f;
        mAssistFastLux = -1f;
        mAssistSlowLux = -1f;
    }

    /** Position of lux between from and to on a logarithmic scale, as the eye sees it. */
    private float luxRamp(float lux, float from, float to) {
        return MathUtils.constrain(
                (float) (Math.log(lux / from) / Math.log(to / from)), 0f, 1f);
    }

    /**
     * The part of the rear lux that counts. Up to ASSIST_DIM_LUX the front sensor decides
     * alone, from ASSIST_BRIGHT_LUX on the rear lux counts in full (light from behind the
     * phone outdoors), in between it is mixed in. While the front sensor sees no light, the
     * rear one only counts from ASSIST_DARK_FRONT_MIN_LUX on and in full from
     * ASSIST_DARK_FRONT_FULL_LUX: less is a lamp in a dark room, more is a covered front
     * sensor. Never below the front lux when the rear
     * sensor is brighter, and rising with both.
     */
    private float effectiveAssistLux(float rearLux) {
        final float frontLux = Math.max(mFrontLux, 0f);
        if (rearLux <= frontLux) {
            return rearLux;
        }
        final float trust = Math.max(
                luxRamp(frontLux + 1f, 1f, ASSIST_LIT_FRONT_LUX + 1f),
                luxRamp(rearLux, ASSIST_DARK_FRONT_MIN_LUX, ASSIST_DARK_FRONT_FULL_LUX));
        final float weight = trust * luxRamp(rearLux, ASSIST_DIM_LUX, ASSIST_BRIGHT_LUX);
        if (weight <= 0f) {
            return frontLux;
        }
        if (weight >= 1f) {
            return rearLux;
        }
        return (float) Math.expm1((1f - weight) * Math.log1p(frontLux)
                + weight * Math.log1p(rearLux));
    }

    /** Call when the front lux is taken over, before it is compared with the rear one. */
    private void settleFrontLux() {
        mFrontLux = mMainFastLux;
        if (mAssistRawFastLux >= 0f) {
            mAssistFastLux = effectiveAssistLux(mAssistRawFastLux);
            mAssistSlowLux = effectiveAssistLux(mAssistRawSlowLux);
        }
    }

    private void measureAssistLux(long time) {
        mAssistRawSlowLux = calculateAssistAmbientLux(time, mController.mAmbientLightHorizonLong);
        mAssistRawFastLux = calculateAssistAmbientLux(time, mController.mAmbientLightHorizonShort);
        mAssistSlowLux = effectiveAssistLux(mAssistRawSlowLux);
        mAssistFastLux = effectiveAssistLux(mAssistRawFastLux);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!mEnabled) {
            return;
        }
        final long time = mController.mClock.uptimeMillis();
        mPolicyHandler.removeMessages(MSG_UPDATE_ASSIST_LUX);
        // The torch lights the rear sensor
        if (isAssistSuppressedByTorch(time)) {
            return;
        }
        mAssistRingBuffer.prune(time - MIUI_RING_BUFFER_HORIZON_MS);
        mAssistRingBuffer.push(time, event.values[0]);
        updateAssistAmbientLux(time);
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private float calculateAssistAmbientLux(long now, long horizon) {
        final int n = mAssistRingBuffer.size();
        if (n == 0) {
            return -1f;
        }
        int endIndex = 0;
        final long horizonStartTime = now - horizon;
        for (int i = 0; i < n - 1 && mAssistRingBuffer.getTime(i + 1) <= horizonStartTime;
                i++) {
            endIndex++;
        }
        float sum = 0;
        float totalWeight = 0;
        long endTime = AutomaticBrightnessController.AMBIENT_LIGHT_PREDICTION_TIME_MILLIS;
        for (int i = n - 1; i >= endIndex; i--) {
            long eventTime = mAssistRingBuffer.getTime(i);
            if (i == endIndex && eventTime < horizonStartTime) {
                eventTime = horizonStartTime;
            }
            final long startTime = eventTime - now;
            final float weight = mController.calculateWeight(startTime, endTime);
            totalWeight += weight;
            sum += mAssistRingBuffer.getLux(i) * weight;
            endTime = startTime;
        }
        return sum / totalWeight;
    }

    private long nextAssistBrighteningTransition(long time, float threshold, long debounce) {
        long earliestValidTime = time;
        for (int i = mAssistRingBuffer.size() - 1;
                i >= 0 && effectiveAssistLux(mAssistRingBuffer.getLux(i)) > threshold;
                i--) {
            earliestValidTime = mAssistRingBuffer.getTime(i);
        }
        return earliestValidTime + debounce;
    }

    private long nextAssistDarkeningTransition(long time) {
        long earliestValidTime = time;
        for (int i = mAssistRingBuffer.size() - 1;
                i >= 0 && effectiveAssistLux(mAssistRingBuffer.getLux(i))
                        < mAssistDarkeningThreshold; i--) {
            earliestValidTime = mAssistRingBuffer.getTime(i);
        }
        return earliestValidTime
                + mController.mAutoBrightnessConfigData.debounceConfig().darkening();
    }

    private void updateAssistThresholds() {
        mAssistBrighteningThreshold = brighteningThreshold(mAssistFastLux);
        mAssistDarkeningThreshold = darkeningThreshold(mAssistFastLux);
        mAssistBrighteningSmallThreshold = brighteningSmallThreshold(mAssistFastLux);
    }

    // AutomaticBrightnessController#setAmbientLux(event, lux, needUpdateLux, needUpdateBrightness)
    private void applyAmbientLux(boolean mainEvent, float lux, boolean updateLux,
            boolean updateBrightness) {
        if (updateLux) {
            mController.mPreThresholdLux = mController.mAmbientLux;
            mController.mAmbientLux = Math.max(lux, 0f);
            if (updateBrightness) {
                recordTransientSpikeState(mController.mPreThresholdLux, mController.mAmbientLux, mController.mClock.uptimeMillis());
            }
        }
        // The thresholds follow the front sensor even while the rear one sets the lux
        if (mainEvent || mUseSensor == MIUI_USE_MAIN_SENSOR) {
            mController.mAmbientBrighteningThreshold = brighteningThreshold(mMainFastLux);
            mController.mAmbientDarkeningThreshold = darkeningThreshold(mMainFastLux);
            mController.mAmbientBrighteningSmallThreshold = brighteningSmallThreshold(mMainFastLux);
        }
        if (updateLux) {
            Slog.i(TAG, "" + (mainEvent ? "main" : "assist")
                    + " event, sensor=" + (isUsingMainSensor() ? "main" : "assist")
                    + ", mAmbientLux=" + mController.mAmbientLux + ", mPreThresholdLux="
                    + mController.mPreThresholdLux + ", mMainFastLux=" + mMainFastLux
                    + ", mAssistFastLux=" + mAssistFastLux
                    + ", mAssistRawFastLux=" + mAssistRawFastLux);
            mController.mHbmController.onAmbientLuxChange(mController.mAmbientLux);
            mController.mShortTermModel.maybeReset(mController.mAmbientLux);
            if (updateBrightness) {
                mController.updateAutoBrightness(true /* sendUpdate */, false /* isManuallySet */);
            }
        }
    }

    private void recordTransientSpikeState(float prevLux, float newLux, long now) {
        if (now - mLastTransientSpikeTime > TRANSIENT_GUARD_HOLD_MS) {
            mTransientSpikeCount = 0;
        }
        if (prevLux >= 0f && prevLux <= TRANSIENT_DIM_MAX_LUX
                && newLux >= prevLux + TRANSIENT_SPIKE_MIN_DELTA_LUX
                && newLux >= Math.max(prevLux, 1f) * TRANSIENT_SPIKE_MIN_RATIO) {
            mLastBrightenFromDimTime = now;
            mBrightenFromDimBaseLux = prevLux;
        } else if (mLastBrightenFromDimTime > 0L
                && now - mLastBrightenFromDimTime <= TRANSIENT_RETURN_WINDOW_MS
                && newLux <= Math.max(TRANSIENT_DIM_MAX_LUX, mBrightenFromDimBaseLux * 1.5f)
                && newLux < prevLux * 0.6f) {
            mTransientSpikeCount = Math.min(mTransientSpikeCount + 1, 2);
            mLastTransientSpikeTime = now;
            mLastBrightenFromDimTime = 0L;
            Slog.i(TAG, "transient dim-lux spike detected (count="
                    + mTransientSpikeCount + "), extending brightening debounce");
        } else if (newLux > TRANSIENT_DIM_MAX_LUX * 2f
                && now - mLastBrightenFromDimTime > TRANSIENT_RETURN_WINDOW_MS) {
            mLastBrightenFromDimTime = 0L;
            mTransientSpikeCount = 0;
        }
    }

    long brighteningDebounce(long now, boolean small) {
        final long base = small
                ? MIUI_SMALL_BRIGHTENING_DEBOUNCE_MS : mController.mAutoBrightnessConfigData.debounceConfig().brightening();
        if (mTransientSpikeCount > 0 && mController.mAmbientLux <= TRANSIENT_DIM_MAX_LUX) {
            if (now - mLastTransientSpikeTime <= TRANSIENT_GUARD_HOLD_MS) {
                final long guard = mTransientSpikeCount >= 2
                        ? TRANSIENT_DEBOUNCE_LEVEL2_MS : TRANSIENT_DEBOUNCE_LEVEL1_MS;
                return Math.max(base, guard);
            }
            mTransientSpikeCount = 0;
        }
        return base;
    }

    // DualSensorPolicy#setAmbientLuxWhenInvalid(HANDLE_MAIN_LUX_EVENT)
    void initMainAmbientLux(float lux) {
        mMainSlowLux = lux;
        mMainFastLux = lux;
        settleFrontLux();
        if (mUseSensor != MIUI_USE_ASSIST_SENSOR || lux >= mAssistFastLux) {
            mUseSensor = MIUI_USE_MAIN_SENSOR;
            applyAmbientLux(true, lux, true, false);
        } else {
            applyAmbientLux(true, lux, false, false);
        }
    }

    // AutomaticBrightnessControllerImpl#shouldSkipBrighteningTransition: right after the
    // sensor turns on, a much brighter sample is taken at once
    boolean skipBrighteningTransition() {
        final int n = mController.mAmbientLightRingBuffer.size();
        if (n == 0) {
            return false;
        }
        final float lux = mController.mAmbientLightRingBuffer.getLux(n - 1);
        if (mController.mClock.uptimeMillis() > mController.mLightSensorEnableTime + MIUI_ALLOW_FAST_RATE_TIME_MS
                || lux < mController.mAmbientBrighteningThreshold
                || lux < MIUI_SKIP_TRANSITION_LUX + mController.mAmbientLux
                || lux < MIUI_ALLOW_FAST_RATE_RATIO * mController.mAmbientLux + mController.mAmbientLux) {
            return false;
        }
        if (!isUsingMainSensor() && lux < mAssistFastLux) {
            return false;
        }
        mUseSensor = MIUI_USE_MAIN_SENSOR;
        mMainSlowLux = lux;
        mMainFastLux = lux;
        settleFrontLux();
        Slog.i(TAG, "skip brightening transition, lux=" + lux
                + ", mAmbientLux=" + mController.mAmbientLux);
        applyAmbientLux(true, lux, true, true);
        return true;
    }

    // DualSensorPolicy#updateDualSensorPolicy(HANDLE_MAIN_LUX_EVENT)
    void updateMainAmbientLux(long time) {
        mMainSlowLux = mController.calculateAmbientLux(time, mController.mAmbientLightHorizonLong);
        mMainFastLux = mController.calculateAmbientLux(time, mController.mAmbientLightHorizonShort);
        final float brighteningThreshold = mMainFastLux < mController.mAmbientBrighteningThreshold
                ? mController.mAmbientBrighteningSmallThreshold : mController.mAmbientBrighteningThreshold;
        final float darkeningThreshold = mController.mAmbientDarkeningThreshold;
        long nextBrightenTransition = mController.nextAmbientLightBrighteningTransition(time, mMainFastLux);
        long nextDarkenTransition = mController.nextAmbientLightDarkeningTransition(time);
        if (mMainSlowLux >= brighteningThreshold && mMainFastLux >= brighteningThreshold
                && nextBrightenTransition <= time) {
            settleFrontLux();
            if (isUsingMainSensor() || (mUseSensor == MIUI_USE_ASSIST_SENSOR
                    && mMainFastLux >= mAssistFastLux)) {
                mUseSensor = MIUI_USE_MAIN_SENSOR;
                applyAmbientLux(true, mMainFastLux, true, true);
            } else {
                applyAmbientLux(true, mMainFastLux, false, false);
            }
            nextBrightenTransition = mController.nextAmbientLightBrighteningTransition(time);
            nextDarkenTransition = mController.nextAmbientLightDarkeningTransition(time);
        } else if (mMainFastLux <= darkeningThreshold && nextDarkenTransition <= time) {
            settleFrontLux();
            if (mUseSensor != MIUI_LUX_INVALID
                    && (isAssistSuppressedByTorch(time) || mAssistFastLux < 0f
                            || mMainFastLux >= mAssistFastLux)) {
                mUseSensor = MIUI_USE_MAIN_SENSOR;
                applyAmbientLux(true, mMainFastLux, true, true);
            } else if (isUsingMainSensor()) {
                // The front fell below the rear: follow the rear
                mUseSensor = MIUI_USE_ASSIST_SENSOR;
                updateAssistThresholds();
                applyAmbientLux(true, mAssistFastLux, true, true);
            } else {
                applyAmbientLux(true, mMainFastLux, false, false);
            }
            nextBrightenTransition = mController.nextAmbientLightBrighteningTransition(time);
            nextDarkenTransition = mController.nextAmbientLightDarkeningTransition(time);
        }
        final long nextTransitionTime = Math.min(nextDarkenTransition, nextBrightenTransition);
        mController.mHandler.sendEmptyMessageAtTime(AutomaticBrightnessController.MSG_UPDATE_AMBIENT_LUX, mController.convertToUptime(
                nextTransitionTime > time ? nextTransitionTime
                        : time + mController.mNormalLightSensorRate));
    }

    private void updateAssistAmbientLux(long time) {
        if (isAssistSuppressedByTorch(time) || mAssistRingBuffer.size() == 0) {
            return;
        }
        if (!mAssistLuxValid) {
            final long warmedUpTime = mController.mLightSensorWarmUpTimeConfig + mAssistEnableTime;
            if (time < warmedUpTime) {
                mPolicyHandler.sendEmptyMessageAtTime(MSG_UPDATE_ASSIST_LUX, warmedUpTime);
                return;
            }
            // DualSensorPolicy#setAmbientLuxWhenInvalid(HANDLE_ASSIST_LUX_EVENT)
            measureAssistLux(time);
            mAssistRawSlowLux = mAssistRawFastLux;
            mAssistSlowLux = mAssistFastLux;
            if ((isUsingMainSensor() && mAssistFastLux > mController.mAmbientBrighteningThreshold)
                    || (mUseSensor == MIUI_USE_ASSIST_SENSOR
                            && mAssistFastLux >= mAssistBrighteningThreshold
                            && mAssistFastLux > mMainFastLux)) {
                mUseSensor = MIUI_USE_ASSIST_SENSOR;
                applyAmbientLux(false, mAssistFastLux, true, true);
            }
            updateAssistThresholds();
            mAssistLuxValid = true;
        }

        // DualSensorPolicy#updateDualSensorPolicy(HANDLE_ASSIST_LUX_EVENT)
        measureAssistLux(time);
        final boolean small = mAssistFastLux < mAssistBrighteningThreshold;
        final float assistBrighteningThreshold = small
                ? mAssistBrighteningSmallThreshold : mAssistBrighteningThreshold;
        long nextBrightenTransition = nextAssistBrighteningTransition(time,
                assistBrighteningThreshold, brighteningDebounce(time, small));
        long nextDarkenTransition = nextAssistDarkeningTransition(time);
        if ((mAssistSlowLux >= assistBrighteningThreshold
                && mAssistFastLux >= assistBrighteningThreshold
                && nextBrightenTransition <= time)
                || (mAssistFastLux <= mAssistDarkeningThreshold
                        && nextDarkenTransition <= time)) {
            if ((isUsingMainSensor() && mAssistSlowLux > mController.mAmbientBrighteningThreshold
                    && mAssistFastLux > mController.mAmbientBrighteningThreshold)
                    || (mUseSensor == MIUI_USE_ASSIST_SENSOR
                            && mAssistFastLux > mMainFastLux)) {
                mUseSensor = MIUI_USE_ASSIST_SENSOR;
                applyAmbientLux(false, mAssistFastLux, true, true);
            } else if (mUseSensor == MIUI_USE_ASSIST_SENSOR) {
                mUseSensor = MIUI_USE_MAIN_SENSOR;
                settleFrontLux();
                applyAmbientLux(false, mMainFastLux, true, true);
            }
            updateAssistThresholds();
            nextBrightenTransition = nextAssistBrighteningTransition(time,
                    mAssistBrighteningThreshold, brighteningDebounce(time, false));
            nextDarkenTransition = nextAssistDarkeningTransition(time);
        }
        final long nextTransitionTime = Math.min(nextDarkenTransition, nextBrightenTransition);
        mPolicyHandler.sendEmptyMessageAtTime(MSG_UPDATE_ASSIST_LUX,
                nextTransitionTime > time ? nextTransitionTime
                        : time + mController.mNormalLightSensorRate);
    }

    // TouchCoverProtectionHelper: in landscape a finger over the front ALS area drops its
    // samples while it touches there and for a moment after
    boolean isTouchCoverProtectionActive() {
        return mTouchingInArea || mController.mClock.uptimeMillis() - mLastTouchInAreaTime
                < MIUI_TOUCH_EVENT_DEBOUNCE_MS;
    }

    // AutomaticBrightnessControllerImpl.dropDecreaseLuxIfNeeded
    boolean dropDecreaseLuxInGame() {
        if (!mGameActive) {
            return false;
        }
        final long now = mController.mClock.uptimeMillis();
        return now - mEnterGameTime <= MIUI_GAME_ENTER_DROP_MS
                || now - mLastTouchInAreaTime <= MIUI_GAME_TOUCH_DROP_MS;
    }

    private void updateGameActive() {
        final boolean active = Settings.Secure.getIntForUser(mController.mContext.getContentResolver(),
                MIUI_GAMING_MODE_ACTIVE, 0, UserHandle.USER_CURRENT) != 0;
        if (active && !mGameActive) {
            mEnterGameTime = mController.mClock.uptimeMillis();
        }
        if (active != mGameActive) {
            Slog.i(TAG, "game scene " + (active ? "on" : "off"));
        }
        mGameActive = active;
    }

    private void setTouchTrackingEnabled(boolean enable) {
        mTouchHandler.post(() -> updateTouchTracking(enable));
    }

    private void updateTouchTracking(boolean enable) {
        if (enable && mInputMonitor == null) {
            try {
                mInputMonitor = mController.mContext.getSystemService(InputManager.class)
                        .monitorGestureInput("abc-touch-cover", Display.DEFAULT_DISPLAY);
                mInputReceiver = new InputEventReceiver(mInputMonitor.getInputChannel(),
                        mTouchHandler.getLooper()) {
                    @Override
                    public void onInputEvent(InputEvent event) {
                        if (event instanceof MotionEvent) {
                            onTouchEvent((MotionEvent) event);
                        }
                        finishInputEvent(event, false /* handled */);
                    }
                };
            } catch (Exception e) {
                Slog.w(TAG, "touch monitor unavailable", e);
                mInputMonitor = null;
                return;
            }
            mController.mContext.getSystemService(DisplayManager.class)
                    .registerDisplayListener(mDisplayListener, mTouchHandler);
            updateTouchCoverRect();
        } else if (!enable && mInputMonitor != null) {
            mController.mContext.getSystemService(DisplayManager.class)
                    .unregisterDisplayListener(mDisplayListener);
            mInputReceiver.dispose();
            mInputReceiver = null;
            mInputMonitor.dispose();
            mInputMonitor = null;
            mPointersInArea = 0;
            mTouchingInArea = false;
        }
    }

    private void onTouchEvent(MotionEvent event) {
        if (!event.isTouchEvent()) {
            return;
        }
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE:
            case MotionEvent.ACTION_POINTER_DOWN:
                for (int i = 0; i < event.getPointerCount(); i++) {
                    final int bit = 1 << event.getPointerId(i);
                    if (mTouchCoverRect.contains(Math.round(event.getX(i)),
                            Math.round(event.getY(i)))) {
                        mPointersInArea |= bit;
                    } else {
                        mPointersInArea &= ~bit;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mPointersInArea = 0;
                break;
            case MotionEvent.ACTION_POINTER_UP:
                mPointersInArea &= ~(1 << event.getPointerId(event.getActionIndex()));
                break;
        }
        mTouchingInArea = mPointersInArea != 0;
        if (mTouchingInArea) {
            mLastTouchInAreaTime = mController.mClock.uptimeMillis();
        }
    }

    private void updateTouchCoverRect() {
        final DisplayInfo info = LocalServices.getService(DisplayManagerInternal.class)
                .getDisplayInfo(Display.DEFAULT_DISPLAY);
        if (info == null) {
            return;
        }
        final float physicalWidth = info.getMode().getPhysicalWidth();
        final float physicalHeight = info.getMode().getPhysicalHeight();
        if (mTouchCoverRectConfig[2] <= mTouchCoverRectConfig[0]
                || mTouchCoverRectConfig[3] <= mTouchCoverRectConfig[1]) {
            mTouchCoverRect.setEmpty();
            return;
        }
        // Only in landscape, where the hand holding the phone covers the sensor
        if (info.rotation == Surface.ROTATION_90) {
            mTouchCoverRect.set(mTouchCoverRectConfig[1], (int) (physicalWidth
                    - mTouchCoverRectConfig[2]), mTouchCoverRectConfig[3],
                    (int) (physicalWidth - mTouchCoverRectConfig[0]));
            mTouchCoverRect.scale(info.logicalHeight / physicalWidth);
        } else if (info.rotation == Surface.ROTATION_270) {
            mTouchCoverRect.set((int) (physicalHeight - mTouchCoverRectConfig[3]),
                    mTouchCoverRectConfig[0], (int) (physicalHeight
                            - mTouchCoverRectConfig[1]), mTouchCoverRectConfig[2]);
            mTouchCoverRect.scale(info.logicalHeight / physicalWidth);
        } else {
            mTouchCoverRect.setEmpty();
        }
    }

    void dump(PrintWriter pw) {
        pw.println("  MiuiAmbientPolicy:");
        pw.println("    mAssistSensor=" + mAssistSensor.getName()
                + " (type=" + mAssistSensor.getType()
                + ", stringType=" + mAssistSensor.getStringType() + ")");
        pw.println("    mHbmMinLux=" + mHbmMinLux
                + ", mTouchCoverRectConfig=" + Arrays.toString(mTouchCoverRectConfig));
        pw.println("    mUseSensor=" + (isUsingMainSensor() ? "main"
                : mUseSensor == MIUI_USE_ASSIST_SENSOR ? "assist" : "invalid"));
        pw.println("    mMainFastLux=" + mMainFastLux + ", mMainSlowLux=" + mMainSlowLux);
        pw.println("    mAssistFastLux=" + mAssistFastLux + ", mAssistSlowLux="
                + mAssistSlowLux + ", mAssistRawFastLux=" + mAssistRawFastLux
                + ", mAssistRawSlowLux=" + mAssistRawSlowLux + ", mFrontLux=" + mFrontLux);
        pw.println("    mAmbientBrighteningSmallThreshold="
                + mController.mAmbientBrighteningSmallThreshold);
        pw.println("    mAssistBrighteningThreshold=" + mAssistBrighteningThreshold
                + ", mAssistBrighteningSmallThreshold=" + mAssistBrighteningSmallThreshold
                + ", mAssistDarkeningThreshold=" + mAssistDarkeningThreshold);
        pw.println("    mAssistRingBuffer=" + mAssistRingBuffer);
        pw.println("    mTorchOn=" + !mActiveTorchIds.isEmpty()
                + ", mActiveTorchIds=" + mActiveTorchIds
                + ", mTouchCoverRect=" + mTouchCoverRect
                + ", isTouchCoverProtectionActive=" + isTouchCoverProtectionActive());
        pw.println("    mGameActive=" + mGameActive + ", dropDecreaseLuxInGame="
                + dropDecreaseLuxInGame());
    }
}
