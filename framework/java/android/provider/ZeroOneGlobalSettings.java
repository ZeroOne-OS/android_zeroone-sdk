/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.provider;

import android.annotation.Hide;
import android.provider.Settings.Readable;

/**
 * The keys that ZeroOne adds to {@link Settings.Global}, which has this as an interface: use them as
 * Settings.Global.NAME.
 */
@Hide
public interface ZeroOneGlobalSettings {
    /**
     * The games ZeroFrame makes frames for: package names separated by commas. ZeroEngine
     * writes it, GraphicsEnvironment reads it when a game starts.
     */
    @Hide
    @Readable
    public static final String ZEROFRAME_GAMES = "zeroframe_games";

    /**
     * Whether refresh rate should be switched to 60Hz on power save mode.
     */
    @Hide
    public static final String LOW_POWER_REFRESH_RATE = "low_power_rr_switch";

    /**
     * Control whether FLAG_SECURE is ignored for all windows.
     */
    @Hide
    @Readable
    public static final String WINDOW_IGNORE_SECURE = "window_ignore_secure";

    /**
     * Control whether to hide screen capture status from apps.
     */
    @Hide
    public static final String HIDE_SCREEN_CAPTURE_STATUS = "hide_screen_capture_status";

    /**
     * The amount of time in milliseconds before wifi is turned off
     */
    @Hide
    public static final String WIFI_OFF_TIMEOUT = "wifi_off_timeout";

    /**
     * The amount of time in milliseconds before bluetooth is turned off
     */
    @Hide
    public static final String BLUETOOTH_OFF_TIMEOUT = "bluetooth_off_timeout";
}
