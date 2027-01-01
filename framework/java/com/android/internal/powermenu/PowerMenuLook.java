/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import android.content.ContentResolver;
import android.os.UserHandle;
import android.provider.Settings;

/** What the user has chosen about the look of the power menu. */
public final class PowerMenuLook {
    /** The menu of Android. The views here have no part in it. */
    public static final int STYLE_ANDROID = 0;
    /** Pull a knob up to restart and down to power off. */
    public static final int STYLE_SLIDER = 1;
    /** Turn a dial to what you want, then tap its middle. */
    public static final int STYLE_DIAL = 2;
    /** The items come out of the power key. */
    public static final int STYLE_SIDE = 3;
    /** Hold the 0 to power off and the 1 to restart. */
    public static final int STYLE_HOLD = 4;
    /** A sheet from below with everything on it. */
    public static final int STYLE_SHEET = 5;
    /** A page of large words to hold. */
    public static final int STYLE_LETTERS = 6;
    /** A console that types the command. */
    public static final int STYLE_CONSOLE = 7;

    public static final int BACKGROUND_BLUR = 0;
    public static final int BACKGROUND_DARK = 1;
    public static final int BACKGROUND_BLACK = 2;

    /** All the settings that {@link #read} reads. */
    public static final String[] KEYS = {
        Settings.System.POWER_MENU_STYLE,
        Settings.System.POWER_MENU_BACKGROUND,
        Settings.System.POWER_MENU_COLOR,
        Settings.System.POWER_MENU_CONFIRM,
    };

    public final int style;
    public final int background;
    /** An opaque color, or 0 for that of the theme. */
    public final int color;
    /** Ask for a second tap where one tap would do. */
    public final boolean confirm;

    public PowerMenuLook(int style, int background, int color, boolean confirm) {
        this.style = style >= STYLE_ANDROID && style <= STYLE_CONSOLE ? style : STYLE_ANDROID;
        this.background = background;
        this.color = color == 0 ? 0 : color | 0xFF000000;
        this.confirm = confirm;
    }

    /** What the current user has chosen. */
    public static PowerMenuLook read(ContentResolver resolver) {
        return new PowerMenuLook(
                get(resolver, Settings.System.POWER_MENU_STYLE, STYLE_ANDROID),
                get(resolver, Settings.System.POWER_MENU_BACKGROUND, BACKGROUND_BLUR),
                get(resolver, Settings.System.POWER_MENU_COLOR, 0),
                get(resolver, Settings.System.POWER_MENU_CONFIRM, 0) == 1);
    }

    private static int get(ContentResolver resolver, String key, int fallback) {
        return Settings.System.getIntForUser(resolver, key, fallback, UserHandle.USER_CURRENT);
    }

    /** Whether one tap is enough in this style, so that {@link #confirm} changes something. */
    public static boolean hasConfirm(int style) {
        return style == STYLE_SIDE || style == STYLE_SHEET;
    }

    /** Whether the style leaves the background to {@link #background}. */
    public static boolean hasBackground(int style) {
        return style == STYLE_SLIDER || style == STYLE_DIAL || style == STYLE_HOLD
                || style == STYLE_SHEET;
    }

    /** Whether the screen behind the menu should be blurred. */
    public boolean wantsBlur() {
        return hasBackground(style) && background == BACKGROUND_BLUR;
    }
}
