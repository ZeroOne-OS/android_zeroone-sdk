/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.provider;

import android.annotation.Hide;
import android.provider.Settings.Readable;

/**
 * The keys that ZeroOne adds to {@link Settings.Secure}, which has this as an interface: use them as
 * Settings.Secure.NAME.
 */
@Hide
public interface ZeroOneSecureSettings {
    /**
     * Indicates whether doze turns on automatically
     * 0 = disabled (default)
     * 1 = from sunset to sunrise
     * 2 = custom time
     * 3 = from sunset till a time
     * 4 = from a time till sunrise
     */
    @Hide
    @Readable
    public static final String DOZE_ALWAYS_ON_AUTO_MODE = "doze_always_on_auto_mode";

    /**
     * The custom time {@link DOZE_ALWAYS_ON} should be on at
     * Only relevant when {@link DOZE_ALWAYS_ON_AUTO_MODE} is set to 2 and above
     * 0 = Disabled (default)
     * format: HH:mm,HH:mm (since,till)
     */
    @Hide
    @Readable
    public static final String DOZE_ALWAYS_ON_AUTO_TIME = "doze_always_on_auto_time";

    /**
     * Pulse notifications on tilt
     */
    @Hide
    public static final String DOZE_TILT_GESTURE = "doze_tilt_gesture";

    /**
     * Pulse notifications on hand wave
     */
    @Hide
    public static final String DOZE_HANDWAVE_GESTURE = "doze_handwave_gesture";

    /**
     * Pulse notifications on removal from pocket
     */
    @Hide
    public static final String DOZE_POCKET_GESTURE = "doze_pocket_gesture";

    /**
     * Wake up instead of pulsing notifications
     */
    @Hide
    public static final String RAISE_TO_WAKE_GESTURE = "raise_to_wake_gesture";

    /**
     * Vibrate when pulsing notifications on gesture
     */
    @Hide
    public static final String DOZE_GESTURE_VIBRATE = "doze_gesture_vibrate";

    /**
     * Display color balance for the red channel, from 0 to 255.
     */
    @Hide
    public static final String DISPLAY_COLOR_BALANCE_RED = "display_color_balance_red";

    /**
     * Display color balance for the green channel, from 0 to 255.
     */
    @Hide
    public static final String DISPLAY_COLOR_BALANCE_GREEN = "display_color_balance_green";

    /**
     * Display color balance for the blue channel, from 0 to 255.
     */
    @Hide
    public static final String DISPLAY_COLOR_BALANCE_BLUE = "display_color_balance_blue";

    /**
     * Display color temperature in Kelvin, from 3000 to 9000, defaults to 6500.
     */
    @Hide
    public static final String DISPLAY_COLOR_TEMPERATURE = "display_color_temperature";

    /**
     * Display color saturation in int, from 0 to 200, defaults to 100.
     */
    @Hide
    public static final String DISPLAY_COLOR_SATURATION = "display_color_saturation";

    /**
     * Display hue adjustment in degrees, from -180 to 180, defaults to 0.
     */
    @Hide
    public static final String DISPLAY_COLOR_HUE = "display_color_hue";

    /**
     * Display picture contrast adjustment in int, from 50 to 200, defaults to 100.
     */
    @Hide
    public static final String DISPLAY_COLOR_CONTRAST = "display_color_contrast";

    /**
     * Display picture brightness adjustment in int, from 50 to 200, defaults to 100.
     */
    @Hide
    public static final String DISPLAY_COLOR_BRIGHTNESS = "display_color_brightness";

    /**
     * Control display engine mode.
     */
    @Hide
    public static final String DISPLAY_ENGINE_MODE = "display_engine_mode";

    /**
     * How IMS voice indicators are shown in the status bar: {@code 0} = integrated (HD next to
     * signal, VoWiFi on Wi-Fi row), {@code 1} = dedicated status bar icons (VoLTE / VoNR /
     * VoWiFi slots).
     */
    @Hide
    public static final String STATUS_BAR_IMS_INDICATOR_STYLE = "status_bar_ims_indicator_style";

    /**
     * Volume dialog haptic feedback
     */
    @Hide
    public static final String VOLUME_DIALOG_HAPTIC_FEEDBACK = "volume_dialog_haptic_feedback";

    @Hide
    public static final String ZEROONE_VOLUME_HUSH_OFF = "off";

    @Hide
    public static final String ZEROONE_VOLUME_HUSH_NORMAL = "normal";

