/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.zeroone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.UserHandle
import android.provider.Settings
import android.view.Choreographer
import android.view.Display
import android.view.Surface
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import com.android.systemui.CoreStartable
import com.android.systemui.dagger.SysUISingleton
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min

/**
 * Native Vehicle Motion Cues overlay for ZeroOne OS.
 *
 * Draws subtle, high-contrast dots along the left and right edges of the display that respond in
 * real time to vehicle acceleration, braking, and turns (using linear acceleration + gyroscope).
 * The peripheral motion matches the physical forces felt by the inner ear to reduce motion
 * sickness while reading in a moving vehicle.
 *
 * Completely detaches its window, sensor listener, and Choreographer callback when turned off or
 * while the screen is off, keeping idle overhead at zero.
 */
@SysUISingleton
class MotionCuesController @Inject constructor(
    private val context: Context,
) : CoreStartable {

    private val handler = Handler(Looper.getMainLooper())
    private val wm by lazy { context.getSystemService(WindowManager::class.java) }
    private val sensorManager by lazy { context.getSystemService(SensorManager::class.java) }
    private val displayManager by lazy { context.getSystemService(DisplayManager::class.java) }

    private var enabled = false
    private var densityLevel = 1      // 0 = 3/side, 1 = 5/side, 2 = 7/side
    private var dotSizeDp = 6         // 4..10 dp
    private var opacityPct = 80       // 30..100 %
    private var sensitivity = 1       // 0 = low, 1 = balanced, 2 = high
    private var colorMode = 0         // 0 = adaptive contrast, 1 = Monet accent
    private var autoHide = true

    private var screenInteractive = true
    private var overlayView: MotionCuesOverlayView? = null
    private var sensorsActive = false

    // High-pass fallback gravity vector if TYPE_LINEAR_ACCELERATION is unavailable
    private val gravity = FloatArray(3)
    private var hasGravity = false

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val view = overlayView ?: return
            when (event.sensor.type) {
                Sensor.TYPE_LINEAR_ACCELERATION -> {
                    view.onLinearAccel(event.values[0], event.values[1], event.values[2])
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    if (!hasGravity) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        hasGravity = true
                    } else {
                        val a = 0.85f
                        gravity[0] = a * gravity[0] + (1f - a) * event.values[0]
                        gravity[1] = a * gravity[1] + (1f - a) * event.values[1]
                        gravity[2] = a * gravity[2] + (1f - a) * event.values[2]
                    }
                    view.onLinearAccel(
                        event.values[0] - gravity[0],
                        event.values[1] - gravity[1],
                        event.values[2] - gravity[2],
                    )
                }
                Sensor.TYPE_GYROSCOPE -> {
                    view.onGyro(event.values[0], event.values[1], event.values[2])
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            if (displayId == Display.DEFAULT_DISPLAY) {
                overlayView?.updateRotation(currentRotation())
            }
        }
    }

    override fun start() {
        val pm = context.getSystemService(PowerManager::class.java)
        screenInteractive = pm?.isInteractive != false
        reloadSettings()
        registerObservers()
        registerReceivers()
        syncOverlay(preview = false)
    }

    private fun registerObservers() {
        val cr = context.contentResolver
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                reloadSettings()
                // Show a brief live preview whenever the user toggles or adjusts any option
                syncOverlay(preview = true)
            }
        }
        ALL_KEYS.forEach { key ->
            cr.registerContentObserver(Settings.System.getUriFor(key), false, observer, UserHandle.USER_ALL)
        }
    }

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_CONFIGURATION_CHANGED)
        }
        context.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    when (intent?.action) {
                        Intent.ACTION_SCREEN_OFF -> {
                            screenInteractive = false
                            syncOverlay(preview = false)
                        }
                        Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                            screenInteractive = true
                            syncOverlay(preview = false)
                        }
                        Intent.ACTION_CONFIGURATION_CHANGED -> {
                            overlayView?.refreshThemeColors()
                            overlayView?.updateRotation(currentRotation())
                        }
                    }
                }
            },
            filter,
            Context.RECEIVER_EXPORTED,
        )
    }

    private fun reloadSettings() {
        val cr = context.contentResolver
        enabled = Settings.System.getIntForUser(cr, KEY_ENABLED, 0, UserHandle.USER_CURRENT) == 1
        densityLevel = Settings.System.getIntForUser(cr, KEY_DENSITY, 1, UserHandle.USER_CURRENT).coerceIn(0, 2)
        dotSizeDp = Settings.System.getIntForUser(cr, KEY_SIZE, 6, UserHandle.USER_CURRENT).coerceIn(4, 10)
        opacityPct = Settings.System.getIntForUser(cr, KEY_OPACITY, 80, UserHandle.USER_CURRENT).coerceIn(30, 100)
        sensitivity = Settings.System.getIntForUser(cr, KEY_SENSITIVITY, 1, UserHandle.USER_CURRENT).coerceIn(0, 2)
        colorMode = Settings.System.getIntForUser(cr, KEY_COLOR, 0, UserHandle.USER_CURRENT).coerceIn(0, 1)
        autoHide = Settings.System.getIntForUser(cr, KEY_AUTO_HIDE, 1, UserHandle.USER_CURRENT) == 1
    }

    private fun syncOverlay(preview: Boolean) {
        val manager = wm ?: return
        val shouldRun = enabled && screenInteractive
        if (!shouldRun) {
            stopSensors()
            overlayView?.let { view ->
                view.stopLoop()
                displayManager?.unregisterDisplayListener(displayListener)
                runCatching { manager.removeViewImmediate(view) }
            }
            overlayView = null
            return
        }

        val view = overlayView ?: MotionCuesOverlayView(context).also { newView ->
            val lp = passiveOverlayParams(
                "ZeroOneMotionCues",
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
            )
            val added = runCatching { manager.addView(newView, lp) }.isSuccess
            if (!added) return
            overlayView = newView
            displayManager?.registerDisplayListener(
                displayListener,
                handler,
                DisplayManager.EVENT_TYPE_DISPLAY_CHANGED,
            )
        }

        view.applyConfig(
            dotsPerSide = when (densityLevel) {
                0 -> 3
                2 -> 7
                else -> 5
            },
            dotSizeDp = dotSizeDp,
            opacity = opacityPct / 100f,
            sensitivityScale = when (sensitivity) {
                0 -> 0.65f
                2 -> 1.45f
                else -> 1.0f
            },
            useAccent = colorMode == 1,
            autoHide = autoHide,
            rotation = currentRotation(),
            triggerPreview = preview,
        )
        startSensors()
        view.startLoop()
    }

    private fun startSensors() {
        if (sensorsActive) return
        val sm = sensorManager ?: return
        hasGravity = false
        val linear = sm.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val accel = linear ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        if (accel != null) {
            sm.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_GAME, handler)
        }
        if (gyro != null) {
            sm.registerListener(sensorListener, gyro, SensorManager.SENSOR_DELAY_GAME, handler)
        }
        sensorsActive = accel != null || gyro != null
    }

    private fun stopSensors() {
        if (!sensorsActive) return
        runCatching { sensorManager?.unregisterListener(sensorListener) }
        sensorsActive = false
        hasGravity = false
    }

    private fun currentRotation(): Int =
        displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0

    companion object {
        const val KEY_ENABLED = "zeroone_motion_cues_enabled"
        const val KEY_DENSITY = "zeroone_motion_cues_density"
        const val KEY_SIZE = "zeroone_motion_cues_size"
        const val KEY_OPACITY = "zeroone_motion_cues_opacity"
        const val KEY_SENSITIVITY = "zeroone_motion_cues_sensitivity"
        const val KEY_COLOR = "zeroone_motion_cues_color"
        const val KEY_AUTO_HIDE = "zeroone_motion_cues_auto_hide"

        private val ALL_KEYS = arrayOf(
            KEY_ENABLED,
            KEY_DENSITY,
            KEY_SIZE,
            KEY_OPACITY,
            KEY_SENSITIVITY,
            KEY_COLOR,
            KEY_AUTO_HIDE,
        )
    }
}

