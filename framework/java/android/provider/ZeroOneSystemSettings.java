/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.provider;

import android.annotation.Hide;
import android.provider.Settings.Readable;

/**
 * The keys that ZeroOne adds to {@link Settings.System}, which has this as an interface: use them as
 * Settings.System.NAME.
 */
@Hide
public interface ZeroOneSystemSettings {
    /**
     * System window/activity transition animation preset matching ZeroLauncher styles:
     * "default", "coloros", "ios", "hyperos", "oneui", or "turbo".
     */
    @Hide
    public static final String SYSTEM_ANIMATION_PRESET = "system_animation_preset";

    /**
     * App opening transition style override (0=default, 1..11=OEM & custom styles).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ANIM_APP_OPEN = "zeroone_anim_app_open";

    /**
     * App closing transition style override (0=default, 1..11=OEM & custom styles).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ANIM_APP_CLOSE = "zeroone_anim_app_close";

    /**
     * Activity open/close transition style override (0=default, 1..9=OEM & custom styles).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ANIM_ACTIVITY = "zeroone_anim_activity";

    /**
     * ListView scrolling animation style (0=off, 1..11=RR8-style animations).
     */
    @Hide
    @Readable
    public static final String LISTVIEW_ANIMATION = "listview_animation";

    /**
     * ListView scrolling animation interpolator (0=default, 1..7).
     */
    @Hide
    @Readable
    public static final String LISTVIEW_INTERPOLATOR = "listview_interpolator";

    /**
     * System-wide blur intensity setting (0-200%, default 100% for system default).
     * Controls the intensity of blur effects throughout the system UI.
     * 0% = no blur, 100% = system default, 200% = double intensity.
     */
    @Hide
    public static final String BLUR_INTENSITY = "blur_intensity";

    /**
     * Size of the battery icon in the status bar, in percent (80-150, default 100).
     */
    @Hide
    public static final String STATUS_BAR_BATTERY_SIZE = "status_bar_battery_size";

    /**
     * Quick Settings slider track thickness style:
     * 0 = normal (default), 1 = thin, 2 = thick.
     */
    @Hide
    public static final String QS_SLIDER_THICKNESS = "qs_slider_thickness";

    /**
     * Quick Settings slider thumb shape:
     * 0 = bar (default), 1 = circle, 2 = pill, 3 = hidden.
     */
    @Hide
    public static final String QS_SLIDER_THUMB_SHAPE = "qs_slider_thumb_shape";

    /**
     * Hardware volume panel orientation style:
     * 0 = vertical side panel (default), 1 = horizontal top bar.
     */
    @Hide
    public static final String VOLUME_PANEL_STYLE = "volume_panel_style";

    /**
     * Custom heads-up notification corner radius in dp (0-32), or -1 for system default.
     */
    @Hide
    public static final String HEADS_UP_CORNER_RADIUS = "heads_up_corner_radius";

    /**
     * Whether to show edge lighting instead of heads-up notifications while playing games.
     * 0 = disabled (default), 1 = enabled.
     */
    @Hide
    public static final String EDGE_LIGHT_IN_GAME = "edge_light_in_game";

    /**
     * Whether heads-up notifications use the same blurred, translucent background as the
     * notification shade's rows (1, the default) or the opaque one (0).
     */
    @Hide
    public static final String HEADS_UP_BLUR = "heads_up_blur";

    /**
     * Notification shade frosted panel opacity percentage (0-100), or -1 for system default.
     */
    @Hide
    public static final String SHADE_BLUR_OPACITY = "shade_blur_opacity";

    /**
     * Whether to hide the rounded notification container scrim in the shade (0 = show, 1 = hide).
     */
    @Hide
    public static final String SHADE_HIDE_NOTIFICATION_SCRIM = "shade_hide_notification_scrim";

    /**
     * Blur radius intensity percentage for heads-up notifications (0-200, 100 = default).
     * Setting this to 0 drops the blur region on heads-up notifications.
     */
    @Hide
    public static final String HEADS_UP_BLUR_INTENSITY = "heads_up_blur_intensity";

    /**
     * Heads-up notification frosted background opacity percentage (0-100), or -1 for default.
     */
    @Hide
    public static final String HEADS_UP_BLUR_OPACITY = "heads_up_blur_opacity";

    /**
     * Blur radius intensity percentage for the volume panel (0-200, 100 = default).
     * Setting this to 0 disables blur on the volume dialog.
     */
    @Hide
    public static final String VOLUME_BLUR_INTENSITY = "volume_blur_intensity";

    /**
     * Volume panel frosted background opacity percentage (0-100), or -1 for system default.
     */
    @Hide
    public static final String VOLUME_BLUR_OPACITY = "volume_blur_opacity";

    /**
     * Persistent store for the system-wide default ringtone for Slot2 URI.
     *
     * @see #RINGTONE
     * @see #DEFAULT_RINGTONE2_URI
     *
     */
    @Hide
    @Readable
    public static final String RINGTONE2 = "ringtone2";

    @Hide
    public static final String RINGTONE2_CACHE = "ringtone2_cache";

    /**
     * Haptic feedback when a fling scroll reaches the edge of a view.
     */
    @Hide
    @Readable
    public static final String SCROLL_FLING_HAPTIC_FEEDBACK = "scroll_fling_haptic_feedback";

    /**
     * The split ratio between notification and Quick Settings panels for swipe-down gestures.
     * Value is a percentage from 10 to 90. The default follows
     * config_invocationGestureSplitRatio.
     */
    @Hide
    @Readable
    public static final String STATUS_BAR_SHADE_SPLIT_PERCENTAGE =
            "status_bar_shade_split_percentage";

    /**
     * Whether to override carrier text with custom text
     */
    @Hide
    public static final String LOCKSCREEN_SHOW_CUSTOM_CARRIER_TEXT = "lockscreen_show_custom_carrier_text";

    /**
     * Whether to play notification sound and vibration if screen is ON
     * 0 - never
     * 1 - always
     */
    @Hide
    public static final String NOTIFICATION_SOUND_VIB_SCREEN_ON = "notification_sound_vib_screen_on";

    /**
     * Three Finger Gesture from Oppo
     */
    @Hide
    public static final String THREE_FINGER_GESTURE = "three_finger_gesture";

    /**
     * Force full screen for devices with cutout
     */
    @Hide
    public static final String FORCE_FULLSCREEN_CUTOUT_APPS = "force_full_screen_cutout_apps";

    /**
     * Shows custom date before clock time
     * 0 - No Date
     * 1 - Small Date
     * 2 - Normal Date
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_DATE_DISPLAY = "status_bar_clock_date_display";

    /**
     * Sets the date string style
     * 0 - Regular style
     * 1 - Lowercase
     * 2 - Uppercase
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_DATE_STYLE = "status_bar_clock_date_style";

    /**
     * Position of date
     * 0 - Left of clock
     * 1 - Right of clock
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_DATE_POSITION = "status_bar_clock_date_position";

    /**
     * Stores the java DateFormat string for the date
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_DATE_FORMAT = "status_bar_clock_date_format";

    /**
     * When non-zero, show a period (.) between hour, minute, and seconds in the status bar
     * clock instead of the default separator (typically a colon).
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_PERIOD_SEPARATOR =
            "status_bar_clock_period_separator";

    /**
     * When non-zero, use bold typeface for the status bar clock.
     */
    @Hide
    public static final String STATUS_BAR_CLOCK_BOLD = "status_bar_clock_bold";

    /**
     * Status bar clock chip style.
     * 0 - off (default)
     * 1-12 - {@code sb_date_bg1} through {@code sb_date_bg12}
     * 13 - home wallpaper thumbnail (live wallpapers fall back to black)
     */
    @Hide
    public static final String STATUSBAR_CLOCK_CHIP = "statusbar_clock_chip";

    /**
     * GameSpace: List of added games by user
     */
    @Hide
    @Readable
    public static final String GAMESPACE_GAME_LIST = "gamespace_game_list";

    /**
     * GameSpace: Whether fullscreen intent will be suppressed while in game session
     */
    @Hide
    @Readable
    public static final String GAMESPACE_SUPPRESS_FULLSCREEN_INTENT = "gamespace_suppress_fullscreen_intent";

    /**
     * Current status of whether gestures are locked
     */
    @Hide
    public static final String LOCK_GESTURE_STATUS = "lock_gesture_status";

    /**
     * Whether do haptic feedback on power menu actions
     */
    @Hide
    public static final String HAPTIC_ON_POWER_MENU = "haptic_on_power_menu";

    /**
     * Whether to enable gradient backgrounds for Quick Settings tiles.
     * 1 to enable, 0 to disable. Default is 1.
     */
    @Hide
    public static final String QS_TILE_GRADIENT_ENABLED = "qs_tile_gradient_enabled";

