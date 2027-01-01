/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.zeroone

import android.animation.ValueAnimator
import android.app.Notification
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.SweepGradient
import android.hardware.display.DisplayManager
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.view.Display
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import com.android.systemui.statusbar.notification.collection.NotificationEntry
import com.android.systemui.statusbar.notification.collection.notifcollection.CommonNotifCollection
import com.android.systemui.statusbar.notification.collection.notifcollection.NotifCollectionListener
import com.android.systemui.util.MediaSessionManagerHelper
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * A ring around the camera for how far a download is, or else the song.
 *
 * It costs nothing while it is off or the screen is. The window is only as large as the ring, and
 * the one for a song is drawn again only when it has moved by a visible bit.
 */
@SysUISingleton
class CameraProgressRing
@Inject
constructor(
    private val context: Context,
    private val notifications: CommonNotifCollection,
) : CoreStartable {
    private val handler = Handler(Looper.getMainLooper())
    private val displayManager by lazy { context.getSystemService(DisplayManager::class.java)!! }
    private val windowManager by lazy { context.getSystemService(WindowManager::class.java)!! }

    private var ofDownloads = false
    private var ofMusic = false
    private var thickness = 3
    private var colors = COLORS_SYSTEM
    private var ownColor = Color.WHITE
    private var track = 20
    private var clockwise = true
    private var flash = true
    private var tuning = RingTuning()
    private var batteryRing = 0

    private var screenOn = true
    private var listensToNotifications = false
    private var listensToMusic = false
    private var media: MediaSessionManagerHelper? = null

    private class Download(val share: Float, val color: Int)

    /** By the key of the notification, in the order in which they came. */
    private val downloads = LinkedHashMap<String, Download>()
    private var view: RingView? = null
    private var placement: RingPlacement? = null

    override fun start() {
        val observer =
            object : ContentObserver(handler) {
                override fun onChange(selfChange: Boolean) = readSettings()
            }
        for (key in KEYS) {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        }
        val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
        filter.addAction(Intent.ACTION_SCREEN_OFF)
        filter.addAction(Intent.ACTION_USER_SWITCHED)
        context.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    when (intent.action) {
                        Intent.ACTION_USER_SWITCHED -> readSettings()
                        else -> {
                            screenOn = intent.action == Intent.ACTION_SCREEN_ON
                            update()
                        }
                    }
                }
            },
            filter,
            null,
            handler,
            Context.RECEIVER_NOT_EXPORTED,
        )
        screenOn = context.getSystemService(PowerManager::class.java)!!.isInteractive
        readSettings()
    }

    private fun read(key: String, default: Int): Int =
        Settings.System.getIntForUser(
            context.contentResolver,
            key,
            default,
            UserHandle.USER_CURRENT,
        )

    private fun readSettings() {
        ofDownloads = read(Settings.System.CAMERA_RING_DOWNLOADS, 0) != 0
        ofMusic = read(Settings.System.CAMERA_RING_MUSIC, 0) != 0
        thickness = read(Settings.System.CAMERA_RING_THICKNESS, 3).coerceIn(1, 6)
        colors = read(Settings.System.CAMERA_RING_COLORS, COLORS_SYSTEM)
        ownColor = read(Settings.System.CAMERA_RING_OWN_COLOR, Color.WHITE)
        track = read(Settings.System.CAMERA_RING_TRACK, 20).coerceIn(0, 60)
        clockwise = read(Settings.System.CAMERA_RING_CLOCKWISE, 1) != 0
        flash = read(Settings.System.CAMERA_RING_FLASH, 1) != 0
        // It is the same hole, so what fits the ring of the battery fits this one
        tuning =
            RingTuning(
                read(Settings.System.ZEROONE_BATTERY_RING_SIZE, 0).coerceIn(-20, 40),
                read(Settings.System.ZEROONE_BATTERY_RING_X, 0).coerceIn(-30, 30),
                read(Settings.System.ZEROONE_BATTERY_RING_Y, 0).coerceIn(-30, 30),
            )
        batteryRing =
            if (read(Settings.System.ZEROONE_BATTERY_BAR_MODE, 0) == BATTERY_MODE_RING) {
                read(Settings.System.ZEROONE_BATTERY_BAR_THICKNESS, 2).coerceIn(1, 5)
            } else {
                0
            }
        listen()
        removeWindow()
        update()
    }

    private fun listen() {
        if (ofDownloads != listensToNotifications) {
            listensToNotifications = ofDownloads
            if (ofDownloads) {
                notifications.addCollectionListener(notificationListener)
                notifications.allNotifs.forEach { onNotification(it) }
            } else {
                notifications.removeCollectionListener(notificationListener)
                downloads.clear()
            }
        }
        if (ofMusic != listensToMusic) {
            listensToMusic = ofMusic
            if (ofMusic) {
                media =
                    MediaSessionManagerHelper.getInstance(context).also {
                        it.addMediaMetadataListener(mediaListener)
                    }
            } else {
                media?.removeMediaMetadataListener(mediaListener)
                media = null
            }
        }
    }

    private val mediaListener =
        object : MediaSessionManagerHelper.MediaMetadataListener {
            override fun onMediaMetadataChanged() = update()

            override fun onPlaybackStateChanged() = update()
        }

    private val notificationListener =
        object : NotifCollectionListener {
            override fun onEntryAdded(entry: NotificationEntry) = onNotification(entry)

            override fun onEntryUpdated(entry: NotificationEntry) = onNotification(entry)

            override fun onEntryRemoved(entry: NotificationEntry, reason: Int) {
                // Many apps take the notification away when the download is done. If that is long
                // before the end, it was cancelled.
                val last = downloads[entry.key] ?: return
                onDownload(entry.key, null, done = last.share >= ALMOST_DONE)
            }
        }

    private fun onNotification(entry: NotificationEntry) {
        val notification = entry.sbn.notification
        val extras = notification.extras
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val shows =
            max > 0 &&
                !extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false) &&
                notification.category != Notification.CATEGORY_TRANSPORT
        if (!shows && entry.key !in downloads) return
        val share = extras.getInt(Notification.EXTRA_PROGRESS, 0).toFloat() / max.coerceAtLeast(1)
        onDownload(
            entry.key,
            if (shows && share < 1f) Download(share.coerceIn(0f, 1f), notification.color) else null,
            done = !shows || share >= 1f,
        )
    }

    private fun onDownload(key: String, now: Download?, done: Boolean) {
        val before = downloads[key]
        if (now == null) {
            if (before == null) return
            downloads.remove(key)
            if (done && downloads.isEmpty() && flash && screenOn) {
                finish(before)
                return
            }
        } else {
            if (before != null && before.share == now.share) return
            downloads[key] = now
        }
        update()
    }

    private fun finish(last: Download) {
        showWindow()?.finish(colorsOf(last.color)) { update() }
    }

    private val tick = Runnable { update() }

    /** Shows what is going on now: a download before a song. */
    private fun update() {
        handler.removeCallbacks(tick)
        if (!screenOn || !(ofDownloads || ofMusic)) {
            removeWindow()
            return
        }
        if (view?.finishing == true) return
        val download = downloads.values.takeIf { it.isNotEmpty() }
        if (download != null) {
            val share = download.sumOf { it.share.toDouble() }.toFloat() / download.size
            showWindow()?.show(share, colorsOf(download.last().color))
            return
        }
        val song = songShare()
        if (song == null) {
            removeWindow()
            return
        }
        showWindow()?.show(song.first, colorsOf(0))
        handler.postDelayed(tick, song.second)
    }

    /** How much of the song is over, and after which time that is worth another look. */
    private fun songShare(): Pair<Float, Long>? {
        val helper = media ?: return null
        val state = helper.playbackState.value ?: return null
        if (state.state != PlaybackState.STATE_PLAYING) return null
        val length =
            helper.mediaMetadata.value?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        // A live stream has no end
        if (length <= 0L) return null
        val since = SystemClock.elapsedRealtime() - state.lastPositionUpdateTime
        val position = state.position + (since * state.playbackSpeed).toLong()
        return Pair((position.toFloat() / length).coerceIn(0f, 1f), (length / STEPS).coerceIn(500, 5000))
    }

    private fun colorsOf(ofApp: Int): IntArray =
        when (colors) {
            COLORS_RAINBOW -> RAINBOW
            COLORS_OWN -> intArrayOf(ownColor or Color.BLACK)
            COLORS_APP ->
                if (ofApp != 0) intArrayOf(ofApp or Color.BLACK) else intArrayOf(systemColor())
            else -> intArrayOf(systemColor())
        }

    private fun systemColor() = context.getColor(android.R.color.system_accent1_300)

    private fun showWindow(): RingView? {
        view?.let {
            return it
        }
        val outside = if (batteryRing > 0) batteryRing + 1 else 0
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return null
        val place = placeCameraRing(display, thickness, tuning, outside) ?: return null
        val params = passiveOverlayParams("ZeroOneProgressRing", place.size, place.size)
        params.flags = params.flags or WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        params.x = place.left
        params.y = place.top
        val ring = RingView(context, place, track, clockwise)
        return runCatching {
                windowManager.addView(ring, params)
                displayManager.registerDisplayListener(
                    displayListener,
                    handler,
                    DisplayManager.EVENT_TYPE_DISPLAY_CHANGED,
                )
                placement = place
                view = ring
                ring
            }
            .getOrNull()
    }

    private fun removeWindow() {
        val ring = view ?: return
        view = null
        placement = null
        displayManager.unregisterDisplayListener(displayListener)
        ring.stop()
        runCatching { windowManager.removeViewImmediate(ring) }
    }

    /** The camera moves within the coordinates of the display when the screen turns. */
    private val displayListener =
        object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit

            override fun onDisplayRemoved(displayId: Int) = Unit

            override fun onDisplayChanged(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY || view == null) return
                val display = displayManager.getDisplay(displayId) ?: return
                val outside = if (batteryRing > 0) batteryRing + 1 else 0
                // It also tells of each change of the refresh rate
                if (placeCameraRing(display, thickness, tuning, outside) != placement) {
                    removeWindow()
                    update()
                }
            }
        }

    private class RingView(
        context: Context,
        place: RingPlacement,
        trackPercent: Int,
        private val clockwise: Boolean,
    ) : View(context) {
        private val ring = place.ring
        private val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeWidth = place.stroke
            }
        private val trackPaint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = place.stroke
                color = Color.argb((trackPercent * 2.55f).roundToInt(), 255, 255, 255)
            }
        private val hasTrack = trackPercent > 0
        private val circumference = 2 * Math.PI.toFloat() * ring.radius
        private var colors = IntArray(0)
        private var share = 0f
        private var target = -1f
        private var animator: ValueAnimator? = null
        var finishing = false
            private set

        fun show(newShare: Float, newColors: IntArray) {
            setColors(newColors)
            // Less than half a pixel cannot be seen
            if (target >= 0f && abs(newShare - target) * circumference < 0.5f) return
            val from = if (target < 0f) 0f else share
            target = newShare
            animateTo(from, newShare, 350L) { share = it }
        }

        /** Closes the ring and lets it fade away. */
        fun finish(newColors: IntArray, then: () -> Unit) {
            setColors(newColors)
            finishing = true
            val from = share
            animateTo(0f, 1f, 900L) {
                share = from + (1f - from) * (it * 3f).coerceAtMost(1f)
                alpha = 1f - ((it - 0.5f) * 2f).coerceAtLeast(0f)
                if (it >= 1f && finishing) {
                    finishing = false
                    alpha = 1f
                    target = -1f
                    share = 0f
                    post { then() }
                }
            }
        }

        private fun animateTo(from: Float, to: Float, time: Long, step: (Float) -> Unit) {
            animator?.cancel()
            animator =
                ValueAnimator.ofFloat(from, to).apply {
                    duration = time
                    interpolator = DecelerateInterpolator()
                    addUpdateListener {
                        step(it.animatedValue as Float)
                        invalidate()
                    }
                    start()
                }
        }

        fun stop() {
            finishing = false
            animator?.cancel()
            animator = null
        }

        private fun setColors(new: IntArray) {
            if (new.contentEquals(colors)) return
            colors = new
            if (new.size == 1) {
                paint.shader = null
                paint.color = new[0]
            } else {
                paint.color = Color.WHITE
                paint.shader = SweepGradient(ring.cx, ring.cy, new, null)
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val (cx, cy, r) = ring
            if (hasTrack) canvas.drawCircle(cx, cy, r, trackPaint)
            if (share <= 0f) return
            val sweep = 360f * share * if (clockwise) 1f else -1f
            canvas.drawArc(cx - r, cy - r, cx + r, cy + r, -90f, sweep, false, paint)
        }
    }

    private companion object {
        const val COLORS_SYSTEM = 0
        const val COLORS_APP = 1
        const val COLORS_RAINBOW = 2
        const val COLORS_OWN = 3
        const val ALMOST_DONE = 0.9f

        /** A ring of about 60 px across has that many steps that can be told apart. */
        const val STEPS = 240L

        val RAINBOW =
            intArrayOf(
                0xFF5AC8FA.toInt(),
                0xFF7D7AFF.toInt(),
                0xFFFF6FB5.toInt(),
                0xFFFFB340.toInt(),
                0xFF6EE7A0.toInt(),
                0xFF5AC8FA.toInt(),
            )
        val KEYS =
            listOf(
                Settings.System.CAMERA_RING_DOWNLOADS,
                Settings.System.CAMERA_RING_MUSIC,
                Settings.System.CAMERA_RING_THICKNESS,
                Settings.System.CAMERA_RING_COLORS,
                Settings.System.CAMERA_RING_OWN_COLOR,
                Settings.System.CAMERA_RING_TRACK,
                Settings.System.CAMERA_RING_CLOCKWISE,
                Settings.System.CAMERA_RING_FLASH,
                Settings.System.ZEROONE_BATTERY_BAR_MODE,
                Settings.System.ZEROONE_BATTERY_BAR_THICKNESS,
                Settings.System.ZEROONE_BATTERY_RING_SIZE,
                Settings.System.ZEROONE_BATTERY_RING_X,
                Settings.System.ZEROONE_BATTERY_RING_Y,
            )
    }
}
