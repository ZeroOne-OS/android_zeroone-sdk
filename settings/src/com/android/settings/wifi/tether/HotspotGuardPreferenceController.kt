/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.wifi.tether

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.BasePreferenceController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.zeroone.hub.data.HotspotGuardStore
import org.zeroone.settings.ZeroOneHubLink

/** The connected devices and the data of this hotspot session. Opens the same page of the Hub. */
class HotspotGuardPreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key) {

    private var preference: Preference? = null

    override fun getAvailabilityStatus() = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preference = screen.findPreference(preferenceKey)
    }

    override fun onViewCreated(viewLifecycleOwner: LifecycleOwner) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    val state = withContext(Dispatchers.IO) { HotspotGuardStore.loadLive() }
                    preference?.summary = summaryOf(state)
                    delay(REFRESH_MS)
                }
            }
        }
    }

    private fun summaryOf(state: HotspotGuardStore.LiveHotspotState): String {
        val data = HotspotGuardStore.formatBytes(state.sessionBytes)
        return when {
            state.active ->
                mContext.getString(R.string.zeroone_hotspot_guard_active, state.clientCount, data)
            state.sessionBytes > 0 ->
                mContext.getString(R.string.zeroone_hotspot_guard_last_session, data)
            else -> mContext.getString(R.string.zeroone_hotspot_guard_off)
        }
    }

    override fun handlePreferenceTreeClick(preference: Preference): Boolean {
        if (preference.key != preferenceKey) return super.handlePreferenceTreeClick(preference)
        mContext.startActivity(ZeroOneHubLink.intent("hotspot_guard"))
        return true
    }

    private companion object {
        const val REFRESH_MS = 3000L
    }
}
