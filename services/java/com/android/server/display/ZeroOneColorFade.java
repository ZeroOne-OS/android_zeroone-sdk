/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display;

import android.animation.ObjectAnimator;
import android.animation.TimeInterpolator;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * The movement of the screen on and off animations. A new style whose shader uses smoothstep() must
 * be added to the lists here.
 */
final class ZeroOneColorFade {
    private ZeroOneColorFade() {
    }

    static final int ON_DURATION_MS = 460;

    // The panel is lit by the first level above 0, and that takes a few frames. The reveal stays
    // closed for that long, otherwise its beginning is never seen.
    private static final float COLOR_FADE_ON_HOLD_FRACTION =
            40f / ON_DURATION_MS;
    private static final float COLOR_FADE_ON_HOLD_LEVEL = 0.001f;

    /**
     * Whether the shader eases the movement of this screen-off style itself. Such a style needs a
     * linear level: eased twice, it stands still, jumps and stands still again.
     */
    private static boolean isScreenOffStyleEased(int style) {
        return switch (style) {
            case 1, 3, 4, 5, 6, 7, 8, 10 -> true;
            default -> false;
        };
    }

    /** Same as {@link #isScreenOffStyleEased}, for the screen-on styles. */
    private static boolean isScreenOnStyleEased(int style) {
        return switch (style) {
            case 2, 3, 5, 6, 7, 8 -> true;
            default -> false;
        };
    }

    static void updateInterpolators(ObjectAnimator colorOffAnimator,
            ObjectAnimator colorOnAnimator, int screenOffStyle, int screenOnStyle) {
        if (colorOffAnimator != null) {
            colorOffAnimator.setInterpolator(isScreenOffStyleEased(screenOffStyle)
                    ? new LinearInterpolator() : new AccelerateDecelerateInterpolator());
        }
        if (colorOnAnimator != null) {
            final TimeInterpolator reveal = isScreenOnStyleEased(screenOnStyle)
                    ? new LinearInterpolator() : new DecelerateInterpolator(1.2f);
            colorOnAnimator.setInterpolator(fraction -> {
                if (fraction <= 0f) {
                    return 0f;
                }
                if (fraction <= COLOR_FADE_ON_HOLD_FRACTION) {
                    return COLOR_FADE_ON_HOLD_LEVEL;
                }
                return Math.max(COLOR_FADE_ON_HOLD_LEVEL, reveal.getInterpolation(
                        (fraction - COLOR_FADE_ON_HOLD_FRACTION)
                                / (1f - COLOR_FADE_ON_HOLD_FRACTION)));
            });
        }
    }
}
