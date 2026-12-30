/*
 * Copyright (C) 2023 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.statusbar.notification.interruption

import android.app.ActivityManager
import android.app.Notification
import android.app.Notification.CATEGORY_ALARM
import android.app.Notification.CATEGORY_CALL
import android.app.Notification.CATEGORY_CAR_EMERGENCY
import android.app.Notification.CATEGORY_NAVIGATION
import android.app.Notification.CATEGORY_REMINDER
import android.app.Notification.CATEGORY_SERVICE
import android.app.Notification.CATEGORY_SYSTEM
import android.app.Notification.CATEGORY_TRANSPORT
import android.content.Context
import android.content.pm.ApplicationInfo
import android.database.ContentObserver
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import android.provider.Telephony.Sms
import android.telecom.TelecomManager
import android.text.TextUtils
import com.android.systemui.axdynamicbar.domain.AxDynamicBarSettings
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.statusbar.StatusBarState.KEYGUARD
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.interruption.VisualInterruptionType.PEEK
import com.android.systemui.util.settings.SystemSettings

class PeekZeroOneFilterSuppressor(
    private val filter: ZeroOneNotificationFilter,
) : VisualInterruptionFilter(
    types = setOf(PEEK),
    reason = "suppressed by ZeroOne notification filter"
) {
    override fun start() {
        filter.init()
    }

    override fun shouldSuppress(entry: NotificationEntry): Boolean {
        return filter.shouldSuppressPopup(entry.sbn)
    }
}

class PeekAxDynamicBarSuppressor(
    private val settings: AxDynamicBarSettings,
    private val statusBarStateController: StatusBarStateController,
) : VisualInterruptionFilter(
    types = setOf(PEEK),
    reason = "suppressed by AxDynamicBar"
) {
    override fun start() {
        // Ensure settings ContentObserver is registered regardless of CoreStartable startup order.
        settings.init()
    }

    override fun shouldSuppress(entry: NotificationEntry): Boolean {
        if (!settings.isNotificationEventsActive()) return false

        // Never suppress AOSP heads-up if NotificationIslandManager is not actively listening,
        // or while on keyguard where AxDynamicBarInteractor drops transient notification alerts.
        if (!settings.isNotificationListenerActive()) return false
        if (statusBarStateController.state == KEYGUARD) return false

        val sbn = entry.sbn
        // Never suppress AOSP heads-up for apps excluded from Dynamic Island.
        if (settings.isPackageExcluded(sbn.packageName)) return false

        val notification = sbn.notification
        val extras = notification.extras
        val isCallStyle =
            extras != null &&
                (extras.containsKey(Notification.EXTRA_ANSWER_INTENT) ||
                    extras.containsKey(Notification.EXTRA_DECLINE_INTENT) ||
                    extras.containsKey(Notification.EXTRA_HANG_UP_INTENT))
        val isCallCategory = notification.category == CATEGORY_CALL
        val hasFsi = notification.fullScreenIntent != null
        val notifFlags = notification.flags
        val isPersistentOrForeground =
            sbn.isOngoing ||
                (notifFlags and Notification.FLAG_FOREGROUND_SERVICE) != 0 ||
                (notifFlags and Notification.FLAG_NO_CLEAR) != 0

        if (isCallStyle || isCallCategory) {
            // Only let Dynamic Island replace the AOSP incoming-call HUN for CallStyle
            // notifications when the island call card is actually active; non-CallStyle
            // legacy call apps and disabled call islands keep the AOSP HUN.
            return isCallStyle && settings.isCallEventsActive()
        }

        // Never swallow full-screen alerts (e.g. alarms/emergencies), ongoing foreground alerts,
        // active media player updates, or transport/service/system categories that
        // NotificationIslandManager ignores.
        // Note: Do NOT exempt FLAG_GROUP_SUMMARY here — if the group summary is allowed to peek,
        // HeadsUpCoordinator transfers its heads-up to a child notification, overriding child
        // suppression and causing duplicate Dynamic Island + AOSP heads-up popups on grouped apps.
        if (hasFsi || isPersistentOrForeground) return false
        val category = notification.category
        if (category == CATEGORY_TRANSPORT ||
            category == CATEGORY_SERVICE ||
            category == CATEGORY_SYSTEM
        ) return false
        if (sbn.packageName == settings.activeMediaPackageProvider?.invoke()) return false

        return true
    }
}

class PeekHeadsUpStoplistSuppressor(
    private val context: Context,
    private val systemSettings: SystemSettings,
    @Main private val mainHandler: Handler,
) : VisualInterruptionFilter(types = setOf(PEEK), reason = "foreground app in heads-up stoplist") {
    private val stoplist = ArrayList<String>()
    private val activityManager = context.getSystemService(ActivityManager::class.java)

    override fun start() {
        val observer =
            object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    updateList()
                }
            }
        systemSettings.registerContentObserverForUserAsync(
            Settings.System.HEADS_UP_STOPLIST_VALUES,
            /* notifyForDescendants = */ false,
            observer,
            UserHandle.USER_ALL,
        )
        updateList()
    }

    private fun updateList() {
        splitAndAddToArrayList(
            stoplist,
            systemSettings.getString(Settings.System.HEADS_UP_STOPLIST_VALUES),
        )
    }

    override fun shouldSuppress(entry: NotificationEntry): Boolean {
        if (stoplist.isEmpty() || activityManager == null) {
            return false
        }
        if (isDialerApp(entry.sbn.packageName)) {
            return false
        }
        @Suppress("DEPRECATION")
        val topPackage = activityManager.getRunningTasks(1).firstOrNull()?.topActivity?.packageName
        return topPackage != null && stoplist.contains(topPackage)
    }
}