    /**
     * Whether to enable gradient styling for the brightness slider.
     * 1 to enable, 0 to disable. Default is 1.
     */
    @Hide
    public static final String QS_BRIGHTNESS_GRADIENT_ENABLED = "qs_brightness_gradient_enabled";

    /**
     * Whether to enable gradient styling for the volume slider.
     * 1 to enable, 0 to disable. Default is 1.
     */
    @Hide
    public static final String QS_VOLUME_GRADIENT_ENABLED = "qs_volume_gradient_enabled";

    /**
     * Whether to enable gradient styling for the dual-shade Quick Settings status chip
     * (signal and battery icons). 1 to enable, 0 to disable. Default is 1.
     */
    @Hide
    public static final String QS_CHIP_GRADIENT_ENABLED = "qs_chip_gradient_enabled";

    /**
     * Gradient start color for tiles, brightness slider, volume slider, and QS status chip.
     * When non-zero ARGB, used as gradient start; 0 = use default from theme. Used with
     * ColorPickerSystemPreference.
     */
    @Hide
    public static final String GRADIENT_START_COLOR = "gradient_start_color";

    /**
     * Gradient end color for tiles, brightness slider, volume slider, and QS status chip.
     * When non-zero ARGB, used as gradient end; 0 = use default from theme. Used with
     * ColorPickerSystemPreference.
     */
    @Hide
    public static final String GRADIENT_END_COLOR = "gradient_end_color";

    /**
     * Whether to disable Bluetooth battery level
     */
    @Hide
    public static final String BLUETOOTH_BATTERY_LEVEL = "bluetooth_battery_level";

    /**
     * Whether to show power menu on LockScreen
     */
    @Hide
    public static final String LOCKSCREEN_ENABLE_POWER_MENU = "lockscreen_enable_power_menu";

    /**
     * Whether to show charging animation
     */
    @Hide
    public static final String CHARGING_ANIMATION = "charging_animation";

    /**
     * Whether to show the ripple animation on fingerprint unlock
     */
    @Hide
    public static final String AUTH_RIPPLE_ENABLED = "auth_ripple_enabled";

    /**
     * Statusbar logo
     */
    @Hide
    public static final String STATUS_BAR_LOGO = "status_bar_logo";

    /**
     * Position of Status bar logo
     * 0 - Left (default)
     * 1 - Right
     */
    @Hide
    public static final String STATUS_BAR_LOGO_POSITION = "status_bar_logo_position";

    /**
     * Statusbar logo custom style
     */
    @Hide
    public static final String STATUS_BAR_LOGO_STYLE = "status_bar_logo_style";

    /**
     * Whether to control brightness from status bar
     * 0 = off, 1 = on
     */
    @Hide
    public static final String STATUS_BAR_BRIGHTNESS_CONTROL = "status_bar_brightness_control";

    /**
     * Whether to control brightness from status bar on lockscreen
     * 0 = off, 1 = on
     */
    @Hide
    public static final String STATUS_BAR_BRIGHTNESS_CONTROL_LOCKSCREEN =
            "status_bar_brightness_control_lockscreen";

    /**
     * Whether allowing pocket service to register sensors and dispatch informations.
     *   0 = disabled
     *   1 = enabled
     */
    @Hide
    public static final String POCKET_JUDGE = "pocket_judge";

    /**
     * Settings dashboard icon style
     */
    @Hide
    public static final String THEMING_SETTINGS_DASHBOARD_ICONS = "theming_settings_dashboard_icons";

    /**
     * Haptic feedback on brightness slider
     */
    @Hide
    public static final String QS_BRIGHTNESS_SLIDER_HAPTIC = "qs_brightness_slider_haptic";

    /**
     * Whether to show the carrier name on the lockscreen
     */
    @Hide
    public static final String LOCKSCREEN_SHOW_CARRIER = "lockscreen_show_carrier";

    /**
     * Which Vibration Pattern to use
     * 0: dzzz-dzzz
     * 1: dzzz-da
     * 2: mm-mm-mm
     * 3: da-da-dzzz
     * 4: da-dzzz-da
     * 5: custom
     */
    @Hide
    @Readable
    public static final String RINGTONE_VIBRATION_PATTERN = "ringtone_vibration_pattern";

    /**
     * Custom vibration pattern
     * format: ms,ms,ms each a range from 0 to 1000 ms
     */
    @Hide
    @Readable
    public static final String CUSTOM_RINGTONE_VIBRATION_PATTERN = "custom_ringtone_vibration_pattern";

    /**
     * Which notification Vibration Pattern to use
     * 0: default provided value
     * 1: dzzz-da
     * 2: mm-mm-mm
     * 3: da-da-dzzz
     * 4: da-dzzz-da
     * 5: custom
     */
    @Hide
    @Readable
    public static final String NOTIFICATION_VIBRATION_PATTERN = "notification_vibration_pattern";

    /**
     * Custom notification vibration pattern
     * format: ms,ms,ms each a range from 0 to 1000 ms
     */
    @Hide
    @Readable
    public static final String CUSTOM_NOTIFICATION_VIBRATION_PATTERN = "custom_notification_vibration_pattern";

    @Hide
    public static final String UDFPS_ANIM_STYLE = "udfps_anim_style";

    /**
     * Size of the animation at the fingerprint sensor, in percent (50-150). The default is 100.
     */
    @Hide
    public static final String UDFPS_ANIM_SIZE = "udfps_anim_size";

    /**
     * How much lower the animation at the fingerprint sensor is than the sensor, in dp (-50 to 50).
     */
    @Hide
    public static final String UDFPS_ANIM_OFFSET = "udfps_anim_offset";

    /**
     * Whether to show daily data usage in the QS footer.
     */
    @Hide
    public static final String QS_SHOW_DATA_USAGE = "qs_show_data_usage";

    /**
     * The fingerprint icon: 0 the one of Android, -1 {@link #UDFPS_ICON_PICTURE}, otherwise its place
     * in the array udfps_icons of the package UdfpsIcons.
     */
    @Hide
    public static final String UDFPS_ICON = "udfps_icon";

    /**
     * The file with the picture of the user for the fingerprint icon.
     */
    @Hide
    public static final String UDFPS_ICON_PICTURE = "udfps_icon_picture";

    /**
     * Whether the ambient display shows {@link #UDFPS_ICON} too.
     */
    @Hide
    public static final String UDFPS_ICON_AOD = "udfps_icon_aod";

    /**
     * Whether the phone vibrates on call connect
     */
    @Hide
    @Readable
    public static final String VIBRATE_ON_CONNECT = "vibrate_on_connect";

    /**
     * Whether the phone vibrates on call waiting
     */
    @Hide
    @Readable
    public static final String VIBRATE_ON_CALLWAITING = "vibrate_on_callwaiting";

    /**
     * Whether the phone vibrates on disconnect
     */
    @Hide
    @Readable
    public static final String VIBRATE_ON_DISCONNECT = "vibrate_on_disconnect";

    /**
     * Whether to blink flashlight for incoming calls
     * 0 = Disabled (Default)
     * 1 = Blink flashlight only in Ringer mode
     * 2 = Blink flashlight only when ringer is not audible
     * 3 = Blink flashlight only when entirely silent
     * 4 = Blink flashlight always regardless of ringer mode
     */
    @Hide
    @Readable
    public static final String FLASHLIGHT_ON_CALL = "flashlight_on_call";

    /**
     * Whether flashlight_on_call ignores DND (Zen Mode)
     */
    @Hide
    @Readable
    public static final String FLASHLIGHT_ON_CALL_IGNORE_DND = "flashlight_on_call_ignore_dnd";

    /**
     * Rate in Hz in which to blink flashlight_on_call
     */
    @Hide
    @Readable
    public static final String FLASHLIGHT_ON_CALL_RATE = "flashlight_on_call_rate";

    /**
     * Whether to display cross sign for a data disabled connection
     */
    @Hide
    public static final String DATA_DISABLED_ICON = "data_disabled_icon";

    /**
     * Whether to display 4G icon instead LTE
     */
    @Hide
    public static final String SHOW_FOURG_ICON = "show_fourg_icon";

    /**
     * Hide Statusbar on LockScreen
     */
    @Hide
    public static final String HIDE_LOCKSCREEN_STATUS_BAR = "hide_lockscreen_status_bar";

    /**
     * Whether to use the custom status bar header or not
     */
    @Hide
    public static final String STATUS_BAR_CUSTOM_HEADER = "status_bar_custom_header";

    /**
     * Whether to apply a shadow on top of the header image
     * value is the alpha value of the shadow image is 0 -> no shadow -> 255 black
     */
    @Hide
    public static final String STATUS_BAR_CUSTOM_HEADER_SHADOW = "status_bar_custom_header_shadow";

