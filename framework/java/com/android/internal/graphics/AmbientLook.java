/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

import android.content.ContentResolver;
import android.os.UserHandle;
import android.provider.Settings;

/** What the user has chosen about the picture on the always-on display. */
public final class AmbientLook {
    public static final int STYLE_OFF = 0;
    /** The whole picture, dimmed and darker behind the clock. */
    public static final int STYLE_PICTURE = 1;
    /** Only the subject of the picture, on black. */
    public static final int STYLE_SUBJECT = 2;
    /** Thin lines where the picture changes. */
    public static final int STYLE_OUTLINE = 3;
    /** Dots that are larger where the picture is brighter. */
    public static final int STYLE_DOTS = 4;
    /** The picture through a window of some shape. */
    public static final int STYLE_WINDOW = 5;
    /** The digits of a large clock are filled with the picture. */
    public static final int STYLE_CLOCK = 6;
    /** A strip that wanders over the picture. */
    public static final int STYLE_STRIP = 7;
    /** The subject as a small sticker that changes its place. */
    public static final int STYLE_STICKER = 8;

    public static final int SOURCE_WALLPAPER = 0;
    public static final int SOURCE_OWN = 1;

    public static final int COLOR_ORIGINAL = 0;
    public static final int COLOR_GREY = 1;
    public static final int COLOR_THEME = 2;

    public static final int SHAPE_ARCH = 0;
    public static final int SHAPE_CIRCLE = 1;
    public static final int SHAPE_SQUIRCLE = 2;
    public static final int SHAPE_ZERO_ONE = 3;

    public static final int WHEN_ALWAYS = 0;
    public static final int WHEN_CHARGING = 1;
    /** For ten seconds after the screen has turned off. */
    public static final int WHEN_BRIEFLY = 2;

    public static final int MIN_BRIGHTNESS = 10;
    public static final int MIN_SPACING = 5;
    public static final int MAX_SPACING = 14;
    public static final int MIN_STRIP = 60;
    public static final int MAX_STRIP = 320;

    /** No cutout belongs to the picture. */
    public static final int NO_SUBJECT = 0;
    /** The cutout belongs to the own picture. Other values are ids of a wallpaper. */
    public static final int SUBJECT_OF_OWN = -1;

    /** Where ZeroOne Hub puts the files below, and SystemUI reads them. */
    public static final String DIRECTORY = "/data/misc/zeroone_lockstudio";
    public static final String OWN_FILE = "ambient_picture.jpg";
    public static final String SUBJECT_FILE = "ambient_subject.png";

    /** All the settings that {@link #read} reads. */
    public static final String[] KEYS = {
        Settings.System.AMBIENT_PICTURE_STYLE,
        Settings.System.AMBIENT_PICTURE_SOURCE,
        Settings.System.AMBIENT_PICTURE_COLOR,
        Settings.System.AMBIENT_PICTURE_BRIGHTNESS,
        Settings.System.AMBIENT_PICTURE_SHAPE,
        Settings.System.AMBIENT_PICTURE_THICKNESS,
        Settings.System.AMBIENT_PICTURE_DETAIL,
        Settings.System.AMBIENT_PICTURE_SPACING,
        Settings.System.AMBIENT_PICTURE_STRIP_HEIGHT,
        Settings.System.AMBIENT_PICTURE_WHEN,
        Settings.System.AMBIENT_PICTURE_NIGHT_OFF,
        Settings.System.AMBIENT_PICTURE_LOW_BATTERY_OFF,
        Settings.System.AMBIENT_PICTURE_SUBJECT,
        Settings.System.AMBIENT_PICTURE_REVISION,
    };

    /** How bright each style is unless the user says something else. */
    private static final int[] BRIGHTNESS = {0, 40, 60, 85, 75, 70, 80, 70, 80};

    public final int style;
    public final int source;
    public final int color;
    /** In percent of what the picture has. */
    public final int brightness;
    public final int shape;
    /** Of the lines: 0 to 2. */
    public final int thickness;
    /** Whether small lines stay. */
    public final boolean detail;
    /** Of the dots, in dp. */
    public final int spacing;
    /** In dp. */
    public final int stripHeight;
    public final int when;
    /** Only the clock from 11 pm to 6 am. */
    public final boolean nightOff;
    /** Only the clock with less than 20% in the battery. */
    public final boolean lowBatteryOff;
    /** Which picture the cutout belongs to. */
    public final int subject;
    /** Another number means that one of the files is another one. */
    public final int revision;