    @Hide
    public static final String ZEROONE_VOLUME_HUSH_VIBRATE = "vibrate";

    @Hide
    public static final String ZEROONE_VOLUME_HUSH_MUTE = "mute";

    /**
     * User selectable keybox data.
     */
    @Hide
    @Readable
    public static final String KEYBOX_DATA = "keybox_data";

    /**
     * Packages that should use the device attestation implementation instead of the
     * configured keybox.
     */
    @Hide
    public static final String KEYBOX_EXCLUDED_PACKAGES = "keybox_excluded_packages";

    /**
     * Timestamp for user selectable keybox data.
     */
    @Hide
    @Readable
    public static final String KEYBOX_DATA_TIMESTAMP = "keybox_data_timestamp";

    /**
     * Whether automatic on-device Duck RKP keybox provisioning is enabled.
     */
    @Hide
    public static final String DUCK_RKP_ENABLED = "duck_rkp_enabled";

    /**
     * Persisted JSON state for automatic Duck RKP renewal/retry scheduling.
     */
    @Hide
    public static final String DUCK_RKP_AUTO_STATE = "duck_rkp_auto_state";

    /**
     * User selectable PIF data.
     */
    @Hide
    @Readable
    public static final String PIF_DATA = "pif_data";

    /**
     * Timestamp for user selectable PIF data.
     */
    @Hide
    @Readable
    public static final String PIF_DATA_TIMESTAMP = "pif_data_timestamp";

    /**
     * PIF data fetched from our repo.
     */
    @Hide
    @Readable
    public static final String FETCHED_PIF = "fetched_pif";

    /**
     * Per-apps device spoofing
     */
    @Hide
    @Readable
    public static final String PER_APPS_DEVICE_SPOOF = "per_apps_device_spoof";

    /**
     * Custom device spoof profiles for per-app spoofing
     */
    @Hide
    @Readable
    public static final String CUSTOM_SPOOF_PROFILES = "custom_spoof_profiles";

    @Hide
    @Readable
    public static final String PER_APPS_DEVICE_SPOOF_ENABLED = "per_apps_device_spoof_enabled";

    @Hide
    @Readable
    public static final String PER_APPS_DEVICE_SPOOF_CACHE = "per_apps_device_spoof_cache";

    /**
     * Whether advanced app spoofing (GPU/CPU model spoofing) is enabled
     */
    @Hide
    @Readable
    public static final String ADVANCED_APP_SPOOF_ENABLED = "advanced_app_spoof_enabled";

    /**
     * JSON configuration for advanced app spoofing (package -> GPU/CPU profiles)
     */
    @Hide
    @Readable
    public static final String ADVANCED_APP_SPOOF_CONFIG = "advanced_app_spoof_config";

    /**
     * Control whether to hide ADB and Developer settings enable status.
     */
    @Hide
    @Readable
    public static final String HIDE_DEVELOPER_STATUS = "hide_developer_status";

    /**
     * Control whether mock locations are reported as real locations to apps.
     */
    @Hide
    @Readable
    public static final String OVERRIDE_MOCK_LOCATION_RESTRICTION =
            "override_mock_location_restriction";

    /**
     * Whether to pulse ambient on new music tracks
     */
    @Hide
    public static final String PULSE_ON_NEW_TRACKS = "pulse_on_new_tracks";

    /**
     * Whether to show ambient instead of waking for the tap gesture
     */
    @Hide
    public static final String DOZE_TAP_GESTURE_AMBIENT = "doze_tap_gesture_ambient";

    /**
     * Whether to show ambient instead of waking for the pickup gesture
     * Do note quick pickup (device sensor) is already configured to do that
     */
    @Hide
    public static final String DOZE_PICK_UP_GESTURE_AMBIENT = "doze_pick_up_gesture_ambient";

    /**
     * Whether to vibrate for the dt2w gesture
     */
    @Hide
    public static final String DOZE_DOUBLE_TAP_GESTURE_VIBRATE = "doze_double_tap_gesture_vibrate";

    /**
     * Whether to vibrate for the tap gesture
     */
    @Hide
    public static final String DOZE_TAP_GESTURE_VIBRATE = "doze_tap_gesture_vibrate";

    /**
     * Whether to vibrate for the pickup gesture
     */
    @Hide
    public static final String DOZE_PICK_UP_GESTURE_VIBRATE = "doze_pick_up_gesture_vibrate";