    /**
     * header image package to use for daylight header - package name - null if default
     */
    @Hide
    public static final String STATUS_BAR_DAYLIGHT_HEADER_PACK = "status_bar_daylight_header_pack";

    /**
     * Current active provider - available currently "static" "daylight"
     */
    @Hide
    public static final String STATUS_BAR_CUSTOM_HEADER_PROVIDER = "status_bar_custom_header_provider";

    /**
     * Manual override picture to use
     */
    @Hide
    public static final String STATUS_BAR_CUSTOM_HEADER_IMAGE = "status_bar_custom_header_image";

    @Hide
    public static final String STATUS_BAR_FILE_HEADER_IMAGE = "status_bar_file_header_image";

    /**
     * Header height
     */
    @Hide
    public static final String STATUS_BAR_CUSTOM_HEADER_HEIGHT = "status_bar_custom_header_height";

    /**
     * Whether to show the phone dynamic island in the status bar.
     */
    @Hide
    public static final String STATUS_BAR_SHOW_DYNAMIC_ISLAND =
            "status_bar_show_dynamic_island";

    /**
     * Whether ZeroOne reverse charging is enabled (0 = off, 1 = on).
     */
    @Hide
    @Readable
    public static final String ZEROONE_REVERSE_CHARGING_ENABLED =
            "zeroone_reverse_charging_enabled";

    /**
     * Custom touch & UI haptic strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_TOUCH_STRENGTH =
            "zeroone_haptic_touch_strength";

    /**
     * Custom keyboard haptic strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_KEYBOARD_STRENGTH =
            "zeroone_haptic_keyboard_strength";

    /**
     * Custom notification vibration strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_NOTIFICATION_STRENGTH =
            "zeroone_haptic_notification_strength";

    /**
     * Custom ringtone vibration strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_RING_STRENGTH =
            "zeroone_haptic_ring_strength";

    /**
     * Custom alarm vibration strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_ALARM_STRENGTH =
            "zeroone_haptic_alarm_strength";

    /**
     * Custom media & gaming haptic strength percentage (-1 = stock default, 0 = off, 1..150 = %).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HAPTIC_MEDIA_STRENGTH =
            "zeroone_haptic_media_strength";

    /**
     * Recents overview card corner style preset
     * (0 = system, 1 = iOS, 2 = HyperOS, 3 = One UI, 4 = Pixel, 5 = Compact, 6 = Sharp, 7 = Custom).
     */
    @Hide
    @Readable
    public static final String ZEROONE_RECENTS_CORNER_STYLE =
            "zeroone_recents_corner_style";

    /**
     * Custom recents overview card corner radius in dp (0..48), used when style = 7 (Custom).
     */
    @Hide
    @Readable
    public static final String ZEROONE_RECENTS_CORNER_RADIUS =
            "zeroone_recents_corner_radius";

    /**
     * Custom RGB white balance as "R,G,B" percentages (50..100 each, default "100,100,100").
     */
    @Hide
    @Readable
    public static final String ZEROONE_COLOR_RGB =
            "zeroone_color_rgb";

    /**
     * Custom display saturation percentage (0..150, default 100).
     */
    @Hide
    @Readable
    public static final String ZEROONE_COLOR_SATURATION =
            "zeroone_color_saturation";

    /**
     * Whether the screen gets warmer the darker it is around the phone (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ADAPTIVE_TONE =
            "zeroone_adaptive_tone";

    /**
     * Color temperature of Adaptive tone in the dark, in K (2600..5000, default 4100).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ADAPTIVE_TONE_CCT =
            "zeroone_adaptive_tone_cct";

    /**
     * Per-app reading mode pairs "pkg=mode" (1 = Grayscale E-Ink, 2 = Warm Paper Sepia).
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_READING_MODES =
            "zeroone_app_reading_modes";

    /**
     * Active ZeroEngine in-game visual filter as "pkg=mode"
     * (1 = Shadow Boost, 2 = Esports Vivid, 3 = Night Grind, empty = off).
     */
    @Hide
    @Readable
    public static final String ZEROONE_GAME_VISUAL_FILTER =
            "zeroone_game_visual_filter";

    /**
     * Comma-separated package names that temporarily enable auto-rotate while focused.
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_AUTO_ROTATE =
            "zeroone_app_auto_rotate";

    /**
     * Comma-separated package names that keep the screen awake while focused.
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_KEEP_SCREEN_ON =
            "zeroone_app_keep_screen_on";

    /**
     * Auto-clear clipboard delay in seconds (0 = disabled, 10..3600).
     */
    @Hide
    @Readable
    public static final String ZEROONE_CLIPBOARD_AUTO_CLEAR_SEC =
            "zeroone_clipboard_auto_clear_sec";

    /**
     * Per-app notification alert cooldown window in seconds (0 = disabled, 1..300).
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_COOLDOWN_SEC =
            "zeroone_notif_cooldown_sec";

    /**
     * Whether only people, calls, alarms and reminders turn the screen on (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_PULSE_IMPORTANT_ONLY =
            "zeroone_pulse_important_only";

    /**
     * Pipe-separated lowercase keywords that silently mute matching notifications.
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_MUTE_KEYWORDS =
            "zeroone_notif_mute_keywords";

    /**
     * Comma-separated package names exempt from ZeroOne notification cooldown.
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_COOLDOWN_EXEMPT =
            "zeroone_notif_cooldown_exempt";

    /**
     * Sleep Mode manual/scheduled master toggle (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SLEEP_MODE_ENABLED =
            "zeroone_sleep_mode_enabled";

    /**
     * Live status written by ZeroOnePowerOpsService when Sleep Mode is currently enforced (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SLEEP_MODE_ACTIVE =
            "zeroone_sleep_mode_active";

    /**
     * Sleep Mode schedule window "HH:MM-HH:MM" (empty = manual only).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SLEEP_MODE_SCHEDULE =
            "zeroone_sleep_mode_schedule";

    /**
     * Sleep Mode JSON configuration (wifi, data, bt, aod, sync, saver, pauseCharging, delayMin).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SLEEP_MODE_CONFIG =
            "zeroone_sleep_mode_config";

    /**
     * Smart 5G auto-4G power saving toggle (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SMART_5G_ENABLED =
            "zeroone_smart_5g_enabled";

    /**
     * Live status written by ZeroOnePowerOpsService when Smart 5G has downshifted to 4G (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SMART_5G_DOWNSHIFTED =
            "zeroone_smart_5g_downshifted";

    /**
     * Smart 5G JSON config (screenOffMin, lowBatteryPct, onChargingKeep5g).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SMART_5G_CONFIG =
            "zeroone_smart_5g_config";

    /**
     * Hotspot Guard JSON config (dataLimitMb, idleOffMin).
     */
    @Hide
    @Readable
    public static final String ZEROONE_HOTSPOT_GUARD_CONFIG =
            "zeroone_hotspot_guard_config";

    /**
     * Comma-separated package names managed by ZeroFreeze auto-hibernate.
     */
    @Hide
    @Readable
    public static final String ZEROONE_ZEROFREEZE_PACKAGES =
            "zeroone_zerofreeze_packages";

    /**
     * ZeroFreeze screen-off delay in minutes (0 = manual only, 1..60 = auto after screen off).
     */
    @Hide
    @Readable
    public static final String ZEROONE_ZEROFREEZE_DELAY_MIN =
            "zeroone_zerofreeze_delay_min";

    /**
     * Monotonic timestamp written to trigger an immediate manual ZeroFreeze sweep.
     */
    @Hide
    @Readable
    public static final String ZEROONE_ZEROFREEZE_TRIGGER =
            "zeroone_zerofreeze_trigger";

    /**
     * Global non-game quick performance profile: 0 = Balanced, 1 = Eco, 2 = Turbo.
     */
    @Hide
    @Readable
    public static final String ZEROONE_PERF_PROFILE =
            "zeroone_perf_profile";

    /**
     * Per-app non-game performance profile overrides ("pkg1:2,pkg2:1").
     */
    @Hide
    @Readable
    public static final String ZEROONE_PERF_APP_PROFILES =
            "zeroone_perf_app_profiles";

    /**
     * Comma-separated package names blocked from motion sensors (anti shake-to-open ads).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SENSOR_BLOCK_PACKAGES =
            "zeroone_sensor_block_packages";

    /**
     * Per-app DPI & font scale overrides ("pkg1:85:100,pkg2:115:95").
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_DPI_CONFIG =
            "zeroone_app_dpi_config";

    /**
     * Whether ZeroOne Notification Vault records posted & retracted notifications (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_VAULT_ENABLED =
            "zeroone_notif_vault_enabled";

    /**
     * Notification Vault retention in days (7 / 14 / 30).
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_VAULT_RETENTION_DAYS =
            "zeroone_notif_vault_retention_days";

    /**
     * Comma-separated package names excluded from Notification Vault.
     */
    @Hide
    @Readable
    public static final String ZEROONE_NOTIF_VAULT_EXCLUDED =
            "zeroone_notif_vault_excluded";

