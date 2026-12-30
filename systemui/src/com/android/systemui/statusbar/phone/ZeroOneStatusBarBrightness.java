/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone;

import static com.android.settingslib.display.BrightnessUtils.GAMMA_SPACE_MAX;
import static com.android.settingslib.display.BrightnessUtils.convertGammaToLinearFloat;
import static com.android.settingslib.display.BrightnessUtils.convertLinearToGammaFloat;

import android.hardware.display.DisplayManager;
import android.os.AsyncTask;
import android.os.UserHandle;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import com.android.internal.display.BrightnessSynchronizer;
import com.android.internal.policy.SystemBarUtils;

/** Changes the brightness with a swipe over the status bar. */
final class ZeroOneStatusBarBrightness {
    private final CentralSurfacesImpl mSurfaces;

    ZeroOneStatusBarBrightness(CentralSurfacesImpl surfaces) {
        mSurfaces = surfaces;
    }

    static final int MSG_LONG_PRESS_BRIGHTNESS_CHANGE = 1004;
    private static final int BRIGHTNESS_CONTROL_LONG_PRESS_TIMEOUT = 750;

    // ms
    private static final int BRIGHTNESS_CONTROL_LINGER_THRESHOLD = 20;
    DisplayManager mDisplayManager;

    float mMinimumBacklight;
    float mMaximumBacklight;

    private int mInitialTouchX;
    private int mInitialTouchY;

    private int mLinger;
    private int mQuickQsOffsetHeight;

    private boolean mBrightnessChanged;
    private float mCurrentBrightness;

    private float mBrightnessAtTouchStart = -1f;
    boolean mBrightnessControl;

    boolean mBrightnessControlLockscreen;
    private boolean mBrightnessStealing;

    private boolean mBrightnessRejectedThisGesture;
    private boolean mBrightnessGestureTracking;

    private float mBrightnessDownRawX;
    private float mBrightnessDownRawY;

    private void adjustBrightness(int x) {
        mBrightnessChanged = true;
        if (mBrightnessAtTouchStart < 0f) {
            mBrightnessAtTouchStart = mCurrentBrightness;
            mInitialTouchX = x;
            return;
        }
        float delta = ((float) (x - mInitialTouchX)) / mSurfaces.getDisplayWidth();
        float gamma = convertLinearToGammaFloat(mBrightnessAtTouchStart,
                mMinimumBacklight, mMaximumBacklight) / (float) GAMMA_SPACE_MAX;
        float value = Math.min(1f, Math.max(0f, gamma + delta));
        final float val = convertGammaToLinearFloat(
                Math.round(value * GAMMA_SPACE_MAX), mMinimumBacklight, mMaximumBacklight);
        mCurrentBrightness = val;
        mDisplayManager.setTemporaryBrightness(mSurfaces.mDisplayId, val);
        AsyncTask.execute(new Runnable() {
            @Override
            public void run() {
                Settings.System.putIntForUser(mSurfaces.mContext.getContentResolver(),
                        Settings.System.SCREEN_BRIGHTNESS,
                        BrightnessSynchronizer.brightnessFloatToInt(val),
                        UserHandle.USER_CURRENT);
            }
        });
    }

    void brightnessControl(MotionEvent event) {
        final int action = event.getAction();
        final int x = (int) event.getRawX();
        final int y = (int) event.getRawY();
        if (action == MotionEvent.ACTION_DOWN) {
            startBrightnessTracking(x, y, false /* force */);
        } else if (action == MotionEvent.ACTION_MOVE) {
            // Cutout devices have a status bar taller than quick_qs_offset_height. Once a
            // brightness swipe is in progress, keep tracking X even if the finger dips below
            // the bar — otherwise left-swipes (decrease) die as the thumb naturally drifts down.
            final boolean alreadyAdjusting =
                    mLinger > BRIGHTNESS_CONTROL_LINGER_THRESHOLD
                            || mBrightnessChanged
                            || mBrightnessStealing;
            if (alreadyAdjusting || y < getBrightnessTouchHeight()) {
                if (alreadyAdjusting) {
                    adjustBrightness(x);
                } else {
                    final int xDiff = Math.abs(x - mInitialTouchX);
                    final int yDiff = Math.abs(y - mInitialTouchY);
                    final int touchSlop = ViewConfiguration.get(mSurfaces.mContext).getScaledTouchSlop();
                    if (yDiff > xDiff && yDiff > touchSlop) {
                        mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
                        mLinger = 0;
                    } else if (xDiff >= yDiff) {
                        mLinger++;
                    }
                    if (xDiff > touchSlop || yDiff > touchSlop) {
                        mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
                    }
                }
            } else {
                mLinger = 0;
                mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
            }
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL) {
            mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
        }
    }