    /**
     * Whether to show or hide the arrow for back gesture
     */
    @Hide
    public static final String BACK_GESTURE_ARROW = "back_gesture_arrow";

    /**
     * Whether or not to vibrate when back gesture is used
     */
    @Hide
    public static final String BACK_GESTURE_HAPTIC = "back_gesture_haptic";

    /**
     * Whether to enable DOZE only when charging
     */
    @Hide
    public static final String DOZE_ON_CHARGE = "doze_on_charge";

    /**
     * Whether to show the Wi-Fi standard (Wi-Fi 4/5/6/7) icon in the status bar.
     */
    @Hide
    public static final String SHOW_WIFI_STANDARD_ICON = "show_wifi_standard_icon";

    /**
     * Our GameSpace can't write to device_config directly [GTS]
     * Use this as intermediate to pass device_config property
     * from our GameSpace to com.android.server.app.GameManagerService
     * so we can set the device_config property from there.
     */
    @Hide
    public static final String GAME_OVERLAY = "game_overlay";

    /**
     * Show navigation space below IME
     */
    @Hide
    public static final String NAVBAR_IME_SPACE = "navbar_ime_space";

    /**
     * Control whether the process CPU info meter should be shown.
     */
    @Hide
    public static final String SHOW_CPU_OVERLAY = "show_cpu_overlay";

    /**
     * Whether to turn off Private DNS {@link #PRIVATE_DNS_MODE}
     * when a VPN is connected
     * <p>
     * Set to 1 for true and 0 for false. Default 0.
     */
    @Hide
    public static final String VPN_ENFORCE_DNS = "vpn_enforce_dns";

    /**
     * A setting used to store the last mode of {@link #PRIVATE_DNS_MODE}
     * used for {@link #VPN_ENFORCE_DNS}
     * Not for backup!
     */
    @Hide
    public static final String VPN_ENFORCE_DNS_STORE = "vpn_enforce_dns_store";

    /**
     * Pulse lockscreen music visualizer
     */
    @Hide
    public static final String LOCKSCREEN_PULSE_ENABLED = "lockscreen_pulse_enabled";

    /**
     * Pulse lockscreen music visualizer on ambient display
     */
    @Hide
    public static final String AMBIENT_PULSE_ENABLED = "ambient_pulse_enabled";

    @Hide
    public static final String PULSE_BAR_COUNT = "pulse_bar_count";

    @Hide
    public static final String PULSE_ROUNDED_BARS = "pulse_rounded_bars";

    @Hide
    public static final String PULSE_COLOR = "pulse_color";

    @Hide
    public static final String PULSE_CUSTOM_COLOR = "pulse_custom_color";

    @Hide
    public static final String PULSE_RENDERER = "pulse_renderer";

    @Hide
    public static final String PULSE_HAPTICS_ENABLED = "pulse_haptics_enabled";

    @Hide
    public static final String PULSE_HEIGHT_MULTIPLIER = "pulse_height_multiplier";

    /**
     * Whether to use edge cutout for edge devices
     */
    @Hide
    public static final String EDGE_CUTOUT = "edge_cutout";

    /**
     * Prohibit apps without MANAGE_EXTERNAL_STORAGE or MANAGE_MEDIA from accessing
     * location metadata in files, regardless of how such files are accessed or shared.
     * A nonexistent value will be treated as enabled.
     *
     * Type: int (0 to disable, 1 to enable)
     */
    @Hide
    public static final String STRICT_LOCATION_REDACTION = "strict_location_redaction";

    /**
     * The amount of time in milliseconds before camera is turned off
     */
    @Hide
    public static final String CAMERA_OFF_TIMEOUT = "camera_off_timeout";

    /**
     * The amount of time in milliseconds before mic is turned off
     */
    @Hide
    public static final String MIC_OFF_TIMEOUT = "mic_off_timeout";

    /**
     * Whether the microphone sensor-use dialog can unblock the microphone while the device is
     * locked. Default is disabled.
     *
     * Type: int (0 to disable, 1 to enable)
     */
    @Hide
    public static final String MIC_UNBLOCK_DIALOG_WHEN_LOCKED =
            "mic_unblock_dialog_when_locked";

    /**
     * Whether to show privacy indicators for microphone and camera.
     * Default value should be from DeviceConfig.
     */
    @Hide
    public static final String MIC_CAMERA_PRIVACY_INDICATORS_ENABLED = "mic_camera_privacy_indicators_enabled";