    /**
     * Whether ZeroOne Smart Clipboard History records non-sensitive plain-text clips (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_CLIPBOARD_HISTORY_ENABLED =
            "zeroone_clipboard_history_enabled";

    /**
     * Require secure lockscreen unlock before power off or restart (0/1, default 1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_POWER_OFF_VERIFY =
            "zeroone_power_off_verify";

    /**
     * Drop USB data connections immediately when the screen locks (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_USB_DATA_GUARD =
            "zeroone_usb_data_guard";

    /**
     * Enable ZeroOne partial wakelock blocker (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_WAKELOCK_BLOCK_ENABLED =
            "zeroone_wakelock_block_enabled";

    /**
     * Pipe-separated partial wakelock tags blocked by user.
     */
    @Hide
    @Readable
    public static final String ZEROONE_WAKELOCK_BLOCK_TAGS =
            "zeroone_wakelock_block_tags";

    /**
     * Comma-separated packages that see no contacts, messages, calls or calendar events.
     */
    @Hide
    @Readable
    public static final String ZEROONE_FAKE_EMPTY_PACKAGES =
            "zeroone_fake_empty_packages";

    /**
     * Per-network Private DNS JSON config (wifiHost, mobileHost, autoBypassCaptive).
     */
    @Hide
    @Readable
    public static final String ZEROONE_DNS_CONFIG =
            "zeroone_dns_config";

    /**
     * Smart AOD schedule mode: 0 = System default, 1 = Scheduled, 2 = Charge only.
     */
    @Hide
    @Readable
    public static final String ZEROONE_AOD_SCHEDULE_MODE =
            "zeroone_aod_schedule_mode";

    /**
     * Smart AOD active window "HH:MM-HH:MM".
     */
    @Hide
    @Readable
    public static final String ZEROONE_AOD_SCHEDULE_WINDOW =
            "zeroone_aod_schedule_window";

    /**
     * Scheduled Extra Dim night window "HH:MM-HH:MM" (empty = off).
     */
    @Hide
    @Readable
    public static final String ZEROONE_EXTRA_DIM_SCHEDULE =
            "zeroone_extra_dim_schedule";

    /**
     * Comma-separated package names forced to extend into the display cutout.
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_CUTOUT_PACKAGES =
            "zeroone_app_cutout_packages";

    /**
     * Comma-separated pkg:orientation (1=portrait, 2=landscape) per-app orientation locks.
     */
    @Hide
    @Readable
    public static final String ZEROONE_APP_ORIENTATION_CONFIG =
            "zeroone_app_orientation_config";

    /**
     * Minimalist battery bar mode: 0 = Off, 1 = Top edge bar, 2 = Punch-hole ring.
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_BAR_MODE =
            "zeroone_battery_bar_mode";

    /**
     * Thickness of the battery ring around the camera in dp (1..5).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_BAR_THICKNESS =
            "zeroone_battery_bar_thickness";

    /**
     * What to add to the diameter of the battery ring, in tenths of a millimetre (-20..40).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_RING_SIZE =
            "zeroone_battery_ring_size";

    /**
     * How far to move the battery ring to the right, in tenths of a millimetre (-30..30).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_RING_X =
            "zeroone_battery_ring_x";

    /**
     * How far to move the battery ring down, in tenths of a millimetre (-30..30).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_RING_Y =
            "zeroone_battery_ring_y";

    /**
     * Thickness of the battery bar in tenths of a millimetre on the panel (5..50).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_BAR_TENTHS_MM =
            "zeroone_battery_bar_tenths_mm";

    /**
     * Animate battery bar while charging (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_BAR_ANIMATE =
            "zeroone_battery_bar_animate";

    /**
     * Smart Pixels AMOLED extender mode: 0 = Off, 1 = On, 2 = Auto on Battery Saver.
     */
    @Hide
    @Readable
    public static final String ZEROONE_SMART_PIXELS_MODE =
            "zeroone_smart_pixels_mode";

    /**
     * Smart Pixels off-pixel percentage (12, 25, 50).
     */
    @Hide
    @Readable
    public static final String ZEROONE_SMART_PIXELS_PCT =
            "zeroone_smart_pixels_pct";

    /**
     * Multi-Sound / Dual Audio Focus toggle (0/1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_MULTI_SOUND_ENABLED =
            "zeroone_multi_sound_enabled";

    /**
     * Smart call haptics & flip-to-silence JSON config.
     */
    @Hide
    @Readable
    public static final String ZEROONE_CALL_VIBRATE_CONFIG =
            "zeroone_call_vibrate_config";

    /**
     * Headset / TWS auto-action & safe volume JSON config.
     */
    @Hide
    @Readable
    public static final String ZEROONE_HEADSET_AUTO_CONFIG =
            "zeroone_headset_auto_config";

    /**
     * One-Handed Edge Gestures (OHO+) JSON config.
     */
    @Hide
    @Readable
    public static final String ZEROONE_EDGE_GESTURES_CONFIG =
            "zeroone_edge_gestures_config";

    /**
     * Back Tap (Quick Tap 2x/3x) JSON config.
     */
    @Hide
    @Readable
    public static final String ZEROONE_BACK_TAP_CONFIG =
            "zeroone_back_tap_config";

    /**
     * Motion gestures JSON config (flipDnd, chopTorch).
     */
    @Hide
    @Readable
    public static final String ZEROONE_MOTION_GESTURES_CONFIG =
            "zeroone_motion_gestures_config";

    /**
     * Battery target chime & alert JSON config (highPct, lowPct, vibrateOnly).
     */
    @Hide
    @Readable
    public static final String ZEROONE_BATTERY_ALERT_CONFIG =
            "zeroone_battery_alert_config";

    /**
     * Weekly scheduled auto-reboot maintenance JSON config.
     */
    @Hide
    @Readable
    public static final String ZEROONE_AUTO_REBOOT_CONFIG =
            "zeroone_auto_reboot_config";

    /**
     * Comma-separated package names configured for VPN split-tunnel bypass metadata.
     */
    @Hide
    @Readable
    public static final String ZEROONE_VPN_BYPASS_PACKAGES =
            "zeroone_vpn_bypass_packages";

    /**
     * Idle Radio Guard JSON config (wifiIdleMin, btIdleMin).
     */
    @Hide
    @Readable
    public static final String ZEROONE_IDLE_RADIO_CONFIG =
            "zeroone_idle_radio_config";

    /**
     * NFC Auto-Off timer in minutes (0 = off, -1 = on screen off, >0 = minutes after on).
     */
    @Hide
    @Readable
    public static final String ZEROONE_NFC_AUTO_OFF_MIN =
            "zeroone_nfc_auto_off_min";

    /**
     * Comma-separated package names whose Recents preview uses a private app-theme snapshot.
     */
    @Hide
    @Readable
    public static final String ZEROONE_RECENTS_HIDE_PACKAGES =
            "zeroone_recents_hide_packages";

    /**
     * Comma-separated package names forcing incognito keyboard (IME_FLAG_NO_PERSONALIZED_LEARNING).
     */
    @Hide
    @Readable
    public static final String ZEROONE_INCOGNITO_IME_PACKAGES =
            "zeroone_incognito_ime_packages";

    /**
     * Whether the push connection of Google Play services is kept alive on Wi-Fi networks that
     * forget quiet connections (0/1, default 1).
     */
    @Hide
    @Readable
    public static final String ZEROONE_PUSH_KEEPALIVE =
            "zeroone_push_keepalive";

    /**
     * Active Caffeine keep-awake timer in minutes (0 = off, -1 = until screen off, >0 = minutes).
     */
    @Hide
    @Readable
    public static final String ZEROONE_CAFFEINE_MINUTES =
            "zeroone_caffeine_minutes";

    /**
     * Call automation JSON config (autoAnswerSec on headset, spamPrefixes comma list).
     */
    @Hide
    @Readable
    public static final String ZEROONE_CALL_AUTOMATION_CONFIG =
            "zeroone_call_automation_config";

