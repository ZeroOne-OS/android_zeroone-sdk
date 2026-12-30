/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.network.telephony

import android.content.Context
import android.telephony.SubscriptionManager
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.settings.R
import com.android.settings.network.telephony.MobileNetworkSettingsSearchIndex.MobileNetworkSettingsSearchItem
import com.android.settings.network.telephony.MobileNetworkSettingsSearchIndex.MobileNetworkSettingsSearchResult
import com.android.settings.spa.preference.ComposePreferenceController
import com.android.settingslib.spa.widget.preference.SwitchPreference
import com.android.settingslib.spa.widget.preference.SwitchPreferenceModel
import kotlinx.coroutines.launch

/** Lets the modem use 5G standalone (SA) networks, or keeps it to 5G on top of 4G (NSA). */
class NrSaPreferenceController
@JvmOverloads
constructor(
    context: Context,
    key: String,
    private val nrSaRepository: NrSaRepository = NrSaRepository(context),
    private val callStateRepository: CallStateRepository = CallStateRepository(context),
    private val airplaneModeRepository: AirplaneModeRepository = AirplaneModeRepository(context),
) : ComposePreferenceController(context, key) {
    private var subId: Int = SubscriptionManager.INVALID_SUBSCRIPTION_ID

    /** Initial this PreferenceController. */
    fun init(subId: Int) {
        this.subId = subId
    }

    override fun getAvailabilityStatus() =
        if (nrSaRepository.isAvailable(subId)) AVAILABLE else CONDITIONALLY_UNAVAILABLE

    @Composable
    override fun Content() {
        val isInCall by
            remember { callStateRepository.isInCallFlow() }
                .collectAsStateWithLifecycle(initialValue = false)
        val isAirplaneModeOn by
            remember { airplaneModeRepository.airplaneModeChangedFlow() }
                .collectAsStateWithLifecycle(initialValue = false)
        val is5gAllowed by
            remember { nrSaRepository.is5gAllowedFlow(subId) }
                .collectAsStateWithLifecycle(initialValue = true)
        // Asks the modem again after airplane mode, it may not answer while its radio is off.
        val isEnabled by
            remember(isAirplaneModeOn) { nrSaRepository.isEnabledFlow(subId) }
                .collectAsStateWithLifecycle(initialValue = null)
        // The modem takes a moment. Until it has answered, show what was asked for.
        var wanted by remember { mutableStateOf<Boolean?>(null) }
        var isSwitching by remember { mutableStateOf(false) }
        LaunchedEffect(isEnabled) { if (!isSwitching) wanted = null }

        val coroutineScope = rememberCoroutineScope()
        val summary =
            stringResource(
                if (is5gAllowed) R.string.zeroone_nr_sa_summary
                else R.string.zeroone_nr_sa_summary_no_5g
            )
        SwitchPreference(
            object : SwitchPreferenceModel {
                override val title = stringResource(R.string.zeroone_nr_sa_title)
                override val summary = { summary }
                override val changeable = {
                    isEnabled != null &&
                        is5gAllowed &&
                        !isSwitching &&
                        !isInCall &&
                        !isAirplaneModeOn
                }
                override val checked = { wanted ?: isEnabled }
                override val onCheckedChange: (Boolean) -> Unit = { newChecked ->
                    wanted = newChecked
                    isSwitching = true
                    coroutineScope.launch {
                        val success = nrSaRepository.setEnabled(subId, newChecked)
                        isSwitching = false
                        if (!success) {
                            wanted = null
                            Toast.makeText(
                                    mContext,
                                    R.string.zeroone_nr_sa_failed,
                                    Toast.LENGTH_SHORT,
                                )
                                .show()
                        }
                    }
                }
            }
        )
    }

    companion object {
        class NrSaSearchItem(private val context: Context) : MobileNetworkSettingsSearchItem {
            private val nrSaRepository = NrSaRepository(context)

            override fun getSearchResult(subId: Int): MobileNetworkSettingsSearchResult? {
                if (!nrSaRepository.isAvailable(subId)) return null
                return MobileNetworkSettingsSearchResult(
                    key = "zeroone_nr_sa",
                    title = context.getString(R.string.zeroone_nr_sa_title),
                )
            }
        }
    }
}
