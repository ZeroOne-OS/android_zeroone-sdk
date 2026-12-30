/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.wifi.tether

import android.content.Context
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import org.zeroone.hub.data.HotspotGuardStore

/** Turns the hotspot off after this much data, the same limit as on the page of the Hub. */
class HotspotDataLimitPreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key), Preference.OnPreferenceChangeListener {

    override fun getAvailabilityStatus() = AVAILABLE

    override fun updateState(preference: Preference) {
        val list = preference as? ListPreference ?: return
        val limit = HotspotGuardStore.dataLimitMb(mContext)
        val limits = (HotspotGuardStore.DATA_LIMITS_MB + limit).distinct().sorted()
        list.entries =
            limits
                .map {
                    if (it == 0) mContext.getString(R.string.zeroone_hotspot_guard_no_limit)
                    else HotspotGuardStore.formatLimit(it)
                }
                .toTypedArray()
        list.entryValues = limits.map { it.toString() }.toTypedArray()
        list.value = limit.toString()
        list.summary =
            if (limit == 0) mContext.getString(R.string.zeroone_hotspot_guard_no_limit)
            else
                mContext.getString(
                    R.string.zeroone_hotspot_guard_limit_summary,
                    HotspotGuardStore.formatLimit(limit),
                )
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        val limit = (newValue as? String)?.toIntOrNull() ?: return false
        HotspotGuardStore.setDataLimitMb(mContext, limit)
        updateState(preference)
        return true
    }
}
