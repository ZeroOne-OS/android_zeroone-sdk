/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.wifi.tether

import android.content.Context
import android.view.LayoutInflater
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import org.zeroone.hub.data.HotspotGuardStore

/** Turns the hotspot off after this much data, the same limit as on the page of the Hub. */
class HotspotDataLimitPreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key), Preference.OnPreferenceChangeListener {

    private var dialog: AlertDialog? = null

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
                .plus(mContext.getString(R.string.zeroone_hotspot_guard_custom))
                .toTypedArray()
        list.entryValues = limits.map { it.toString() }.plus(CUSTOM).toTypedArray()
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
        if (newValue == CUSTOM) {
            askForLimit(preference)
            return false
        }
        val limit = (newValue as? String)?.toIntOrNull() ?: return false
        HotspotGuardStore.setDataLimitMb(mContext, limit)
        updateState(preference)
        return true
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        viewLifecycleOwner.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) {
                    dialog?.dismiss()
                    dialog = null
                }
            }
        )
    }

    private fun askForLimit(preference: Preference) {
        val context = preference.context
        val view = LayoutInflater.from(context).inflate(R.layout.zeroone_hotspot_custom_limit, null)
        val input = view.requireViewById<EditText>(R.id.limit)
        val units = view.requireViewById<RadioGroup>(R.id.units)
        view.requireViewById<TextView>(R.id.range).text =
            context.getString(R.string.zeroone_hotspot_guard_custom_range, "1 MB", "1024 GB")

        val shown =
            AlertDialog.Builder(context)
                .setTitle(R.string.zeroone_hotspot_guard_limit)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok) { _, _ ->
                    valueOf(input, units)?.let {
                        HotspotGuardStore.setDataLimitMb(mContext, it)
                        updateState(preference)
                    }
                }
                .create()
        dialog?.dismiss()
        dialog = shown
        shown.show()

        val button = shown.getButton(AlertDialog.BUTTON_POSITIVE)
        button.isEnabled = false
        input.doAfterTextChanged { button.isEnabled = valueOf(input, units) != null }
        units.setOnCheckedChangeListener { _, _ ->
            button.isEnabled = valueOf(input, units) != null
        }
    }

    private fun valueOf(input: EditText, units: RadioGroup): Int? =
        HotspotGuardStore.parseCustom(
            input.text.toString(),
            if (units.checkedRadioButtonId == R.id.unit_gb) 1024 else 1,
            HotspotGuardStore.MAX_DATA_LIMIT_MB,
        )

    private companion object {
        const val CUSTOM = "custom"
    }
}
