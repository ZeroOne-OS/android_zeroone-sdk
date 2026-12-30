/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.provider;

import android.annotation.Hide;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** What {@link Settings} needs to know about the keys that ZeroOne adds to it. */
@Hide
final class ZeroOneSettings {

    private ZeroOneSettings() {}

    /** The keys of a settings table with those of ZeroOne, which the class only inherits. */
    static Field[] getKeyFields(Class<?> table) {
        final List<Field> fields = new ArrayList<>(Arrays.asList(table.getDeclaredFields()));
        for (Class<?> keys : table.getInterfaces()) {
            fields.addAll(Arrays.asList(keys.getDeclaredFields()));
        }
        return fields.toArray(new Field[0]);
    }
}
