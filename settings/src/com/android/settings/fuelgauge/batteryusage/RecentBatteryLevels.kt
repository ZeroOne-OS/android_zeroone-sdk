/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.fuelgauge.batteryusage

import android.content.Context
import android.text.format.DateUtils
import android.util.Log

/** The battery level hour by hour, from the records the battery usage page is made of. */
object RecentBatteryLevels {
    private const val TAG = "RecentBatteryLevels"
    const val HOURS = 24

    /**
     * One level for each of the last [HOURS] hours, the oldest first; the last one is [now] itself.
     * Null where nothing was recorded, and empty when there is too little to show.
     */
    fun read(context: Context, now: Int): List<Int?> {
        val end = System.currentTimeMillis()
        val start = end - HOURS * DateUtils.HOUR_IN_MILLIS
        val records = try {
            // One hour more, for the level the first hour starts from
            DatabaseUtils.getHistoryMapSinceQueryTimestamp(context, start - DateUtils.HOUR_IN_MILLIS)
        } catch (e: RuntimeException) {
            Log.w(TAG, "No battery history", e)
            return emptyList()
        }
        val levels = records.mapNotNull { (time, entries) ->
            entries.values.firstOrNull()?.mBatteryLevel?.takeIf { it in 1..100 }?.let { time to it }
        }.sortedBy { it.first } + (end to now)
        if (levels.size < 4) return emptyList()
        return (1..HOURS).map { hour ->
            val at = start + hour * DateUtils.HOUR_IN_MILLIS
            val before = levels.lastOrNull { it.first <= at } ?: return@map null
            val after = levels.firstOrNull { it.first >= at } ?: return@map before.second
            if (after.first == before.first) return@map before.second
            val share = (at - before.first).toFloat() / (after.first - before.first)
            (before.second + (after.second - before.second) * share).toInt()
        }
    }
}
