/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.StatFs
import android.os.SystemProperties
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.AtomicFile
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "ZeroOneHomeStatus"

// Written by the updater after every check (org.lineageos.updater.data.UpdateSignal)
private const val KEY_UPDATE_CHECKED = "zeroone_update_checked"
private const val KEY_UPDATE_LATEST = "zeroone_update_latest"

/** A check older than this says nothing about today. */
private const val CHECK_VALID_MILLIS = 14 * DateUtils.DAY_IN_MILLIS

// Written by system_server (ZeroOneChargingHistoryRecorder)
private const val CHARGING_HISTORY = "zeroone_charging_history.json"

/** The phone slows charging down from about here. */
private const val HOT_CHARGE_C = 43.5

private const val LOW_STORAGE_SHARE = 0.05
private const val LOW_STORAGE_BYTES = 2_000_000_000L

/** The battery as the system sees it. */
@Immutable
data class BatteryNow(
    val level: Int,
    val plugged: Boolean,
    val low: Boolean,
)

/** What is known about system updates. */
@Immutable
data class UpdateNow(
    /** The last check found nothing newer, and it was not long ago. */
    val current: Boolean = false,
    /** What the last check found: "17 · 28 Dec 2026", or null. */
    val available: String? = null,
)

/** Everything but the battery; it does not change while one looks. */
@Immutable
data class PhoneNow(
    val update: UpdateNow = UpdateNow(),
    val storageLow: Boolean = false,
    /** Temperature and time of a charge that got too hot in the last day, or null. */
    val hotCharge: String? = null,
)

/** A date as the language of the phone writes it, such as 28 Dec 2026. */
internal fun shortDate(millis: Long): String =
    SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "dMMMyyyy"), Locale.getDefault())
        .format(Date(millis))

/** Month and year of the security patch, or null when the build does not say. */
internal fun patchMonth(): String? {
    val raw = Build.VERSION.SECURITY_PATCH
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw)!!
        SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), "MMMyyyy"), Locale.getDefault())
            .format(date)
    }.getOrDefault(raw)
}

private fun readBattery(context: Context, intent: Intent?): BatteryNow? {
    if (intent == null || !intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)) return null
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    if (level < 0 || scale <= 0) return null
    val percent = (level * 100f / scale).roundToInt().coerceIn(0, 100)
    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    val warning = context.resources.getInteger(
        com.android.internal.R.integer.config_lowBatteryWarningLevel,
    )
    return BatteryNow(percent, plugged, low = !plugged && percent <= warning)
}

private fun readUpdate(context: Context): UpdateNow {
    val resolver = context.contentResolver
    val latest = Settings.Global.getString(resolver, KEY_UPDATE_LATEST)
    val stamp = latest?.substringBefore('|')?.toLongOrNull() ?: 0L
    // After the update is installed the entry is still there, but no longer newer
    if (stamp > SystemProperties.getLong("ro.build.date.utc", Long.MAX_VALUE)) {
        val version = latest.orEmpty().substringAfter('|', "")
        return UpdateNow(
            available = listOf(version, shortDate(stamp * 1000)).filter { it.isNotBlank() }.joinToString(" · "),
        )
    }
    val checked = Settings.Global.getLong(resolver, KEY_UPDATE_CHECKED, 0L)
    val age = System.currentTimeMillis() - checked
    return UpdateNow(current = checked > 0L && age in 0..CHECK_VALID_MILLIS)
}

private fun readStorageLow(): Boolean {
    val stat = StatFs(Environment.getDataDirectory().path)
    val limit = minOf((stat.totalBytes * LOW_STORAGE_SHARE).toLong(), LOW_STORAGE_BYTES)
    return stat.availableBytes < limit
}

private fun readHotCharge(): String? {
    val file = File(Environment.getDataSystemDirectory(), CHARGING_HISTORY)
    if (!file.exists()) return null
    val root = JSONObject(String(AtomicFile(file).readFully(), Charsets.UTF_8))
    val last = root.optJSONArray("sessions")?.optJSONObject(0) ?: return null
    val hottest = last.optDouble("maxTempC", 0.0)
    val end = last.optLong("endTime", 0L)
    val now = System.currentTimeMillis()
    if (hottest < HOT_CHARGE_C || now - end !in 0..DateUtils.DAY_IN_MILLIS) return null
    val ago = DateUtils.getRelativeTimeSpanString(end, now, DateUtils.MINUTE_IN_MILLIS)
    return "${hottest.roundToInt()} °C · $ago"
}

/** One source that cannot be read must not take the others with it. */
private fun <T> quietly(what: String, fallback: T, read: () -> T): T =
    try {
        read()
    } catch (e: Exception) {
        Log.w(TAG, "No $what", e)
        fallback
    }

private fun readPhone(context: Context) = PhoneNow(
    update = quietly("update state", UpdateNow()) { readUpdate(context) },
    storageLow = quietly("storage state", false) { readStorageLow() },
    hotCharge = quietly("charging history", null) { readHotCharge() },
)

private fun batteryChanges(context: Context): Flow<Intent> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            trySend(intent)
        }
    }
    // The broadcast is sticky: the first one comes at once
    context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    awaitClose { context.unregisterReceiver(receiver) }
}.conflate()

private fun settingChanges(context: Context, uris: List<Uri>): Flow<Unit> = callbackFlow {
    val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            trySend(Unit)
        }
    }
    uris.forEach { context.contentResolver.registerContentObserver(it, false, observer) }
    trySend(Unit)
    awaitClose { context.contentResolver.unregisterContentObserver(observer) }
}.conflate()

/** The battery while the page is on screen; null before the first reading and without a battery. */
@Composable
internal fun rememberBatteryNow(): BatteryNow? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var battery by remember { mutableStateOf<BatteryNow?>(null) }
    LaunchedEffect(context, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            batteryChanges(context).collect { battery = readBattery(context, it) }
        }
    }
    return battery
}

/** Read again whenever the page comes back and when the updater has checked. */
@Composable
internal fun rememberPhoneNow(): PhoneNow? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var phone by remember { mutableStateOf<PhoneNow?>(null) }
    LaunchedEffect(context, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            settingChanges(
                context,
                listOf(
                    Settings.Global.getUriFor(KEY_UPDATE_LATEST),
                    Settings.Global.getUriFor(KEY_UPDATE_CHECKED),
                ),
            ).collect {
                phone = withContext(Dispatchers.IO) { readPhone(context) }
            }
        }
    }
    return phone
}

/** A number in Settings.System that another app may change at any time. */
@Composable
internal fun rememberSystemInt(key: String, fallback: Int): Int {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    fun read() = Settings.System.getInt(context.contentResolver, key, fallback)
    var value by remember(key) { mutableStateOf(read()) }
    LaunchedEffect(context, owner, key) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            settingChanges(context, listOf(Settings.System.getUriFor(key))).collect { value = read() }
        }
    }
    return value
}
