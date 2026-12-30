/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.theme;

import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CATEGORY_BG_COLOR;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_CHROMA_FACTOR;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_LUMINANCE_FACTOR;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_TINT_BACKGROUND;
import static com.android.systemui.theme.ThemeOverlayApplier.OVERLAY_WHOLE_PALETTE;

import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import com.android.systemui.util.settings.SecureSettings;

import org.json.JSONException;
import org.json.JSONObject;

/** What was picked for the colors of the system, next to the source color and the style. */
final class ZeroOneThemeChoices {
    private static final String TAG = "ZeroOneThemeChoices";

    private final JSONObject mChoices;

    ZeroOneThemeChoices(SecureSettings settings, int userId) {
        final String json = settings.getStringForUser(
                Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES, userId);
        JSONObject choices = new JSONObject();
        if (!TextUtils.isEmpty(json)) {
            try {
                choices = new JSONObject(json);
            } catch (JSONException e) {
                Log.i(TAG, "Failed to parse THEME_CUSTOMIZATION_OVERLAY_PACKAGES.", e);
            }
        }
        mChoices = choices;
    }

    private float getFactor(String key) {
        final float factor = (float) mChoices.optDouble(key, 1d);
        return factor != 0f ? factor : 1f;
    }

    float getLuminanceFactor() {
        return getFactor(OVERLAY_LUMINANCE_FACTOR);
    }

    float getChromaFactor() {
        return getFactor(OVERLAY_CHROMA_FACTOR);
    }

    boolean isWholePalette() {
        return mChoices.optInt(OVERLAY_WHOLE_PALETTE, 0) == 1;
    }

    boolean isTintBackground() {
        return mChoices.optInt(OVERLAY_TINT_BACKGROUND, 0) == 1;
    }

    /** The color behind everything, or null for the one of the theme. */
    Integer getBackgroundColor() {
        final int color = mChoices.optInt(OVERLAY_CATEGORY_BG_COLOR);
        return color != 0 ? color : null;
    }
}