/**
 * Full-screen passive overlay drawing two vertical rails of smooth motion-responsive dots.
 *
 * Physics model:
 * - Vehicle forward acceleration (-Z / +Y sensor) pushes dots downward (+Y on canvas).
 * - Braking (+Z / -Y sensor) pushes dots upward (-Y on canvas).
 * - Left turn (-X accel, +yaw gyro) pushes dots rightward (+X on canvas); right turn pushes left.
 * - Lateral offset is spring-clamped near the screen edges so dots never intrude over central UI;
 *   vertical motion wraps smoothly along each rail with soft edge fade.
 */
private class MotionCuesOverlayView(context: Context) : View(context) {

    private val density = context.resources.displayMetrics.density
    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.25f * density
    }

    // Configuration
    private var dotsPerSide = 5
    private var dotRadiusPx = 3f * density
    private var baseOpacity = 0.8f
    private var sensitivityScale = 1.0f
    private var useAccent = false
    private var autoHide = true
    private var displayRotation = Surface.ROTATION_0

    // Filtered sensor values (screen-aligned)
    private var filtAx = 0f
    private var filtAy = 0f
    private var filtAz = 0f
    private var filtYaw = 0f

    // Simulated dot displacement state (in pixels)
    private var offsetX = 0f
    private var velX = 0f
    private var scrollY = 0f
    private var velY = 0f

    // Auto-hide visibility fade
    private var visibilityAlpha = 1f
    private var lastMotionMs = SystemClock.uptimeMillis()
    private var previewUntilMs = 0L

    // Choreographer animation loop
    private var running = false
    private var lastFrameNs = 0L

    private var coreColor = Color.WHITE
    private var ringColor = Color.BLACK

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val dt = if (lastFrameNs == 0L) {
                1f / 60f
            } else {
                ((frameTimeNanos - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            }
            lastFrameNs = frameTimeNanos
            val needsDraw = stepPhysics(dt)
            if (needsDraw) {
                invalidate()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    init {
        refreshThemeColors()
    }

    fun applyConfig(
        dotsPerSide: Int,
        dotSizeDp: Int,
        opacity: Float,
        sensitivityScale: Float,
        useAccent: Boolean,
        autoHide: Boolean,
        rotation: Int,
        triggerPreview: Boolean,
    ) {
        this.dotsPerSide = dotsPerSide.coerceIn(3, 7)
        this.dotRadiusPx = (dotSizeDp.coerceIn(4, 10) * density) / 2f
        this.baseOpacity = opacity.coerceIn(0.3f, 1.0f)
        this.sensitivityScale = sensitivityScale
        this.useAccent = useAccent
        this.autoHide = autoHide
        this.displayRotation = rotation
        refreshThemeColors()
        if (triggerPreview || !autoHide) {
            val now = SystemClock.uptimeMillis()
            lastMotionMs = now
            previewUntilMs = now + PREVIEW_DURATION_MS
            visibilityAlpha = 1f
        }
        invalidate()
    }

    fun updateRotation(rotation: Int) {
        displayRotation = rotation
        invalidate()
    }

    fun refreshThemeColors() {
        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        if (useAccent) {
            coreColor = runCatching {
                context.getColor(
                    if (night) android.R.color.system_accent1_300 else android.R.color.system_accent1_500
                )
            }.getOrDefault(if (night) 0xFFA8C7FA.toInt() else 0xFF1A73E8.toInt())
            ringColor = if (night) 0xAA0B0D10.toInt() else 0xCCFFFFFF.toInt()
        } else {
            // Dual-contrast dot: legible on both bright white pages and pure black backgrounds
            coreColor = if (night) 0xFFEAECEF.toInt() else 0xFF202226.toInt()
            ringColor = if (night) 0xB3080A0D.toInt() else 0xD9FFFFFF.toInt()
        }
        invalidate()
    }

    fun startLoop() {
        if (running) return
        running = true
        lastFrameNs = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
    }

    fun stopLoop() {
        if (!running) return
        running = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
    }

    fun onLinearAccel(ax: Float, ay: Float, az: Float) {
        // Remap device sensor axes into current display orientation
        val sx: Float
        val sy: Float
        when (displayRotation) {
            Surface.ROTATION_90 -> {
                sx = -ay
                sy = ax
            }
            Surface.ROTATION_180 -> {
                sx = -ax
                sy = -ay
            }
            Surface.ROTATION_270 -> {
                sx = ay
                sy = -ax
            }
            else -> {
                sx = ax
                sy = ay
            }
        }
        val a = ACCEL_LPF
        filtAx += a * (sx - filtAx)
        filtAy += a * (sy - filtAy)
        filtAz += a * (az - filtAz)
        checkMotionActivity()
    }

    fun onGyro(gx: Float, gy: Float, gz: Float) {
        // Combine screen-vertical and screen-normal gyro components for vehicle yaw while held
        val yaw = when (displayRotation) {
            Surface.ROTATION_90 -> -gx * 0.65f + gz * 0.75f
            Surface.ROTATION_180 -> -gy * 0.65f + gz * 0.75f
            Surface.ROTATION_270 -> gx * 0.65f + gz * 0.75f
            else -> gy * 0.65f + gz * 0.75f
        }
        filtYaw += GYRO_LPF * (yaw - filtYaw)
        checkMotionActivity()
    }

    private fun checkMotionActivity() {
        val accelMag = hypot(filtAx.toDouble(), hypot(filtAy.toDouble(), filtAz.toDouble())).toFloat()
        if (accelMag > WAKE_ACCEL_THRESHOLD || abs(filtYaw) > WAKE_GYRO_THRESHOLD) {
            lastMotionMs = SystemClock.uptimeMillis()
        }
    }

    private fun stepPhysics(dt: Float): Boolean {
        val now = SystemClock.uptimeMillis()
        val inPreview = now < previewUntilMs
        val targetAlpha = if (!autoHide || inPreview || (now - lastMotionMs) < STILL_TIMEOUT_MS) 1f else 0f

        val prevAlpha = visibilityAlpha
        if (targetAlpha > visibilityAlpha) {
            visibilityAlpha = (visibilityAlpha + dt * FADE_IN_SPEED).coerceAtMost(1f)
        } else if (targetAlpha < visibilityAlpha) {
            visibilityAlpha = (visibilityAlpha - dt * FADE_OUT_SPEED).coerceAtLeast(0f)
        }

        // Apply deadzone so tiny hand tremors don't jitter dots
        val latAccel = deadzone(filtAx, ACCEL_DEADZONE)
        val vertAccel = deadzone(filtAy * 0.55f - filtAz * 0.85f, ACCEL_DEADZONE)
        val yawRate = deadzone(filtYaw, GYRO_DEADZONE)

        // Drive forces in px/s^2 (opposite to inertial acceleration so dots mirror external horizon)
        val maxLateralPx = MAX_LATERAL_DP * density
        val targetX = ((-latAccel * 9.5f + yawRate * 14f) * sensitivityScale * density)
            .coerceIn(-maxLateralPx, maxLateralPx)

        // Critically damped spring toward targetX
        val springForceX = (targetX - offsetX) * SPRING_K - velX * SPRING_DAMP
        velX += springForceX * dt
        offsetX = (offsetX + velX * dt).coerceIn(-maxLateralPx, maxLateralPx)

        // Vertical drift speed in px/s; decays cleanly back to rest when vehicle cruises steadily
        val targetVelY = (vertAccel * 26f * sensitivityScale * density)
            .coerceIn(-MAX_VERT_SPEED_DP * density, MAX_VERT_SPEED_DP * density)
        velY += (targetVelY - velY) * min(1f, dt * 6.5f)
        scrollY += velY * dt

        // Gently decay filtered sensor readings toward zero if callbacks pause
        val decay = (1f - dt * 1.2f).coerceIn(0.85f, 1f)
        filtAx *= decay
        filtAy *= decay
        filtAz *= decay
        filtYaw *= decay

        // Skip redraw only when completely faded out and stationary
        val visibleNow = visibilityAlpha > 0.005f || prevAlpha > 0.005f
        val movingNow = abs(velX) > 0.15f || abs(velY) > 0.15f || abs(prevAlpha - visibilityAlpha) > 0.001f
        return visibleNow && (movingNow || inPreview || visibilityAlpha < 1f)
    }

    private fun deadzone(v: Float, threshold: Float): Float =
        when {
            v > threshold -> v - threshold
            v < -threshold -> v + threshold
            else -> 0f
        }

    override fun onDraw(canvas: Canvas) {
        if (visibilityAlpha <= 0.005f) return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val insets = rootWindowInsets
        val sysInsets = insets?.getInsets(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val topPad = (sysInsets?.top ?: 0).toFloat().coerceAtLeast(36f * density) + 28f * density
        val bottomPad = (sysInsets?.bottom ?: 0).toFloat().coerceAtLeast(24f * density) + 28f * density
        val railTop = topPad
        val railBottom = (h - bottomPad).coerceAtLeast(railTop + 64f * density)
        val railHeight = railBottom - railTop

        val leftInset = (sysInsets?.left ?: 0).toFloat()
        val rightInset = (sysInsets?.right ?: 0).toFloat()
        val edgeInset = 14f * density
        val leftBaseX = leftInset + edgeInset
        val rightBaseX = w - rightInset - edgeInset

        val spacing = railHeight / dotsPerSide
        // Keep scrollY bounded to [0, spacing) so dots loop seamlessly along the rail
        val wrappedScroll = ((scrollY % spacing) + spacing) % spacing
        val effectiveAlpha = baseOpacity * visibilityAlpha
        val fadeBand = spacing * 0.55f

        val baseCoreAlpha = (Color.alpha(coreColor) * effectiveAlpha).toInt().coerceIn(0, 255)
        val baseRingAlpha = (Color.alpha(ringColor) * effectiveAlpha).toInt().coerceIn(0, 255)

        val dotXLeft = (leftBaseX + offsetX).coerceIn(dotRadiusPx + 2f, w * 0.25f)
        val dotXRight = (rightBaseX + offsetX).coerceIn(w * 0.75f, w - dotRadiusPx - 2f)

        // Draw one extra slot at top/bottom so entering/exiting dots fade smoothly
        for (i in -1..dotsPerSide) {
            // Left column
            val yLeft = railTop + i * spacing + wrappedScroll
            if (yLeft in (railTop - dotRadiusPx)..(railBottom + dotRadiusPx)) {
                val dist = min(yLeft - railTop, railBottom - yLeft)
                val edgeFade = (dist / fadeBand).coerceIn(0f, 1f)
                if (edgeFade > 0.01f) {
                    val cAlpha = (baseCoreAlpha * edgeFade).toInt().coerceIn(0, 255)
                    val rAlpha = (baseRingAlpha * edgeFade).toInt().coerceIn(0, 255)
                    corePaint.color = (coreColor and 0x00FFFFFF) or (cAlpha shl 24)
                    ringPaint.color = (ringColor and 0x00FFFFFF) or (rAlpha shl 24)
                    canvas.drawCircle(dotXLeft, yLeft, dotRadiusPx, corePaint)
                    canvas.drawCircle(dotXLeft, yLeft, dotRadiusPx, ringPaint)
                }
            }

            // Right column (half-slot staggered for balanced peripheral framing)
            val yRight = railTop + (i + 0.5f) * spacing + wrappedScroll
            if (yRight in (railTop - dotRadiusPx)..(railBottom + dotRadiusPx)) {
                val rDist = min(yRight - railTop, railBottom - yRight)
                val rFade = (rDist / fadeBand).coerceIn(0f, 1f)
                if (rFade > 0.01f) {
                    val rcAlpha = (baseCoreAlpha * rFade).toInt().coerceIn(0, 255)
                    val rrAlpha = (baseRingAlpha * rFade).toInt().coerceIn(0, 255)
                    corePaint.color = (coreColor and 0x00FFFFFF) or (rcAlpha shl 24)
                    ringPaint.color = (ringColor and 0x00FFFFFF) or (rrAlpha shl 24)
                    canvas.drawCircle(dotXRight, yRight, dotRadiusPx, corePaint)
                    canvas.drawCircle(dotXRight, yRight, dotRadiusPx, ringPaint)
                }
            }
        }
    }

    companion object {
        private const val ACCEL_LPF = 0.18f
        private const val GYRO_LPF = 0.24f
        private const val ACCEL_DEADZONE = 0.18f
        private const val GYRO_DEADZONE = 0.06f
        private const val WAKE_ACCEL_THRESHOLD = 0.35f
        private const val WAKE_GYRO_THRESHOLD = 0.14f
        private const val STILL_TIMEOUT_MS = 4_500L
        private const val PREVIEW_DURATION_MS = 5_000L
        private const val FADE_IN_SPEED = 4.0f
        private const val FADE_OUT_SPEED = 1.25f
        private const val MAX_LATERAL_DP = 18f
        private const val MAX_VERT_SPEED_DP = 140f
        private const val SPRING_K = 42f
        private const val SPRING_DAMP = 11f
    }
}