    /**
     * Whether media controls are shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_MEDIA_CONTROLS =
            "status_bar_dynamic_island_media_controls";

    /**
     * Whether screen recording status is shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_SCREEN_RECORDING =
            "status_bar_dynamic_island_screen_recording";

    /**
     * Whether the next alarm is shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_ALARMS =
            "status_bar_dynamic_island_alarms";

    /**
     * Whether flashlight status is shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_FLASHLIGHT =
            "status_bar_dynamic_island_flashlight";

    /**
     * Whether stopwatch status is shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_STOPWATCH =
            "status_bar_dynamic_island_stopwatch";

    /**
     * Whether live scores are shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_LIVE_SCORES =
            "status_bar_dynamic_island_live_scores";

    /**
     * Whether lyrics are shown in the dynamic island media popup.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_LYRICS =
            "status_bar_dynamic_island_lyrics";

    /**
     * Whether ongoing activities / downloads are shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_ONGOING_ACTIVITIES =
            "status_bar_dynamic_island_ongoing_activities";

    /**
     * Whether ongoing calls are shown in the dynamic island.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_CALLS =
            "status_bar_dynamic_island_calls";

    /**
     * Width of the collapsed dynamic island pill, in dp.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_WIDTH =
            "status_bar_dynamic_island_width";

    /**
     * Height scale of the collapsed dynamic island pill, as a percent (70-140).
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_HEIGHT_SCALE =
            "status_bar_dynamic_island_height_scale";

    /**
     * User vertical offset of the dynamic island pill, as a percent of the status bar
     * height ({@code -100} to {@code 100}). {@code 0} leaves the pill unmoved; negative
     * values move the pill up. The pixel distance is derived from the current status bar
     * height so the same value tracks across density and resolution.
     */
    @Hide
    public static final String STATUS_BAR_DYNAMIC_ISLAND_VERTICAL_OFFSET =
            "status_bar_dynamic_island_vertical_offset";

    /**
     * Defines the screen-off animation to display
     */
    @Hide
    public static final String SCREEN_OFF_ANIMATION = "screen_off_animation";

    /**
     * Whether a double tap on the dark screen shows the ambient display instead of waking the
     * device. For a touchscreen that reports the double tap as KEYCODE_WAKEUP. 0 = off, 1 = on.
     */
    @Hide
    @Readable
    public static final String DOZE_TRIGGER_DOUBLETAP = "doze_trigger_doubletap";

    /**
     * Defines the screen-on reveal animation to display (0=off/instant, 1..11=variants).
     */
    @Hide
    @Readable
    public static final String SCREEN_ON_ANIMATION = "screen_on_animation";

    /**
     * Whether to show the battery info on the lockscreen while charging
     */
    @Hide
    @Readable
    public static final String LOCKSCREEN_BATTERY_INFO = "lockscreen_battery_info";

    /**
     * Charging power readout shown on the lockscreen while charging when
     * {@link #LOCKSCREEN_BATTERY_INFO} is enabled:
     * 0 = current and voltage (default)
     * 1 = watts
     * 2 = watts, current and voltage
     */
    @Hide
    @Readable
    public static final String LOCKSCREEN_BATTERY_INFO_WATT = "lockscreen_battery_info_watt";

    @Hide
    public static final String TRANSIENT_TASK_MODE = "transient_task_mode";

    /**
     * Customize QS tile shape.
     * <p>Value is an int. Our scheme (full circle as option 3, no separate square):
     * <ul>
     *     <li>0 = default (state-based rounded corners)</li>
     *     <li>1 = circle-ish (large corner radius)</li>
     *     <li>2 = rounded square</li>
     *     <li>3 = full circle (icon-only tiles only)</li>
     * </ul>
     */
    @Hide
    public static final String QS_TILE_SHAPE = "qs_tile_shape";

    /**
     * Customize Brightness slider shape.
     */
    @Hide
    public static final String QS_BRIGHTNESS_SLIDER_SHAPE = "qs_brightness_slider_shape";

    /**
     * Number of columns in quick settings panel layout.
     */
    @Hide
    public static final String QS_LAYOUT_COLUMNS = "qs_layout_columns";

    /**
     * Number of rows in quick settings panel layout.
     */
    @Hide
    public static final String QS_LAYOUT_ROWS = "qs_layout_rows";

    /**
     * Number of rows in quick quick settings panel layout.
     */
    @Hide
    public static final String QQS_LAYOUT_ROWS = "qqs_layout_rows";

    /**
     * Number of columns in quick settings panel layout for landscape orientation.
     */
    @Hide
    public static final String QS_LAYOUT_COLUMNS_LANDSCAPE = "qs_layout_columns_landscape";

    /**
     * Number of rows in quick settings panel layout for landscape orientation.
     */
    @Hide
    public static final String QS_LAYOUT_ROWS_LANDSCAPE = "qs_layout_rows_landscape";

    /**
     * Number of rows in quick quick settings panel layout for landscape orientation.
     */
    @Hide
    public static final String QQS_LAYOUT_ROWS_LANDSCAPE = "qqs_layout_rows_landscape";

    /**
     * Number of columns in quick settings when using classic circular tiles ({@code qs_panel_style} = 1).
     */
    @Hide
    public static final String QS_LAYOUT_COLUMNS_CLASSIC = "qs_layout_columns_classic";

    /**
     * Number of columns in quick settings (classic circular) for landscape orientation.
     */
    @Hide
    public static final String QS_LAYOUT_COLUMNS_LANDSCAPE_CLASSIC =
            "qs_layout_columns_landscape_classic";

    /**
     * Number of columns in quick quick settings when using classic circular tiles.
     */
    @Hide
    public static final String QQS_LAYOUT_COLUMNS_CLASSIC = "qqs_layout_columns_classic";

    /**
     * Number of columns in quick quick settings (classic circular) for landscape orientation.
     */
    @Hide
    public static final String QQS_LAYOUT_COLUMNS_LANDSCAPE_CLASSIC =
            "qqs_layout_columns_landscape_classic";

    /**
     * Number of rows per page in quick settings when using classic circular tiles.
     */
    @Hide
    public static final String QS_LAYOUT_ROWS_CLASSIC = "qs_layout_rows_classic";

    /**
     * Number of rows per page in quick settings (classic circular) for landscape orientation.
     */
    @Hide
    public static final String QS_LAYOUT_ROWS_LANDSCAPE_CLASSIC =
            "qs_layout_rows_landscape_classic";

    /**
     * Number of rows in quick quick settings when using classic circular tiles.
     */
    @Hide
    public static final String QQS_LAYOUT_ROWS_CLASSIC = "qqs_layout_rows_classic";

    /**
     * Number of rows in quick quick settings (classic circular) for landscape orientation.
     */
    @Hide
    public static final String QQS_LAYOUT_ROWS_LANDSCAPE_CLASSIC =
            "qqs_layout_rows_landscape_classic";

    /**
     * Lockscreen Media Art
     */
    @Hide
    public static final String LS_MEDIA_ART_ENABLED = "ls_media_art_enabled";

    @Hide
    public static final String AMBIENT_MEDIA_ART_ENABLED = "ambient_media_art_enabled";

    @Hide
    public static final String LS_MEDIA_ART_FILTER = "ls_media_art_filter";

    @Hide
    public static final String LS_MEDIA_ART_FADE_LEVEL = "ls_media_art_fade_level";

    @Hide
    public static final String LS_MEDIA_ART_BLUR_LEVEL = "ls_media_art_blur_level";

    /**
     * Whether edge light is enabled
     */
    @Hide
    public static final String EDGE_LIGHT_ENABLED = "edge_light_enabled";

    /**
     * Color mode of edge light
     */
    @Hide
    public static final String EDGE_LIGHT_COLOR_MODE = "edge_light_color_mode";

    /**
     * Custom color (hex value) for edge light
     */
    @Hide
    public static final String EDGE_LIGHT_CUSTOM_COLOR = "edge_light_custom_color";

    /**
     * Pulse count for edge light
     */
    @Hide
    public static final String EDGE_LIGHT_PULSE_COUNT = "edge_light_pulse_count";

    /**
     * Stroke width for edge light
     */
    @Hide
    public static final String EDGE_LIGHT_STROKE_WIDTH = "edge_light_stroke_width";

    /**
     * Edge light style
     */
    @Hide
    public static final String EDGE_LIGHT_STYLE = "edge_light_style";

    /**
     * Edge light animation effect type
     */
    @Hide
    public static final String EDGE_LIGHT_ANIMATION_EFFECT = "edge_light_animation_effect";

    /**
     * Tint statusbar icons with system accent color
     */
    @Hide
    public static final String TINT_STATUSBAR_ICONS_WITH_ACCENT = "tint_statusbar_icons_with_accent";

    /**
     * Status bar icon tint mode: 0 = system default, 1 = accent (Monet), 2 = custom color.
     * When unset, {@link #TINT_STATUSBAR_ICONS_WITH_ACCENT} is used for backward compatibility
     * (1 maps to mode 1, 0 maps to mode 0).
     */
    @Hide
    public static final String STATUSBAR_ICON_TINT_MODE = "statusbar_icon_tint_mode";

    /**
     * Custom status bar icon tint as a color string (e.g. {@code #FFFFFF}). Used when
     * {@link #STATUSBAR_ICON_TINT_MODE} is 2.
     */
    @Hide
    public static final String STATUSBAR_ICON_TINT_CUSTOM_COLOR =
            "statusbar_icon_tint_custom_color";

