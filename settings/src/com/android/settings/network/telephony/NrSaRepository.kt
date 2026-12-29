/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.network.telephony

import android.content.Context
import android.database.ContentObserver
import android.telephony.TelephonyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.zeroone.support.nrsa.NrSa

/** The 5G standalone (SA) switch of a SIM, for devices which have one. */
class NrSaRepository(
    private val context: Context,
    private val nrRepository: NrRepository = NrRepository(context),
) {
    fun isAvailable(subId: Int): Boolean =
        NrSa.isSupported(context) && nrRepository.isNrAvailable(subId)

    /** Whether the modem may use SA networks, or null if it does not say. */
    fun isEnabledFlow(subId: Int): Flow<Boolean?> =
        callbackFlow<Unit> {
                val observer =
                    object : ContentObserver(null) {
                        override fun onChange(selfChange: Boolean) {
                            trySend(Unit)
                        }
                    }
                context.contentResolver.registerContentObserver(NrSa.CONTENT_URI, false, observer)
                trySend(Unit)
                awaitClose { context.contentResolver.unregisterContentObserver(observer) }
            }
            .conflate()
            .map { NrSa.isEnabled(context, subId) }
            .flowOn(Dispatchers.IO)

    /** Whether the preferred network type includes 5G. SA means nothing without it. */
    fun is5gAllowedFlow(subId: Int): Flow<Boolean> =
        context
            .allowedNetworkTypesFlow(subId)
            .map {
                val allowed =
                    context
                        .telephonyManager(subId)
                        .getAllowedNetworkTypesForReason(
                            TelephonyManager.ALLOWED_NETWORK_TYPES_REASON_USER
                        )
                allowed and TelephonyManager.NETWORK_TYPE_BITMASK_NR != 0L
            }
            .distinctUntilChanged()
            .conflate()
            .flowOn(Dispatchers.Default)

    /** Returns whether the modem has taken the change. */
    suspend fun setEnabled(subId: Int, enabled: Boolean): Boolean =
        withContext(Dispatchers.IO) { NrSa.setEnabled(context, subId, enabled) }
}
