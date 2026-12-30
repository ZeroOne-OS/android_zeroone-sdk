/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.aboutphone

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.SELinux
import android.os.StatFs
import android.os.SystemProperties
import android.os.UserManager
import android.provider.Settings
import android.system.Os
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import android.text.format.Formatter
import android.util.Log
import android.view.WindowManager
import com.android.settings.R
import com.android.settings.Utils
import com.android.settingslib.DeviceInfoUtils
import java.text.SimpleDateFormat
import java.util.Locale
import org.zeroone.settings.shortDate

private const val TAG = "AboutDeviceFacts"

/** What the phone is and what runs on it. Empty text: not known, and not shown. */
internal data class AboutDeviceFacts(
    val name: String,
    val canRename: Boolean,
    val zeroOne: String,
    val release: String,
    val buildDate: String,
    val maintainer: String,
    val android: String,
    val patch: String,
    val vendorPatch: String,
    val build: String,
    val kernel: String,
    val selinux: String,
    val processor: String,
    val memory: String,
    val storage: String,
    val display: String,
    val battery: String,
    val model: String,
) {
    /** For a bug report: nothing that tells whose phone it is, not even its name. */
    fun report(): String = listOf(
        "Device" to model,
        "ZeroOne OS" to listOf(zeroOne, release, buildDate).filter { it.isNotBlank() }.joinToString(" · "),
        "Maintainer" to maintainer,
        "Android" to android,
        "Security patch" to patch,
        "Vendor patch" to vendorPatch,
        "Kernel" to kernel,
        "Build" to build,
        "SELinux" to selinux,
        "Processor" to processor,
        "Memory" to memory,
        "Storage" to storage,
        "Display" to display,
        "Battery" to battery,
    ).filter { it.second.isNotBlank() }.joinToString("\n") { "${it.first}: ${it.second}" }
}

private fun property(name: String) = SystemProperties.get(name, "").trim()

/** One fact that cannot be read must not take the page with it. */
private fun fact(name: String, read: () -> String?): String =
    try {
        read().orEmpty()
    } catch (e: Exception) {
        Log.w(TAG, "No $name", e)
        ""
    }

private fun patchDate(raw: String): String {
    if (raw.isBlank()) return ""
    val date = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(raw) }.getOrNull() ?: return raw
    return shortDate(date.time)
}

private fun processor(): String {
    val model = Build.SOC_MODEL.takeIf { it != Build.UNKNOWN && it.isNotBlank() } ?: return Build.HARDWARE
    val maker = Build.SOC_MANUFACTURER.takeIf { it != Build.UNKNOWN && it.isNotBlank() }
    return if (maker == null || model.contains(maker, ignoreCase = true)) model else "$maker $model"
}

private fun display(context: Context): String {
    val bounds = context.getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds
    val size = if (bounds != null && !bounds.isEmpty) {
        "${bounds.width()} × ${bounds.height()}"
    } else {
        SpecUtils.getScreenRes(context).replace(" x ", " × ")
    }
    val rate = context.display?.supportedModes?.maxOfOrNull { it.refreshRate }?.toInt() ?: 0
    return if (rate > 0) "$size, $rate Hz" else size
}

private fun storage(context: Context): String {
    val stat = StatFs(Environment.getDataDirectory().path)
    val used = Formatter.formatShortFileSize(context, stat.totalBytes - stat.availableBytes)
    return "$used / ${SpecUtils.getTotalInternalMemorySize()} GB"
}

private fun selinux(context: Context): String = context.getString(
    when {
        !SELinux.isSELinuxEnabled() -> R.string.selinux_status_disabled
        !SELinux.isSELinuxEnforced() -> R.string.selinux_status_permissive
        else -> R.string.selinux_status_enforcing
    },
)

/** Reads files and asks services: not for the main thread. */
internal fun readAboutDeviceFacts(context: Context): AboutDeviceFacts {
    val built = SystemProperties.getLong("ro.build.date.utc", 0L)
    val release = property("ro.zeroone.releasetype")
    return AboutDeviceFacts(
        name = Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            ?.takeIf { it.isNotBlank() } ?: Build.MODEL,
        canRename = context.resources.getBoolean(R.bool.config_show_device_name),
        zeroOne = property("ro.zeroone.version").ifEmpty { Build.VERSION.RELEASE },
        release = if (release.equals("official", ignoreCase = true)) {
            context.getString(R.string.about_bento_official_badge)
        } else {
            release.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
        },
        buildDate = if (built > 0L) shortDate(built * 1000) else "",
        maintainer = context.getString(R.string.zeroone_maintainer).trim()
            .ifEmpty { property("ro.zeroone.maintainer") },
        android = Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY,
        patch = patchDate(Build.VERSION.SECURITY_PATCH.orEmpty()),
        vendorPatch = patchDate(property("ro.vendor.build.security_patch")),
        build = Build.DISPLAY,
        kernel = fact("kernel") { Os.uname().release },
        selinux = fact("SELinux state") { selinux(context) },
        processor = fact("processor") { processor() },
        memory = fact("memory") {
            context.getString(R.string.about_bento_ram_value, SpecUtils.getTotalRAM())
        },
        storage = fact("storage") { storage(context) },
        display = fact("display") { display(context) },
        battery = fact("battery") {
            SpecUtils.getBatteryCapacity(context).takeIf { it > 0 }
                ?.let { context.getString(R.string.about_bento_battery_value, it) }
        },
        model = "${Build.MODEL}, ${Build.DEVICE}",
    )
}

/** What belongs to the owner. Read only once they ask to see it. */
internal data class AboutDeviceSecrets(val number: String, val sim: String, val imei: String)

/** Whether there is anything to show: no radio, no numbers. The IMEI is only for the admin. */
internal fun hasRadio(context: Context): Boolean = !Utils.isWifiOnly(context)

internal fun isAdmin(context: Context): Boolean =
    context.getSystemService(UserManager::class.java)?.isAdminUser == true

internal fun readAboutDeviceSecrets(context: Context): AboutDeviceSecrets {
    val none = context.getString(R.string.device_info_not_available)
    val telephony = context.getSystemService(TelephonyManager::class.java)
    val sims = runCatching {
        context.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList
    }.getOrNull().orEmpty()
    fun lines(what: String, values: () -> List<String?>) =
        fact(what) { values().filterNot { it.isNullOrBlank() }.distinct().joinToString("\n") }.ifEmpty { none }
    return AboutDeviceSecrets(
        number = lines("phone number") { sims.map { DeviceInfoUtils.getBidiFormattedPhoneNumber(context, it) } },
        sim = lines("SIM") { sims.map { it.carrierName?.toString() } },
        imei = if (isAdmin(context)) {
            lines("IMEI") { (0 until (telephony?.activeModemCount ?: 0)).map { telephony?.getImei(it) } }
        } else {
            none
        },
    )
}