    /**
     * Heads up timeout configuration
     */
    @Hide
    public static final String HEADS_UP_TIMEOUT = "heads_up_timeout";

    /**
     * Charging animation style
     * 0 = None, 1 = Ripple, 2 = Bolt, 3 = Edge glow, 4 = Liquid, 5 = Orbit, 6 = Bloom,
     * 7 = Particles, 8 = Aurora, 9 = Current, 10 = Big number, 11 = Dot grid
     */
    @Hide
    public static final String CHARGING_ANIMATION_STYLE = "charging_animation_style";

    /**
     * Defines the global heads up notification snooze
     */
    @Hide
    public static final String HEADS_UP_NOTIFICATION_SNOOZE = "heads_up_notification_snooze";

    /**
     * Applications list where heasdup should't show
     */
    @Hide
    public static final String HEADS_UP_STOPLIST_VALUES = "heads_up_stoplist_values";

    /**
     * Which applications to disable heads up notifications for
     */
    @Hide
    public static final String HEADS_UP_BLACKLIST_VALUES = "heads_up_blacklist_values";

    /**
     * Whether to show heads up only for dialer and sms apps
     */
    @Hide
    public static final String LESS_BORING_HEADS_UP = "less_boring_heads_up";

    /**
     * Timeout on ambient display
     */
    @Hide
    public static final String AMBIENT_NOTIF_TIMEOUT = "ambient_notif_timeout";

    /**
     * Show app volume rows in volume panel
     */
    @Hide
    public static final String SHOW_APP_VOLUME = "show_app_volume";

    /**
     * Show combined notification count as a single chip instead of individual counts
     */
    @Hide
    public static final String STATUSBAR_COMBINED_NOTIF_COUNT = "statusbar_combined_notif_count";

    /**
     * Status bar notification icon display mode:
     * 0 = show individual icons, 1 = combined count, 2 = hidden, 3 = Pink Bean icons,
     * 4 = app / colored icons.
     * When unset, {@link #STATUSBAR_COMBINED_NOTIF_COUNT}, {@link #STATUSBAR_COLORED_ICONS}
     * and {@link #STATUSBAR_PINKBEAN_NOTIFICATION_ICONS} are used for backward compatibility.
     */
    @Hide
    public static final String STATUSBAR_NOTIFICATION_ICON_MODE =
            "statusbar_notification_icon_mode";

    @Hide
    public static final int STATUSBAR_NOTIFICATION_ICON_MODE_ICONS = 0;

    @Hide
    public static final int STATUSBAR_NOTIFICATION_ICON_MODE_COUNT = 1;

    @Hide
    public static final int STATUSBAR_NOTIFICATION_ICON_MODE_HIDDEN = 2;

    @Hide
    public static final int STATUSBAR_NOTIFICATION_ICON_MODE_PINK_BEAN = 3;

    @Hide
    public static final int STATUSBAR_NOTIFICATION_ICON_MODE_APP_ICONS = 4;

    /**
     * Per-app refresh rate config
     */
    @Hide
    public static final String REFRESH_RATE_CONFIG_CUSTOM = "refresh_rate_config_custom";

    /**
     * Force highest refresh rate in all apps
     */
    @Hide
    public static final String EXTREME_REFRESH_RATE = "extreme_refresh_rate";

    /**
     * Whether to vibrate on succesful fingerprint authentication
     */
    @Hide
    public static final String FP_SUCCESS_VIBRATE = "fp_success_vibrate";

    /**
     * Whether to vibrate on unsuccesful fingerprint authentication
     */
    @Hide
    public static final String FP_ERROR_VIBRATE = "fp_error_vibrate";

    /**
     * Whether to show Chinese lunar calendar in the quick settings header.
     */
    @Hide
    public static final String QS_SHOW_LUNAR_CALENDAR = "qs_show_lunar_calendar";

    /**
     * Whether to show the settings icon in quick settings footer.
     */
    @Hide
    public static final String QS_SHOW_SETTINGS_ICON = "qs_show_settings_icon";

    /**
     * Whether to show the power menu icon in quick settings footer.
     */
    @Hide
    public static final String QS_SHOW_POWER_MENU_ICON = "qs_show_power_menu_icon";

    /**
     * Whether to show the edit button in quick settings panel.
     */
    @Hide
    public static final String QS_SHOW_EDIT_BUTTON = "qs_show_edit_button";

    /**
     * Whether to enable bouncy motion mechanics when expanding Quick Settings.
     * 0 = disabled (smooth / standard)
     * 1 = enabled (bouncy / expressive)
     */
    @Hide
    public static final String QS_BOUNCY_MOTION_MECHANICS = "qs_bouncy_motion_mechanics";

    /**
     * Whether to show Chinese lunar calendar on the lockscreen Smartspace date.
     */
    @Hide
    public static final String LOCKSCREEN_SHOW_LUNAR_CALENDAR = "lockscreen_show_lunar_calendar";

    /**
     * Whether to show user switcher on the keyguard bouncer. 0 = disabled, 1 = enabled,
     * -1 = use device config (config_enableBouncerUserSwitcher).
     */
    @Hide
    public static final String BOUNCER_USER_SWITCHER_ENABLED = "bouncer_user_switcher_enabled";

    /**
     * Whether StatusBar icons should use app icon
     */
    @Hide
    public static final String STATUSBAR_COLORED_ICONS = "statusbar_colored_icons";

    /**
     * When non-zero and {@link #STATUSBAR_COLORED_ICONS} is enabled, use bundled Pink Bean
     * theme launcher PNGs for notification status icons when available for that package.
     */
    @Hide
    public static final String STATUSBAR_PINKBEAN_NOTIFICATION_ICONS =
            "statusbar_pinkbean_notification_icons";

    /**
     * What swiping down with three fingers does while {@link #THREE_FINGER_GESTURE} is on, as the
     * number of the action in DeviceKeysConstants.Action. The default is a screenshot.
     */
    @Hide
    public static final String THREE_FINGER_GESTURE_ACTION = "three_finger_gesture_action";

    /**
     * Whether shaking the phone with the screen on runs {@link #SHAKE_GESTURE_ACTION}.
     */
    @Hide
    public static final String SHAKE_GESTURE_ENABLED = "shake_gesture_enabled";

    /**
     * What shaking the phone does, as the number of the action in DeviceKeysConstants.Action. The
     * default is the flashlight.
     */
    @Hide
    public static final String SHAKE_GESTURE_ACTION = "shake_gesture_action";

    /**
     * How hard the phone has to be shaken, from 1 (lightly) to 10 (hard). The default is 4.
     */
    @Hide
    public static final String SHAKE_GESTURE_STRENGTH = "shake_gesture_strength";

    /**
     * For how many milliseconds after a shake the next one is ignored. The default is 1500.
     */
    @Hide
    public static final String SHAKE_GESTURE_PAUSE = "shake_gesture_pause";

    /**
     * What a triple tap on the status bar does: 0 nothing, 1 opens the app in front as a floating
     * window, 2 takes a screenshot.
     */
    @Hide
    public static final String STATUS_BAR_TRIPLE_TAP_ACTION = "status_bar_triple_tap_action";

    /**
     * Whether the screen flashes for a screenshot. On by default.
     */
    @Hide
    public static final String SCREENSHOT_FLASH = "screenshot_flash";

    /**
     * Whether a screenshot is only copied to the clipboard, until it is saved with the button of its
     * preview.
     */
    @Hide
    public static final String SCREENSHOT_CLIPBOARD_ONLY = "screenshot_clipboard_only";

    /**
     * Whether a screenshot of an upright phone leaves the status bar out.
     */
    @Hide
    public static final String SCREENSHOT_HIDE_STATUS_BAR = "screenshot_hide_status_bar";

    /**
     * For how many seconds the preview of a screenshot stays (2-30), or 0 for the default.
     */
    @Hide
    public static final String SCREENSHOT_PREVIEW_TIME = "screenshot_preview_time";

    /**
     * File format of screenshots: 0 PNG, 1 JPEG.
     */
    @Hide
    public static final String SCREENSHOT_FORMAT = "screenshot_format";

    /**
     * For how many milliseconds the lock screen stays on, or 0 for the time of the device. It cannot
     * be longer than SCREEN_OFF_TIMEOUT.
     */
    @Hide
    public static final String LOCKSCREEN_DISPLAY_TIMEOUT = "lockscreen_display_timeout";

    /**
     * Whether the digits are shuffled when the PIN or PUK of a SIM is asked for.
     */
    @Hide
    public static final String SIM_PIN_SCRAMBLE_LAYOUT = "sim_pin_scramble_layout";

    /**
     * Whether the page behind a long press on a notification has a button that force stops the app.
     */
    @Hide
    public static final String NOTIFICATION_GUTS_KILL_APP_BUTTON =
            "notification_guts_kill_app_button";

