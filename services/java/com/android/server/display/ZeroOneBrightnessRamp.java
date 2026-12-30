/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display;

import android.os.SystemProperties;

import com.android.server.display.brightness.BrightnessReason;
import com.android.server.display.brightness.DisplayBrightnessController;

/** How fast the screen follows the light: the curves of HyperOS. */
final class ZeroOneBrightnessRamp {
    private final DisplayBrightnessController mDisplayBrightnessController;

    ZeroOneBrightnessRamp(DisplayBrightnessController displayBrightnessController) {
        mDisplayBrightnessController = displayBrightnessController;
    }

    // Opt-in per device via IS_DEVICE_SUPPORT_SMOOTH_DARKENING -> ro.zeroone.display.smooth_darkening.
    // Moves automatic brightness as HyperOS does (RampRateController#getBrighteningRate and
    // #getDarkeningRate, miui-services.jar of onyx), with a speed that follows the brightness on
    // the way. Brightening takes 4 s, of which it only spends a part on the range up to 35 nits,
    // where a change is seen most. Darkening is slow enough that a short dip of the light sensor
    // barely shows before the light comes back.
    private static final String PROP_SMOOTH_DARKENING = "ro.zeroone.display.smooth_darkening";

    private final boolean mSmoothAutoRampEnabled =
            SystemProperties.getBoolean(PROP_SMOOTH_DARKENING, false);
    private static final float MIUI_BRIGHTEN_SECONDS = 4f;

    private static final float MIUI_BRIGHTEN_DARK_NITS = 35f;
    private static final float MIUI_BRIGHTEN_INDOOR_NITS = 87.45f;

    private static final float MIUI_BRIGHTEN_OUTDOOR_NITS = 265f;

    // Until when the 35 nits are reached on the way to an outdoor target, and until when they are
    // on the way to an indoor one. The latter is also when an outdoor target passes 87.45 nits
    private static final float MIUI_BRIGHTEN_FIRST_SECONDS = 0.8f;
    private static final float MIUI_BRIGHTEN_SECOND_SECONDS = 1.8f;

    // Below each of these it darkens by the factor B per 1/24 s
    private static final float[] MIUI_DARKEN_NITS =
            {800f, 251f, 150f, 100f, 70f, 50f, 40f, 30f, 28.5f};

    private static final float[] MIUI_DARKEN_B =
            {0.9887f, 0.992f, 0.995f, 0.9965f, 0.9973f, 0.9979f, 0.9982f, 0.999f, 0.996f};
    private static final float MIUI_DARKEN_TIME_SCALE = 24f;

    // One step of the 14 bit backlight per second
    private static final float MIUI_MINIMUM_RAMP_RATE = 1f / 16383f;

    // config_allow_fast_rate_ratio and config_allow_fast_rate_value
    private static final float MIUI_FAST_BRIGHTEN_RATIO = 0.6f;
    private static final float MIUI_FAST_BRIGHTEN_NITS = 55.5f;

    final RampAnimator.RampCurve curve = this::getSmoothAutoRampRate;

    /** Whether an automatic brightness change from current to target follows the curves below. */
    boolean shouldUse(AutomaticBrightnessController autoBrightness, BrightnessReason reason,
            float current, float target) {
        if (!mSmoothAutoRampEnabled || autoBrightness == null
                || reason.getReason() != BrightnessReason.REASON_AUTOMATIC) {
            return false;
        }
        final float currentNits = mDisplayBrightnessController.convertToNits(current);
        final float targetNits = mDisplayBrightnessController.convertToNits(target);
        if (!(currentNits > 0f) || !(targetNits > 0f)) {
            return false;
        }
        // Right after the screen turned on, a big step up is not slowed down
        return !(autoBrightness.isLightSensorJustEnabled()
                && targetNits >= currentNits * (1f + MIUI_FAST_BRIGHTEN_RATIO)
                && targetNits >= currentNits + MIUI_FAST_BRIGHTEN_NITS);
    }

    /** The speed of an automatic brightness change, see {@link RampAnimator.RampCurve}. */
    private float getSmoothAutoRampRate(float start, float current, float target) {
        final float rate = target > current ? getMiuiBrighteningRate(start, current, target)
                : getMiuiDarkeningRate(current, target);
        // Also for a rate that is not a number
        return rate > MIUI_MINIMUM_RAMP_RATE ? rate : MIUI_MINIMUM_RAMP_RATE;
    }

    private float getMiuiBrighteningRate(float start, float current, float target) {
        final float startNits = mDisplayBrightnessController.convertToNits(start);
        final float currentNits = mDisplayBrightnessController.convertToNits(current);
        final float targetNits = mDisplayBrightnessController.convertToNits(target);
        final boolean outdoor = targetNits >= MIUI_BRIGHTEN_OUTDOOR_NITS;
        if (startNits < MIUI_BRIGHTEN_DARK_NITS) {
            if (targetNits < MIUI_BRIGHTEN_DARK_NITS) {
                return (target - start) / MIUI_BRIGHTEN_SECONDS;
            }
            final float darkEnd =
                    mDisplayBrightnessController.getBrightnessFromNits(MIUI_BRIGHTEN_DARK_NITS);
            final float darkSeconds =
                    outdoor ? MIUI_BRIGHTEN_FIRST_SECONDS : MIUI_BRIGHTEN_SECOND_SECONDS;
            if (currentNits < MIUI_BRIGHTEN_DARK_NITS) {
                return (darkEnd - start) / darkSeconds;
            }
            if (!outdoor) {
                return getExponentialRate(darkEnd, target, current,
                        MIUI_BRIGHTEN_SECONDS - darkSeconds);
            }
            if (currentNits < MIUI_BRIGHTEN_INDOOR_NITS) {
                return getExponentialRate(darkEnd, mDisplayBrightnessController
                        .getBrightnessFromNits(MIUI_BRIGHTEN_INDOOR_NITS), current,
                        MIUI_BRIGHTEN_SECOND_SECONDS - darkSeconds);
            }
        } else if (!outdoor || startNits >= MIUI_BRIGHTEN_OUTDOOR_NITS) {
            return getExponentialRate(start, target, current, MIUI_BRIGHTEN_SECONDS);
        } else if (currentNits < MIUI_BRIGHTEN_INDOOR_NITS) {
            return getExponentialRate(start, mDisplayBrightnessController
                    .getBrightnessFromNits(MIUI_BRIGHTEN_INDOOR_NITS), current,
                    MIUI_BRIGHTEN_SECOND_SECONDS);
        }
        return getExponentialRate(mDisplayBrightnessController
                .getBrightnessFromNits(MIUI_BRIGHTEN_INDOOR_NITS), target, current,
                MIUI_BRIGHTEN_SECONDS - MIUI_BRIGHTEN_SECOND_SECONDS);
    }

    /** The speed at current of a ramp that grows by the same factor in each moment. */
    private static float getExponentialRate(float from, float to, float current, float seconds) {
        return (float) (Math.log(to / from) / seconds * current);
    }

    private float getMiuiDarkeningRate(float current, float target) {
        final float currentNits = mDisplayBrightnessController.convertToNits(current);
        final float targetNits = mDisplayBrightnessController.convertToNits(target);
        int index = 0;
        while (index < MIUI_DARKEN_NITS.length - 1 && currentNits < MIUI_DARKEN_NITS[index + 1]) {
            index++;
        }
        final double nitsPerSecond =
                -Math.log(MIUI_DARKEN_B[index]) * MIUI_DARKEN_TIME_SCALE * currentNits;
        return (float) (nitsPerSecond * (current - target) / (currentNits - targetNits));
    }
}