    /**
     * Whether to show privacy indicator for location.
     * Default value should be from DeviceConfig.
     */
    @Hide
    public static final String LOCATION_PRIVACY_INDICATOR_ENABLED = "location_privacy_indicator_enabled";

    /**
     * Data usage cycle type in QS footer.
     * 0 Daily   1 Weekly
     * Default 0.
     */
    @Hide
    public static final String QS_DATA_USAGE_CYCLE_TYPE = "qs_data_usage_cycle_type";

    /**
     * Edge grip suppression width level (1-5)
     */
    @Hide
    @Readable
    public static final String EDGE_GRIP_SUPPRESSION = "edge_grip_suppression";

    /**
     * Show lyric in status bar when playing music
     * <ul>
     *    <li> 0 = disabled </li>
     *    <li> 1 = enabled </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_SHOW_LYRIC = "status_bar_show_lyric";

    /**
     * Controls where status bar lyric is shown when playing music.
     * <ul>
     *    <li> 0 = replace the start-side status bar content </li>
     *    <li> 1 = show to the right of the clock, replacing notification app icons </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_POSITION = "status_bar_lyric_position";

    /**
     * Controls whether translated lyric text is shown when available.
     * <ul>
     *    <li> 0 = hidden </li>
     *    <li> 1 = shown </li>
     * </ul>
     *
     * When enabled, lyrics are translated on device into
     * {@link #STATUS_BAR_LYRIC_TRANSLATION_TARGET}. A translation supplied by the lyric source
     * is used only when the target language is Chinese and on-device translation is
     * unavailable.
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_SHOW_TRANSLATION =
            "status_bar_lyric_show_translation";

    /**
     * BCP-47 language tag for on-device lyric translation. {@code system} or an empty value
     * uses the current system locale.
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_TRANSLATION_TARGET =
            "status_bar_lyric_translation_target";

    /**
     * Controls whether missing on-device translation models may be downloaded off Wi-Fi.
     * <ul>
     *    <li> 0 = download on any network </li>
     *    <li> 1 = download only on Wi-Fi; use a model that is already on device otherwise </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_TRANSLATION_WIFI_ONLY =
            "status_bar_lyric_translation_wifi_only";

    /**
     * Controls whether word-timed lyrics are requested when available.
     * <ul>
     *    <li> 0 = use line-timed lyrics only </li>
     *    <li> 1 = prefer word-timed lyrics and fall back to line timing </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_WORD_TIMING =
            "status_bar_lyric_word_timing";

    /**
     * Controls whether the music app icon is hidden in clock-right lyric mode.
     * <ul>
     *    <li> 0 = show icon </li>
     *    <li> 1 = hide icon </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_HIDE_ICON_CLOCK_RIGHT =
            "status_bar_lyric_hide_icon_clock_right";

    /**
     * Semicolon-separated HTTPS base URLs for custom lyric sources. Each source must provide
     * GET /v1/lyrics?title=&artist=&album=&durationMs=&sourcePackage=&mediaId= and return
     * the standard lyric payload. GET /v2/lyrics with the same parameters is optional and may
     * return YRC word timing. An empty value prefers word-timed Apple Music lyrics and falls
     * back to line-synced lyrics from LRCLIB.
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_LYRIC_SOURCES = "status_bar_lyric_sources";

    /**
     * Whether the status bar internet speed indicator is shown.
     * <ul>
     *    <li> 0 = hidden </li>
     *    <li> 1 = shown </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_SHOW_NETWORK_SPEED = "status_bar_show_network_speed";

    /**
     * Minimum combined upload and download speed, in kilobytes per second, required before
     * the status bar internet speed indicator is shown. 0 shows the indicator whenever a
     * network is connected. Speeds at or below a positive value hide it.
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_NETWORK_SPEED_THRESHOLD =
            "status_bar_network_speed_threshold";

    /**
     * Whether a long press on an empty part of the lock screen opens Lock Studio.
     * <ul>
     *    <li> 0 = the long press does nothing </li>
     *    <li> 1 = opens Lock Studio (default) </li>
     * </ul>
     */
    @Hide
    @Readable
    public static final String LOCK_STUDIO_LONG_PRESS = "lock_studio_long_press";

    /**
     * Boolean value whether activate keyguard affordance shortcuts on short press
     */
    @Hide
    public static final String KEYGUARD_AFFORDANCE_SINGLE_TAP = "keyguard_affordance_single_tap";
}