    /**
     * Whether flash messages (class 0), which pop up over everything and are not kept, arrive as
     * normal messages.
     */
    @Hide
    @Readable
    public static final String DISABLE_FLASH_SMS = "disable_flash_sms";

    /**
     * Whether the screen stays on while it is recorded.
     */
    @Hide
    public static final String SCREEN_RECORD_KEEP_AWAKE = "screen_record_keep_awake";

    /**
     * Whether the picture of the front camera is shown in a recording of the whole screen.
     */
    @Hide
    public static final String SCREEN_RECORD_CAMERA = "screen_record_camera";

    /**
     * Size of the picture of the front camera in dp (80-220). The default is 120.
     */
    @Hide
    public static final String SCREEN_RECORD_CAMERA_SIZE = "screen_record_camera_size";

    /**
     * Shape of the picture of the front camera: 0 circle, 1 square with round corners.
     */
    @Hide
    public static final String SCREEN_RECORD_CAMERA_SHAPE = "screen_record_camera_shape";

    /**
     * Whether a ring around the camera shows how far downloads are.
     */
    @Hide
    public static final String CAMERA_RING_DOWNLOADS = "camera_ring_downloads";

    /**
     * Whether the ring around the camera shows how much of the song is over.
     */
    @Hide
    public static final String CAMERA_RING_MUSIC = "camera_ring_music";

    /**
     * Thickness of that ring in dp (1-6). The default is 3.
     */
    @Hide
    public static final String CAMERA_RING_THICKNESS = "camera_ring_thickness";

    /**
     * Colors of that ring: 0 system, 1 the color of the app, 2 rainbow, 3 own.
     */
    @Hide
    public static final String CAMERA_RING_COLORS = "camera_ring_colors";

    /**
     * The own color of that ring.
     */
    @Hide
    public static final String CAMERA_RING_OWN_COLOR = "camera_ring_own_color";

    /**
     * How visible the rest of that ring is, in percent (0-60). The default is 20.
     */
    @Hide
    public static final String CAMERA_RING_TRACK = "camera_ring_track";

    /**
     * Whether that ring fills clockwise, which is the default.
     */
    @Hide
    public static final String CAMERA_RING_CLOCKWISE = "camera_ring_clockwise";

    /**
     * Whether that ring closes and fades away when a download is done, which is the default.
     */
    @Hide
    public static final String CAMERA_RING_FLASH = "camera_ring_flash";

    /**
     * Where an image wallpaper has effects: 0 nowhere, 1 on both screens, 2 only on the home screen,
     * 3 only on the lock screen. The last two need a wallpaper of its own on each screen.
     */
    @Hide
    public static final String WALLPAPER_EFFECTS = "wallpaper_effects";

    /**
     * 0 none, 1 black and white, 2 sepia, 3 negative, 4 color fringes, 5 big pixels, 6 few colors,
     * 7 sharper.
     */
    @Hide
    public static final String WALLPAPER_STYLE = "wallpaper_style";

    /**
     * How much of {@link #WALLPAPER_STYLE}, in percent. The default is 50.
     */
    @Hide
    public static final String WALLPAPER_STYLE_STRENGTH = "wallpaper_style_strength";

    /**
     * How blurred the wallpaper is (0-100).
     */
    @Hide
    public static final String WALLPAPER_BLUR = "wallpaper_blur";

    /**
     * How much darker the wallpaper is, in percent (0-90).
     */
    @Hide
    public static final String WALLPAPER_DIM = "wallpaper_dim";

    /**
     * How colorful the wallpaper is, in percent (0-200). The default is 100.
     */
    @Hide
    public static final String WALLPAPER_SATURATION = "wallpaper_saturation";

    /**
     * Contrast of the wallpaper, in percent (50-150). The default is 100.
     */
    @Hide
    public static final String WALLPAPER_CONTRAST = "wallpaper_contrast";

    /**
     * Color temperature of the wallpaper, from -50 (cold) to 50 (warm).
     */
    @Hide
    public static final String WALLPAPER_WARMTH = "wallpaper_warmth";

    /**
     * How dark the corners of the wallpaper get, in percent.
     */
    @Hide
    public static final String WALLPAPER_VIGNETTE = "wallpaper_vignette";

    /**
     * How much film grain the wallpaper has, in percent.
     */
    @Hide
    public static final String WALLPAPER_GRAIN = "wallpaper_grain";

    /**
     * Whether the apps of {@link #SEPARATE_APP_SOUND_APPS} play on the speaker while headphones or
     * a Bluetooth speaker are connected.
     */
    @Hide
    public static final String SEPARATE_APP_SOUND_ENABLED = "separate_app_sound_enabled";

    /**
     * Packages, separated by |.
     */
    @Hide
    public static final String SEPARATE_APP_SOUND_APPS = "separate_app_sound_apps";

    /**
     * Whether the links of selected and copied text can be copied without tracking codes.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_ENABLED = "link_cleaner_enabled";

    /**
     * Whether copied text gets a button that cleans its links. The default is 1.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_CLIPBOARD_ACTION = "link_cleaner_clipboard_action";

    /**
     * Whether known tracking codes are removed from links. The default is 1.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_TRACKERS = "link_cleaner_trackers";

    /**
     * Whether the codes of link shorteners and marketing tools are removed. The default is 1.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_SHORTENERS = "link_cleaner_shorteners";

    /**
     * Whether the rules for single sites are applied. The default is 1.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_BUILTIN_RULES = "link_cleaner_builtin_rules";

    /**
     * Whether short links are followed to where they lead. This asks the site of the link.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_REDIRECTION = "link_cleaner_redirection";

    /**
     * Whether the cleaned link is opened after it was copied.
     */
    @Hide
    @Readable
    public static final String LINK_CLEANER_OPEN_IN_BROWSER = "link_cleaner_open_in_browser";

    /**
     * How much further from the left edge the status bar starts, in dp (0-40).
     */
    @Hide
    public static final String STATUS_BAR_MARGIN_START = "status_bar_margin_start";

    /**
     * How much further from the right edge the status bar ends, in dp (0-40).
     */
    @Hide
    public static final String STATUS_BAR_MARGIN_END = "status_bar_margin_end";

    /**
     * How much lower the contents of the status bar are, in dp (0-16).
     */
    @Hide
    public static final String STATUS_BAR_MARGIN_TOP = "status_bar_margin_top";

    /**
     * How opaque the background of notifications in the shade is, in percent, or -1 for the color
     * of the system. Only while the blur is on; without it they are opaque.
     */
    @Hide
    public static final String NOTIFICATION_OPACITY = "notification_opacity";

    /**
     * The same as {@link #NOTIFICATION_OPACITY} on the lock screen.
     */
    @Hide
    public static final String NOTIFICATION_OPACITY_LOCKSCREEN = "notification_opacity_lockscreen";

    /**
     * Whether apps open from the fingerprint sensor: the finger stays on it at the unlock, slides
     * to an app and lets go.
     */
    @Hide
    public static final String FINGERPRINT_APPS_ENABLED = "fingerprint_apps_enabled";

    /**
     * Up to five packages for {@link #FINGERPRINT_APPS_ENABLED}, separated by |, from the left to
     * the right.
     */
    @Hide
    public static final String FINGERPRINT_APPS = "fingerprint_apps";

    /**
     * How long the finger has to stay after the unlock, in ms (200-1500). The default is 400.
     */
    @Hide
    public static final String FINGERPRINT_APPS_HOLD_TIME = "fingerprint_apps_hold_time";

    /**
     * Whether the lock screen gets new wallpapers from the internet.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_ENABLED = "online_wallpaper_enabled";

    /**
     * Where they are from: 0 picsum.photos, 1 {@link #ONLINE_WALLPAPER_LINKS}.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_SOURCE = "online_wallpaper_source";

    /**
     * Links to pictures, one in each line. They have to start with https://.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_LINKS = "online_wallpaper_links";

    /**
     * How long a wallpaper stays at least, in minutes. It changes when the screen goes off; with 0,
     * the default, each time.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_INTERVAL = "online_wallpaper_interval";

    /**
     * Whether pictures are only fetched where data costs nothing. The default is 1.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_UNMETERED_ONLY = "online_wallpaper_unmetered_only";

    /**
     * Any new value changes the wallpaper at once.
     */
    @Hide
    public static final String ONLINE_WALLPAPER_NOW = "online_wallpaper_now";

    /**
     * Whether the edge light is on when a notification arrives while the phone sleeps.
     * 1 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_ON_NOTIFICATION = "edge_light_on_notification";

    /**
     * Whether the edge light is on when the user checks the phone with a tap, a double tap or by
     * lifting it. 1 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_ON_CHECK = "edge_light_on_check";

    /**
     * Whether the edge light is on when a notification arrives while the phone is in use.
     * 0 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_WHILE_IN_USE = "edge_light_while_in_use";

    /**
     * Whether the edge light stays on with the always-on display.
     * 0: no (default), 1: always, 2: while notifications are waiting.
     */
    @Hide
    public static final String EDGE_LIGHT_AOD = "edge_light_aod";