class PeekEdgeLightInGameSuppressor(
    private val context: Context,
    private val systemSettings: SystemSettings,
    @Main private val mainHandler: Handler,
) : VisualInterruptionFilter(types = setOf(PEEK), reason = REASON) {
    private val activityManager = context.getSystemService(ActivityManager::class.java)
    private val packageManager = context.packageManager
    private val categoryGameCache = HashMap<String, Boolean>()

    @Volatile private var enabled = false
    @Volatile private var gameList: Set<String> = emptySet()
    @Volatile private var deniedList: Set<String> = emptySet()

    override fun start() {
        val observer =
            object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    refresh()
                }
            }
        systemSettings.registerContentObserverForUserAsync(
            Settings.System.EDGE_LIGHT_IN_GAME,
            /* notifyForDescendants = */ false,
            observer,
            UserHandle.USER_ALL,
        )
        systemSettings.registerContentObserverForUserAsync(
            KEY_GAME_LIST,
            /* notifyForDescendants = */ false,
            observer,
            UserHandle.USER_ALL,
        )
        systemSettings.registerContentObserverForUserAsync(
            KEY_DENIED_LIST,
            /* notifyForDescendants = */ false,
            observer,
            UserHandle.USER_ALL,
        )
        refresh()
    }

    private fun refresh() {
        enabled =
            systemSettings.getIntForUser(
                Settings.System.EDGE_LIGHT_IN_GAME,
                0,
                UserHandle.USER_CURRENT,
            ) == 1
        gameList = parseGameList(systemSettings.getStringForUser(KEY_GAME_LIST, UserHandle.USER_CURRENT))
        deniedList = parseDeniedList(systemSettings.getStringForUser(KEY_DENIED_LIST, UserHandle.USER_CURRENT))
    }

    override fun shouldSuppress(entry: NotificationEntry): Boolean {
        if (!enabled || activityManager == null) {
            return false
        }
        val notification = entry.sbn.notification
        if (notification.fullScreenIntent != null) {
            return false
        }
        val category = notification.category
        if (
            category == CATEGORY_CALL ||
                category == CATEGORY_ALARM ||
                category == CATEGORY_CAR_EMERGENCY ||
                isDialerApp(entry.sbn.packageName)
        ) {
            return false
        }
        @Suppress("DEPRECATION")
        val topPackage = activityManager.getRunningTasks(1).firstOrNull()?.topActivity?.packageName
        if (topPackage.isNullOrEmpty() || topPackage == entry.sbn.packageName) {
            return false
        }
        return isGamePackage(topPackage)
    }

    private fun isGamePackage(pkg: String): Boolean {
        if (deniedList.contains(pkg)) return false
        if (gameList.contains(pkg)) return true
        return categoryGameCache.getOrPut(pkg) {
            try {
                packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_GAME
            } catch (_: Throwable) {
                false
            }
        }
    }

    companion object {
        const val REASON = "edge lighting in game"
        private const val KEY_GAME_LIST = "gamespace_game_list"
        private const val KEY_DENIED_LIST = "gamespace_denied_list"

        private fun parseGameList(raw: String?): Set<String> {
            if (raw.isNullOrEmpty()) return emptySet()
            val result = HashSet<String>()
            for (entry in raw.split(';')) {
                val eq = entry.indexOf('=')
                val pkg = (if (eq > 0) entry.substring(0, eq) else entry).trim()
                if (pkg.isNotEmpty()) result.add(pkg)
            }
            return result
        }

        private fun parseDeniedList(raw: String?): Set<String> {
            if (raw.isNullOrEmpty()) return emptySet()
            val result = HashSet<String>()
            for (entry in raw.split(';')) {
                val pkg = entry.trim()
                if (pkg.isNotEmpty()) result.add(pkg)
            }
            return result
        }
    }
}

