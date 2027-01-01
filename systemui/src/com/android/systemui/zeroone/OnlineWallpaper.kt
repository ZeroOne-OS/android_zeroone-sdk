/*
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.zeroone

import android.app.WallpaperManager
import android.content.Context
import android.database.ContentObserver
import android.graphics.BitmapFactory
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.Display
import android.view.DisplayInfo
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.keyguard.WakefulnessLifecycle
import com.android.systemui.settings.UserTracker
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlin.concurrent.thread
import kotlin.math.max
import kotlin.math.min

private const val TAG = "OnlineWallpaper"

/**
 * A new picture from the internet on the lock screen.
 *
 * It changes when the screen goes off, if the last change is long enough ago, so nothing wakes the
 * phone up for it. The next picture is fetched right after the change and waits in the cache. Only
 * the lock screen: a new wallpaper on the home screen would give the whole system new colors, and
 * open apps would start over.
 */
@SysUISingleton
class OnlineWallpaper
@Inject
constructor(
    private val context: Context,
    private val wakefulnessLifecycle: WakefulnessLifecycle,
    private val userTracker: UserTracker,
) : CoreStartable {
    private class Config(
        val source: Int,
        val links: List<String>,
        val interval: Long,
        val unmeteredOnly: Boolean,
    )

    private val resolver = context.contentResolver
    private val next by lazy { File(context.cacheDir, "online_wallpaper") }
    private val wakeLock by lazy {
        context
            .getSystemService(PowerManager::class.java)!!
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SystemUI:OnlineWallpaper")
            .apply { setReferenceCounted(false) }
    }

    /** Null while this is off. */
    private var config: Config? = null
    private var lastChange = 0L
    @Volatile private var working = false

    private val wakefulnessObserver =
        object : WakefulnessLifecycle.Observer {
            override fun onFinishedGoingToSleep() {
                val now = SystemClock.elapsedRealtime()
                val interval = config?.interval ?: return
                if (lastChange == 0L || now - lastChange >= interval) change()
            }
        }

    override fun start() {
        val handler = Handler(Looper.getMainLooper())
        val observer =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) {
                    val wasOn = config != null
                    readConfig()
                    if (!wasOn) change()
                }
            }
        for (key in
            arrayOf(
                Settings.System.ONLINE_WALLPAPER_ENABLED,
                Settings.System.ONLINE_WALLPAPER_SOURCE,
                Settings.System.ONLINE_WALLPAPER_LINKS,
                Settings.System.ONLINE_WALLPAPER_INTERVAL,
                Settings.System.ONLINE_WALLPAPER_UNMETERED_ONLY,
            )) {
            resolver.registerContentObserver(
                Settings.System.getUriFor(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        }
        resolver.registerContentObserver(
            Settings.System.getUriFor(Settings.System.ONLINE_WALLPAPER_NOW),
            false,
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = change()
            },
            UserHandle.USER_ALL,
        )
        readConfig()
    }

    private fun readConfig() {
        fun int(key: String, default: Int) =
            Settings.System.getIntForUser(resolver, key, default, UserHandle.USER_CURRENT)
        val before = config
        if (int(Settings.System.ONLINE_WALLPAPER_ENABLED, 0) == 0) {
            if (before != null) {
                config = null
                wakefulnessLifecycle.removeObserver(wakefulnessObserver)
                thread(name = TAG) { next.delete() }
            }
            return
        }
        val now =
            Config(
                source = int(Settings.System.ONLINE_WALLPAPER_SOURCE, SOURCE_PICSUM),
                links =
                    Settings.System.getStringForUser(
                            resolver,
                            Settings.System.ONLINE_WALLPAPER_LINKS,
                            UserHandle.USER_CURRENT,
                        )
                        .orEmpty()
                        .split('\n', ' ')
                        .map { it.trim() }
                        .filter { it.startsWith("https://") },
                interval = int(Settings.System.ONLINE_WALLPAPER_INTERVAL, 0).coerceAtLeast(0) * 60_000L,
                unmeteredOnly = int(Settings.System.ONLINE_WALLPAPER_UNMETERED_ONLY, 1) != 0,
            )
        config = now
        if (before == null) {
            wakefulnessLifecycle.addObserver(wakefulnessObserver)
        } else if (before.source != now.source || before.links != now.links) {
            // The picture that waits is from the old source
            thread(name = TAG) { next.delete() }
        }
    }

    private fun change() {
        val config = config ?: return
        if (working) return
        working = true
        wakeLock.acquire(MAX_WORK_MS)
        val user = userTracker.userContext
        // A thread of its own: a slow site must not hold up the background work of SystemUI
        thread(name = TAG) {
            try {
                if (next.exists() || fetch(config)) {
                    val wallpapers = user.getSystemService(WallpaperManager::class.java)
                    next.inputStream().use {
                        wallpapers.setStream(it, null, false, WallpaperManager.FLAG_LOCK)
                    }
                    lastChange = SystemClock.elapsedRealtime()
                    next.delete()
                    fetch(config)
                }
            } catch (e: Exception) {
                Log.w(TAG, "No new wallpaper", e)
                next.delete()
            } finally {
                working = false
                wakeLock.release()
            }
        }
    }

    /** Puts the next picture into the cache. False when there is none. */
    private fun fetch(config: Config): Boolean {
        if (!mayUseNetwork(config.unmeteredOnly)) return false
        val link =
            when (config.source) {
                SOURCE_LINKS -> config.links.randomOrNull() ?: return false
                else -> {
                    val info = DisplayInfo()
                    context
                        .getSystemService(DisplayManager::class.java)!!
                        .getDisplay(Display.DEFAULT_DISPLAY)
                        .getDisplayInfo(info)
                    val width = min(info.logicalWidth, info.logicalHeight)
                    val height = max(info.logicalWidth, info.logicalHeight)
                    "https://picsum.photos/$width/$height"
                }
            }
        val part = File(next.path + ".part")
        try {
            val connection = URL(link).openConnection() as HttpURLConnection
            try {
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    Log.w(TAG, "Answer ${connection.responseCode}")
                    return false
                }
                connection.inputStream.use { copy(it, part) }
            } finally {
                connection.disconnect()
            }
            val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(part.path, size)
            if (size.outWidth < MIN_SIZE || size.outHeight < MIN_SIZE) {
                Log.w(TAG, "Not a picture, or a tiny one")
                return false
            }
            return part.renameTo(next)
        } catch (e: IOException) {
            Log.w(TAG, "Cannot fetch a picture: $e")
            return false
        } finally {
            part.delete()
        }
    }

    private fun copy(from: InputStream, to: File) {
        to.outputStream().use { out ->
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val count = from.read(buffer)
                if (count < 0) break
                total += count
                if (total > MAX_BYTES) throw IOException("too big")
                out.write(buffer, 0, count)
            }
        }
    }

    private fun mayUseNetwork(unmeteredOnly: Boolean): Boolean {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)!!
        val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork) ?: return false
        return network.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            (!unmeteredOnly ||
                network.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
    }

    private companion object {
        /** Free photos from picsum.photos, a different one each time. */
        const val SOURCE_PICSUM = 0
        const val SOURCE_LINKS = 1
        const val TIMEOUT_MS = 15_000
        const val MAX_WORK_MS = 90_000L
        const val MAX_BYTES = 20L * 1024 * 1024
        const val MIN_SIZE = 200
    }
}
