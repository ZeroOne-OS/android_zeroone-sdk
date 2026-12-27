/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.app.settings.SettingsEnums
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.ConnectivityManager
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.UserManager
import android.provider.Settings
import android.telephony.TelephonyManager
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceScreen
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher
import com.android.settings.network.tether.TetherSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.zeroone.support.expressive.ExpressiveQuickTile

private const val TAG = "ZeroOneQuickTiles"

/** Long enough for a radio to say that it did not switch after all. */
private const val SETTLE_MILLIS = 2500L

/** The four connections one switches most, on top of the Network page. */
object ZeroOneNetworkQuickTiles {
    private const val PREF_KEY = "zeroone_network_quick_tiles"

    @JvmStatic
    fun attach(context: Context, screen: PreferenceScreen?) {
        if (screen == null || screen.findPreference<QuickTilesPreference>(PREF_KEY) != null) return
        screen.addPreference(
            QuickTilesPreference(context).apply {
                key = PREF_KEY
                order = -100
            },
        )
    }
}

private class QuickTilesPreference(context: Context) : ZeroOneComposePreference(context) {
    @Composable
    override fun Content() {
        QuickTiles()
    }
}

/** A connection: on or off, and whether it may be switched now. */
@Immutable
private data class Link(val on: Boolean = false, val can: Boolean = false, val name: String? = null)

@Immutable
private data class Links(
    val wifi: Link = Link(),
    val data: Link = Link(),
    val hotspot: Link = Link(),
    val airplane: Link = Link(),
)

@Suppress("DEPRECATION")
private fun readLinks(context: Context): Links {
    val users = context.getSystemService(UserManager::class.java)
    fun allowed(restriction: String) = users?.hasUserRestriction(restriction) != true
    val wifi = context.getSystemService(WifiManager::class.java)
    val phone = context.getSystemService(TelephonyManager::class.java)
    val airplane = Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
    val wifiOn = wifi?.isWifiEnabled == true
    val sim = phone != null && phone.isDataCapable && phone.simState == TelephonyManager.SIM_STATE_READY
    return Links(
        wifi = Link(
            on = wifiOn,
            can = wifi != null && allowed(UserManager.DISALLOW_CHANGE_WIFI_STATE),
            name = wifi?.takeIf { wifiOn }?.connectionInfo?.ssid?.removeSurrounding("\"")
                ?.takeIf { it.isNotBlank() && it != WifiManager.UNKNOWN_SSID },
        ),
        data = Link(
            on = sim && !airplane && phone?.isDataEnabled == true,
            can = sim && !airplane && allowed(UserManager.DISALLOW_CONFIG_MOBILE_NETWORKS),
        ),
        hotspot = Link(
            on = wifi?.isWifiApEnabled == true,
            can = !airplane && allowed(UserManager.DISALLOW_CONFIG_TETHERING),
        ),
        airplane = Link(on = airplane, can = allowed(UserManager.DISALLOW_AIRPLANE_MODE)),
    )
}

private fun linkChanges(context: Context): Flow<Unit> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            trySend(Unit)
        }
    }
    context.registerReceiver(
        receiver,
        IntentFilter().apply {
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION)
            addAction(WifiManager.WIFI_AP_STATE_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(TelephonyManager.ACTION_SIM_CARD_STATE_CHANGED)
        },
    )
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            trySend(Unit)
        }
    }
    // Phones with two SIMs have one of these for each, by the number at its end
    listOf(Settings.Global.MOBILE_DATA, Settings.Global.AIRPLANE_MODE_ON).forEach {
        context.contentResolver.registerContentObserver(Settings.Global.getUriFor(it), true, observer)
    }
    trySend(Unit)
    awaitClose {
        context.unregisterReceiver(receiver)
        context.contentResolver.unregisterContentObserver(observer)
    }
}.conflate()

@Composable
private fun QuickTiles() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var links by remember { mutableStateOf(Links()) }
    var taps by remember { mutableIntStateOf(0) }
    suspend fun read() {
        links = withContext(Dispatchers.IO) { readLinks(context) }
    }
    LaunchedEffect(context, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { linkChanges(context).collect { read() } }
    }
    LaunchedEffect(taps) {
        // The tile shows what was asked for at once; here it learns what came of it
        if (taps > 0) {
            delay(SETTLE_MILLIS)
            read()
        }
    }
    fun switch(expected: Links, act: () -> Unit) {
        try {
            act()
            links = expected
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not switch", e)
        }
        taps++
    }
    val on = stringResource(R.string.switch_on_text)
    val off = stringResource(R.string.switch_off_text)
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ExpressiveQuickTile(
                title = stringResource(R.string.wifi),
                subtitle = links.wifi.name ?: if (links.wifi.on) on else off,
                icon = Icons.Rounded.Wifi,
                active = links.wifi.on,
                enabled = links.wifi.can,
                onClick = {
                    val next = !links.wifi.on
                    switch(links.copy(wifi = links.wifi.copy(on = next, name = null))) {
                        @Suppress("DEPRECATION")
                        context.getSystemService(WifiManager::class.java)?.isWifiEnabled = next
                    }
                },
                modifier = Modifier.weight(1f),
            )
            ExpressiveQuickTile(
                title = stringResource(R.string.mobile_data_settings_title),
                subtitle = if (links.data.on) on else off,
                icon = Icons.Rounded.SignalCellularAlt,
                active = links.data.on,
                enabled = links.data.can,
                onClick = {
                    val next = !links.data.on
                    switch(links.copy(data = links.data.copy(on = next))) {
                        context.getSystemService(TelephonyManager::class.java)?.isDataEnabled = next
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // Opens its page: the name and the password matter more than the switch
            ExpressiveQuickTile(
                title = stringResource(R.string.wifi_hotspot_checkbox_text),
                subtitle = if (links.hotspot.on) on else off,
                icon = Icons.Rounded.WifiTethering,
                active = links.hotspot.on,
                enabled = links.hotspot.can,
                onClick = {
                    SubSettingLauncher(context)
                        .setDestination(TetherSettings::class.java.name)
                        .setSourceMetricsCategory(SettingsEnums.SETTINGS_NETWORK_CATEGORY)
                        .launch()
                },
                modifier = Modifier.weight(1f),
            )
            ExpressiveQuickTile(
                title = stringResource(R.string.airplane_mode),
                subtitle = if (links.airplane.on) on else off,
                icon = Icons.Rounded.AirplanemodeActive,
                active = links.airplane.on,
                enabled = links.airplane.can,
                onClick = {
                    val next = !links.airplane.on
                    switch(links.copy(airplane = links.airplane.copy(on = next))) {
                        context.getSystemService(ConnectivityManager::class.java)?.setAirplaneMode(next)
                    }
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}
