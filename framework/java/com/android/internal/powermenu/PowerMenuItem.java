/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.graphics.drawable.Drawable;

import java.util.List;

/** One thing that the power menu can do. What happens then is up to whoever shows the menu. */
public final class PowerMenuItem {
    public static final int OTHER = 0;
    public static final int POWER_OFF = 1;
    public static final int RESTART = 2;
    public static final int RECOVERY = 3;
    public static final int BOOTLOADER = 4;
    public static final int FASTBOOT = 5;
    public static final int DOWNLOAD = 6;
    public static final int SYSTEM_UI = 7;
    public static final int SCREENSHOT = 8;
    public static final int LOCK = 9;
    public static final int USERS = 10;
    public static final int AIRPLANE = 11;
    public static final int EMERGENCY = 12;
    /** Shows the items that a style has no place for. */
    static final int MORE = 13;
    static final int BACK = 14;
    static final int ADVANCED = 15;

    public final int kind;
    @NonNull
    public final String label;
    /** Used when the kind has no sign of its own. */
    @Nullable
    final Drawable icon;
    /** Whether something that stays on is on, such as airplane mode. */
    final boolean isOn;
    /** Whether a long press does something else, such as a restart in safe mode. */
    final boolean hasLongPress;
    /** What {@link #MORE} opens, otherwise empty. */
    final List<PowerMenuItem> others;

    public PowerMenuItem(int kind, @NonNull String label, @Nullable Drawable icon, boolean isOn,
            boolean hasLongPress) {
        this(kind, label, icon, isOn, hasLongPress, List.of());
    }

    /** An item that opens a list of others. */
    PowerMenuItem(@NonNull String label, @NonNull List<PowerMenuItem> others) {
        this(MORE, label, null, false, false, List.copyOf(others));
    }

    private PowerMenuItem(int kind, String label, Drawable icon, boolean isOn,
            boolean hasLongPress, List<PowerMenuItem> others) {
        this.kind = kind;
        this.label = label;
        // The styles tint it, and others may use the same picture
        this.icon = icon == null ? null : icon.mutate();
        this.isOn = isOn;
        this.hasLongPress = hasLongPress;
        this.others = others;
    }

    /** One of the ways to restart that are not the usual one. */
    boolean isAdvanced() {
        return kind >= RECOVERY && kind <= SYSTEM_UI;
    }

    /** The phone stops for a while, so a touch by mistake is a nuisance. */
    boolean isInterrupting() {
        return kind >= POWER_OFF && kind <= SYSTEM_UI;
    }
}