class PeekHeadsUpBlacklistSuppressor(
    private val systemSettings: SystemSettings,
    @Main private val mainHandler: Handler,
) : VisualInterruptionFilter(types = setOf(PEEK), reason = "package blacklisted for heads-up") {
    private val blacklist = ArrayList<String>()

    override fun start() {
        val observer =
            object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    updateList()
                }
            }
        systemSettings.registerContentObserverForUserAsync(
            Settings.System.HEADS_UP_BLACKLIST_VALUES,
            /* notifyForDescendants = */ false,
            observer,
            UserHandle.USER_ALL,
        )
        updateList()
    }

    private fun updateList() {
        splitAndAddToArrayList(
            blacklist,
            systemSettings.getString(Settings.System.HEADS_UP_BLACKLIST_VALUES),
        )
    }

    override fun shouldSuppress(entry: NotificationEntry) =
        blacklist.contains(entry.sbn.packageName)
}

private fun isDialerApp(packageName: String) =
    packageName == "com.android.dialer" || packageName == "com.google.android.dialer"

private fun splitAndAddToArrayList(arrayList: ArrayList<String>, baseString: String?) {
    arrayList.clear()
    if (baseString != null) {
        for (item in TextUtils.split(baseString, "\\|")) {
            arrayList.add(item.trim())
        }
    }
}

class PeekLessBoringHeadsUpSuppressor(
    private val context: Context,
    private val systemSettings: SystemSettings,
    @Main private val mainHandler: Handler,
) : VisualInterruptionFilter(types = setOf(PEEK), reason = "boring notification") {
    private var lessBoringHeadsUp = false
    private val telecomManager = context.getSystemService(TelecomManager::class.java)

    override fun start() {
        val observer =
            object : ContentObserver(mainHandler) {
                override fun onChange(selfChange: Boolean) {
                    updateSetting()
                }
            }
        systemSettings.registerContentObserverForUserAsync(
            Settings.System.LESS_BORING_HEADS_UP,
            /* notifyForDescendants = */ true,
            observer,
            UserHandle.USER_CURRENT,
        )
        updateSetting()
    }

    private fun updateSetting() {
        lessBoringHeadsUp =
            systemSettings.getIntForUser(
                Settings.System.LESS_BORING_HEADS_UP,
                0,
                UserHandle.USER_CURRENT,
            ) == 1
    }

    override fun shouldSuppress(entry: NotificationEntry): Boolean {
        if (!lessBoringHeadsUp) {
            return false
        }
        return isBoringHeadsUp(entry)
    }

    private fun isBoringHeadsUp(entry: NotificationEntry): Boolean {
        val packageName = entry.sbn.packageName
        val category = entry.sbn.notification.category
        val isCategoryAllowed =
            category != null &&
                category in
                    setOf(CATEGORY_CALL, CATEGORY_ALARM, CATEGORY_REMINDER, CATEGORY_NAVIGATION)
        val isLessBoring =
            isCategoryAllowed ||
                entry.channel?.isImportantConversation == true ||
                packageName == telecomManager?.defaultDialerPackage ||
                packageName == Sms.getDefaultSmsPackage(context)
        return !isLessBoring
    }
}