    /**
     * For how many seconds {@link #EDGE_LIGHT_AOD} keeps the light on, 0 (default) for as long as
     * the always-on display is there.
     */
    @Hide
    public static final String EDGE_LIGHT_AOD_SECONDS = "edge_light_aod_seconds";

    /**
     * Speed of the edge light in percent, 25 to 200.
     */
    @Hide
    public static final String EDGE_LIGHT_SPEED = "edge_light_speed";

    /**
     * How far the edge light shines into the screen, 0 (default) to 100.
     */
    @Hide
    public static final String EDGE_LIGHT_GLOW = "edge_light_glow";

    /**
     * Length of the lights in the designs of the edge light, 5 to 100.
     */
    @Hide
    public static final String EDGE_LIGHT_DESIGN_LENGTH = "edge_light_design_length";

    /**
     * Size of the lights in the designs of the edge light, 5 to 100.
     */
    @Hide
    public static final String EDGE_LIGHT_DESIGN_SIZE = "edge_light_design_size";

    /**
     * How many lights the designs of the edge light have, 10 to 100.
     */
    @Hide
    public static final String EDGE_LIGHT_DESIGN_DENSITY = "edge_light_design_density";

    /**
     * Whether the designs of the edge light run the other way round.
     */
    @Hide
    public static final String EDGE_LIGHT_BACKWARDS = "edge_light_backwards";

    /**
     * Emergency lights as the edge light, one of the styles of
     * com.android.internal.graphics.PolicePatterns. 0 (default) for none.
     */
    @Hide
    public static final String EDGE_LIGHT_POLICE_STYLE = "edge_light_police_style";

    /**
     * Where the emergency lights are. 0: along the edges (default), 1: a light bar above, 2: a
     * light bar below, 3: both bars.
     */
    @Hide
    public static final String EDGE_LIGHT_POLICE_PLACE = "edge_light_police_place";

    /**
     * Color of the emergency lights on the left side.
     */
    @Hide
    public static final String EDGE_LIGHT_POLICE_LEFT = "edge_light_police_left";

    /**
     * Color of the emergency lights on the right side.
     */
    @Hide
    public static final String EDGE_LIGHT_POLICE_RIGHT = "edge_light_police_right";

    /**
     * Two lights that bulge from the left and the right edge, as the edge light of ION did.
     * 0: no (default), 1: a thin arc, 2: a narrow light that fades inwards, 3: a wide one.
     */
    @Hide
    public static final String EDGE_LIGHT_SIDES = "edge_light_sides";

    /**
     * Where the color of the left light of {@link #EDGE_LIGHT_SIDES} is from: accent (default),
     * notification, wallpaper or custom.
     */
    @Hide
    public static final String EDGE_LIGHT_LEFT_COLOR_MODE = "edge_light_left_color_mode";

    /**
     * Color of the left light of {@link #EDGE_LIGHT_SIDES} in the custom mode.
     */
    @Hide
    public static final String EDGE_LIGHT_LEFT_COLOR = "edge_light_left_color";

    /**
     * Width of the left light of {@link #EDGE_LIGHT_SIDES} in percent: 0 is nothing, 100 is as
     * wide as the style allows. 80 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_LEFT_REACH = "edge_light_left_reach";

    /**
     * How many milliseconds a round of the left light of {@link #EDGE_LIGHT_SIDES} takes.
     * 2000 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_LEFT_DURATION = "edge_light_left_duration";

    /**
     * Whether the left light of {@link #EDGE_LIGHT_SIDES} shrinks again instead of starting
     * anew. 0 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_LEFT_REVERSES = "edge_light_left_reverses";

    /**
     * Where the color of the right light of {@link #EDGE_LIGHT_SIDES} is from: accent (default),
     * notification, wallpaper or custom.
     */
    @Hide
    public static final String EDGE_LIGHT_RIGHT_COLOR_MODE = "edge_light_right_color_mode";

    /**
     * Color of the right light of {@link #EDGE_LIGHT_SIDES} in the custom mode.
     */
    @Hide
    public static final String EDGE_LIGHT_RIGHT_COLOR = "edge_light_right_color";

    /**
     * Width of the right light of {@link #EDGE_LIGHT_SIDES} in percent: 0 is nothing, 100 is as
     * wide as the style allows. 80 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_RIGHT_REACH = "edge_light_right_reach";

    /**
     * How many milliseconds a round of the right light of {@link #EDGE_LIGHT_SIDES} takes.
     * 2000 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_RIGHT_DURATION = "edge_light_right_duration";

    /**
     * Whether the right light of {@link #EDGE_LIGHT_SIDES} shrinks again instead of starting
     * anew. 0 by default.
     */
    @Hide
    public static final String EDGE_LIGHT_RIGHT_REVERSES = "edge_light_right_reverses";

    /**
     * Look of the power menu, one of the styles of
     * {@code com.android.internal.powermenu.PowerMenuLook}. 0 (default) is the menu of Android.
     */
    @Hide
    public static final String POWER_MENU_STYLE = "power_menu_style";

    /**
     * What is behind the power menu of {@link #POWER_MENU_STYLE}: 0 the screen blurred (default),
     * 1 the screen darkened, 2 black.
     */
    @Hide
    public static final String POWER_MENU_BACKGROUND = "power_menu_background";

    /**
     * Color of the power menu of {@link #POWER_MENU_STYLE}. 0 (default) is the color of the theme.
     */
    @Hide
    public static final String POWER_MENU_COLOR = "power_menu_color";

    /**
     * Whether the power menu of {@link #POWER_MENU_STYLE} asks for a second tap before it restarts
     * or powers off. 0 by default.
     */
    @Hide
    public static final String POWER_MENU_CONFIRM = "power_menu_confirm";

    /**
     * Picture on the always-on display, one of the styles of
     * {@code com.android.internal.graphics.AmbientLook}. 0 (default) is none.
     */
    @Hide
    public static final String AMBIENT_PICTURE_STYLE = "ambient_picture_style";

    /**
     * Which picture {@link #AMBIENT_PICTURE_STYLE} shows: 0 the wallpaper of the lock screen
     * (default), 1 one that the user has picked.
     */
    @Hide
    public static final String AMBIENT_PICTURE_SOURCE = "ambient_picture_source";

    /**
     * Colors of the picture on the always-on display: 0 its own (default), 1 grey, 2 those of the
     * theme.
     */
    @Hide
    public static final String AMBIENT_PICTURE_COLOR = "ambient_picture_color";

    /**
     * Brightness of the picture on the always-on display in percent: 10-100. 0 (default) is what
     * suits the style.
     */
    @Hide
    public static final String AMBIENT_PICTURE_BRIGHTNESS = "ambient_picture_brightness";

    /**
     * Shape of the window on the always-on display: 0 arch (default), 1 circle, 2 rounded square,
     * 3 zero and one.
     */
    @Hide
    public static final String AMBIENT_PICTURE_SHAPE = "ambient_picture_shape";

    /**
     * Thickness of the lines on the always-on display: 0-2, 1 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_THICKNESS = "ambient_picture_thickness";

    /**
     * Whether the lines on the always-on display include small details. 0 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_DETAIL = "ambient_picture_detail";

    /**
     * Distance of the dots on the always-on display in dp: 5-14, 7 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_SPACING = "ambient_picture_spacing";

    /**
     * Height of the strip on the always-on display in dp: 60-320, 170 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_STRIP_HEIGHT = "ambient_picture_strip_height";

    /**
     * When the picture is on the always-on display: 0 always (default), 1 only while charging, 2
     * for ten seconds.
     */
    @Hide
    public static final String AMBIENT_PICTURE_WHEN = "ambient_picture_when";

    /**
     * Whether the always-on display goes without the picture from 11 pm to 6 am. 0 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_NIGHT_OFF = "ambient_picture_night_off";

    /**
     * Whether the always-on display goes without the picture below 20% of battery. 1 by default.
     */
    @Hide
    public static final String AMBIENT_PICTURE_LOW_BATTERY_OFF =
            "ambient_picture_low_battery_off";

    /**
     * Which picture the cutout of the subject belongs to: the id of a wallpaper, -1 the picture
     * of the user, 0 none.
     */
    @Hide
    public static final String AMBIENT_PICTURE_SUBJECT = "ambient_picture_subject";

    /**
     * Goes up when the picture of the user or the cutout is another one.
     */
    @Hide
    public static final String AMBIENT_PICTURE_REVISION = "ambient_picture_revision";
}