    public AmbientLook(int style, int source, int color, int brightness, int shape, int thickness,
            boolean detail, int spacing, int stripHeight, int when, boolean nightOff,
            boolean lowBatteryOff, int subject, int revision) {
        this.style = style >= STYLE_OFF && style <= STYLE_STICKER ? style : STYLE_OFF;
        this.source = source;
        this.color = color;
        this.brightness = brightness <= 0 ? BRIGHTNESS[this.style]
                : Math.max(MIN_BRIGHTNESS, Math.min(100, brightness));
        this.shape = shape;
        this.thickness = Math.max(0, Math.min(2, thickness));
        this.detail = detail;
        this.spacing = Math.max(MIN_SPACING, Math.min(MAX_SPACING, spacing));
        this.stripHeight = Math.max(MIN_STRIP, Math.min(MAX_STRIP, stripHeight));
        this.when = when;
        this.nightOff = nightOff;
        this.lowBatteryOff = lowBatteryOff;
        this.subject = subject;
        this.revision = revision;
    }

    /** What the current user has chosen. */
    public static AmbientLook read(ContentResolver resolver) {
        return new AmbientLook(
                get(resolver, Settings.System.AMBIENT_PICTURE_STYLE, STYLE_OFF),
                get(resolver, Settings.System.AMBIENT_PICTURE_SOURCE, SOURCE_WALLPAPER),
                get(resolver, Settings.System.AMBIENT_PICTURE_COLOR, COLOR_ORIGINAL),
                get(resolver, Settings.System.AMBIENT_PICTURE_BRIGHTNESS, 0),
                get(resolver, Settings.System.AMBIENT_PICTURE_SHAPE, SHAPE_ARCH),
                get(resolver, Settings.System.AMBIENT_PICTURE_THICKNESS, 1),
                get(resolver, Settings.System.AMBIENT_PICTURE_DETAIL, 0) == 1,
                get(resolver, Settings.System.AMBIENT_PICTURE_SPACING, 7),
                get(resolver, Settings.System.AMBIENT_PICTURE_STRIP_HEIGHT, 170),
                get(resolver, Settings.System.AMBIENT_PICTURE_WHEN, WHEN_ALWAYS),
                get(resolver, Settings.System.AMBIENT_PICTURE_NIGHT_OFF, 0) == 1,
                get(resolver, Settings.System.AMBIENT_PICTURE_LOW_BATTERY_OFF, 1) == 1,
                get(resolver, Settings.System.AMBIENT_PICTURE_SUBJECT, NO_SUBJECT),
                get(resolver, Settings.System.AMBIENT_PICTURE_REVISION, 0));
    }

    private static int get(ContentResolver resolver, String key, int fallback) {
        return Settings.System.getIntForUser(resolver, key, fallback, UserHandle.USER_CURRENT);
    }

    /** The same with another style, in the brightness of that. */
    public AmbientLook withStyle(int other) {
        return new AmbientLook(other, source, color, 0, shape, thickness, detail, spacing,
                stripHeight, when, nightOff, lowBatteryOff, subject, revision);
    }

    /** Whether the style looks better, or only works, with the cutout of the subject. */
    public static boolean wantsSubject(int style) {
        return style == STYLE_SUBJECT || style == STYLE_STICKER;
    }

    /** Whether the picture itself has to be made again after a change from one to the other. */
    public boolean needsNewPicture(AmbientLook before) {
        if (style != before.style || source != before.source || color != before.color
                || subject != before.subject || revision != before.revision) {
            return true;
        }
        return switch (style) {
            case STYLE_OUTLINE -> thickness != before.thickness || detail != before.detail;
            case STYLE_DOTS -> spacing != before.spacing;
            case STYLE_WINDOW -> shape != before.shape;
            case STYLE_STRIP -> stripHeight != before.stripHeight;
            default -> false;
        };
    }
}