    private void startBrightnessTracking(int x, int y, boolean force) {
        if (!force && y >= getBrightnessTouchHeight()) {
            return;
        }
        mLinger = 0;
        mInitialTouchX = x;
        mInitialTouchY = y;
        mCurrentBrightness = mDisplayManager.getBrightness(mSurfaces.mDisplayId);
        mBrightnessAtTouchStart = -1f;
        mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
        mSurfaces.mMessageRouter.sendMessageDelayed(MSG_LONG_PRESS_BRIGHTNESS_CHANGE,
                BRIGHTNESS_CONTROL_LONG_PRESS_TIMEOUT);
    }

    private int getBrightnessTouchHeight() {
        mQuickQsOffsetHeight = mSurfaces.mContext.getResources().getDimensionPixelSize(
                com.android.internal.R.dimen.quick_qs_offset_height);
        return Math.max(SystemBarUtils.getStatusBarHeight(mSurfaces.mContext), mQuickQsOffsetHeight);
    }

    void onBrightnessChanged(boolean upOrCancel) {
        if (mBrightnessChanged && upOrCancel) {
            mBrightnessChanged = false;
            if (mSurfaces.mShadeController.isExpandedVisible()) {
                mSurfaces.getNotificationShadeWindowViewController().fling(10, false, false);
            }
            mDisplayManager.setBrightness(mSurfaces.mDisplayId, mCurrentBrightness);
        }
    }

    void cancelBrightnessControl() {
        mSurfaces.mMessageRouter.cancelMessages(MSG_LONG_PRESS_BRIGHTNESS_CHANGE);
        mLinger = 0;
        mBrightnessChanged = false;
        mBrightnessAtTouchStart = -1f;
        mBrightnessStealing = false;
        mBrightnessGestureTracking = false;
    }

    boolean isStatusBarBrightnessControlEnabled() {
        if (!mBrightnessControl) {
            return false;
        }
        if (isBrightnessControlOnLockscreen()) {
            return mBrightnessControlLockscreen;
        }
        return true;
    }

    boolean handleStatusBarBrightnessTouch(MotionEvent event) {
        if (!mBrightnessControl) {
            return false;
        }

        final int action = event.getActionMasked();
        final float x = event.getRawX();
        final float y = event.getRawY();
        final int statusBarHeight = SystemBarUtils.getStatusBarHeight(mSurfaces.mContext);
        final int touchSlop = ViewConfiguration.get(mSurfaces.mContext).getScaledTouchSlop();

        switch (action) {
            case MotionEvent.ACTION_DOWN: {
                mBrightnessStealing = false;
                mBrightnessGestureTracking = false;
                mBrightnessRejectedThisGesture = isBrightnessControlOnLockscreen()
                        && !mBrightnessControlLockscreen;
                mBrightnessDownRawX = x;
                mBrightnessDownRawY = y;
                if (!mBrightnessRejectedThisGesture && y < statusBarHeight) {
                    mBrightnessGestureTracking = true;
                    brightnessControl(event);
                } else {
                    mBrightnessRejectedThisGesture = true;
                }
                return false;
            }
            case MotionEvent.ACTION_MOVE: {
                if (mBrightnessRejectedThisGesture) {
                    return false;
                }
                if (!mBrightnessGestureTracking) {
                    if (y >= statusBarHeight) {
                        mBrightnessRejectedThisGesture = true;
                        return false;
                    }
                    mBrightnessGestureTracking = true;
                    mBrightnessDownRawX = x;
                    mBrightnessDownRawY = y;
                    startBrightnessTracking((int) x, (int) y, true /* force */);
                    brightnessControl(event);
                    return false;
                }
                final float dx = Math.abs(x - mBrightnessDownRawX);
                final float dy = Math.abs(y - mBrightnessDownRawY);
                // Prefer brightness whenever the swipe is at least as horizontal as vertical.
                // Shade expansion still wins for clearly downward swipes.
                if (!mBrightnessStealing && dy > touchSlop && dy > dx) {
                    mBrightnessRejectedThisGesture = true;
                    cancelBrightnessControl();
                    return false;
                }
                if (mBrightnessStealing) {
                    if (mBrightnessAtTouchStart < 0f && mLinger == 0) {
                        startBrightnessTracking((int) x, (int) y, true /* force */);
                    }
                    brightnessControl(event);
                    return true;
                }
                brightnessControl(event);
                if ((dx > touchSlop && dx >= dy) || mLinger > BRIGHTNESS_CONTROL_LINGER_THRESHOLD
                        || mBrightnessChanged) {
                    mBrightnessStealing = true;
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                final boolean steal = mBrightnessStealing || mBrightnessChanged;
                if (mBrightnessGestureTracking) {
                    brightnessControl(event);
                    onBrightnessChanged(true);
                }
                cancelBrightnessControl();
                mBrightnessRejectedThisGesture = false;
                return steal;
            }
            default:
                return false;
        }
    }

    private boolean isBrightnessControlOnLockscreen() {
        return mSurfaces.mKeyguardStateController.isShowing() && !mSurfaces.mKeyguardStateController.isOccluded();
    }

    void onLongPressBrightnessChange() {
        mSurfaces.mShadeController.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        adjustBrightness(mInitialTouchX);
        mLinger = BRIGHTNESS_CONTROL_LINGER_THRESHOLD + 1;
    }
}
