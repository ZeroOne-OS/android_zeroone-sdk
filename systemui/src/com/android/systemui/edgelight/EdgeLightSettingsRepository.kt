/*
 * Copyright (C) 2025 The AxionAOSP Project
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
package com.android.systemui.edgelight

import android.content.Context
import android.database.ContentObserver
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import com.android.internal.graphics.EdgeLightRenderer
import com.android.internal.graphics.PoliceLight
import com.android.internal.graphics.PolicePatterns
import com.android.internal.graphics.SideLight
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged

data class EdgeLightSettings(
    val isEnabled: Boolean,
    val inGameEnabled: Boolean,
    /** When a notification arrives while the phone sleeps. */
    val onNotification: Boolean,
    /** When the user checks the phone with a tap, a double tap or by lifting it. */
    val onCheck: Boolean,
    /** When a notification arrives while the phone is in use. */
    val whileInUse: Boolean,
    /** One of the AOD_ values: whether the light stays on with the always-on display. */
    val aodMode: Int,
    /** For how many seconds, 0 for as long as the always-on display is there. */
    val aodSeconds: Int,
    val colorMode: String,
    val customColor: Int,
    val pulseCount: Int,
    val look: EdgeLightLook,
)

/** Everything about the picture itself. */
data class EdgeLightLook(
    val strokeWidth: Int = 8,
    val style: String = "default",
    val effect: String = "none",
    val speed: Int = 100,
    val glow: Int = 0,
    val length: Int = 35,
    val size: Int = 30,
    val density: Int = 50,
    val backwards: Boolean = false,
    /** A style of [PolicePatterns], which goes before the style, the effect and the color. */
    val police: Int = PolicePatterns.OFF,
    /** Along the edges or as a light bar, one of the PLACE_ constants of [PoliceLight]. */
    val policePlace: Int = PoliceLight.PLACE_EDGES,
    val policeLeft: Int = Color.RED,
    val policeRight: Int = POLICE_BLUE,
    /** A style of [SideLight]. It goes before the style too, and police lights take its shape. */
    val sides: Int = SideLight.OFF,
    val left: SideLook = SideLook(),
    val right: SideLook = SideLook(),
) {
    val isSides: Boolean
        get() = SideLight.isStyle(sides)

    val isPolice: Boolean
        get() = PolicePatterns.isStyle(police)
}

/** One of the two lights of [SideLight]. */
data class SideLook(
    val colorMode: String = "accent",
    val customColor: Int = SIDE_BLUE,
    /** In percent of what the style allows. */
    val reach: Int = 80,
    val durationMs: Int = 2000,
    /** It shrinks again instead of starting anew. */
    val reverses: Boolean = false,
)

const val AOD_OFF = 0
const val AOD_ALWAYS = 1
const val AOD_WAITING_NOTIFICATIONS = 2

private const val POLICE_BLUE = 0xFF0030FF.toInt()
private const val SIDE_BLUE = 0xFF3980FF.toInt()

class EdgeLightSettingsRepository(context: Context) {
    private val resolver = context.contentResolver

    val settingsFlow: Flow<EdgeLightSettings> =
        callbackFlow {
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(currentSettings())
                    }
                }
            KEYS.forEach {
                resolver.registerContentObserver(
                    Settings.System.getUriFor(it), false, observer, UserHandle.USER_ALL)
            }
            trySend(currentSettings())
            awaitClose { resolver.unregisterContentObserver(observer) }
        }.conflate().distinctUntilChanged()

    fun currentSettings() = EdgeLightSettings(
        isEnabled = on(Settings.System.EDGE_LIGHT_ENABLED, false),
        inGameEnabled = on(Settings.System.EDGE_LIGHT_IN_GAME, false),
        onNotification = on(Settings.System.EDGE_LIGHT_ON_NOTIFICATION, true),
        onCheck = on(Settings.System.EDGE_LIGHT_ON_CHECK, true),
        whileInUse = on(Settings.System.EDGE_LIGHT_WHILE_IN_USE, false),
        aodMode = int(Settings.System.EDGE_LIGHT_AOD, AOD_OFF),
        aodSeconds = int(Settings.System.EDGE_LIGHT_AOD_SECONDS, 0).coerceAtLeast(0),
        colorMode = string(Settings.System.EDGE_LIGHT_COLOR_MODE, "accent"),
        customColor = int(Settings.System.EDGE_LIGHT_CUSTOM_COLOR, Color.WHITE),
        pulseCount = int(Settings.System.EDGE_LIGHT_PULSE_COUNT, 3).coerceIn(1, 5),
        look = EdgeLightLook(
            strokeWidth = int(Settings.System.EDGE_LIGHT_STROKE_WIDTH, 8).coerceIn(2, 32),
            style = EdgeLightRenderer.normalizeStyle(
                string(Settings.System.EDGE_LIGHT_STYLE, "default")),
            effect = EdgeLightRenderer.normalizeEffect(
                string(Settings.System.EDGE_LIGHT_ANIMATION_EFFECT, "none")),
            speed = int(Settings.System.EDGE_LIGHT_SPEED, 100).coerceIn(25, 200),
            glow = int(Settings.System.EDGE_LIGHT_GLOW, 0).coerceIn(0, 100),
            length = int(Settings.System.EDGE_LIGHT_DESIGN_LENGTH, 35).coerceIn(5, 100),
            size = int(Settings.System.EDGE_LIGHT_DESIGN_SIZE, 30).coerceIn(5, 100),
            density = int(Settings.System.EDGE_LIGHT_DESIGN_DENSITY, 50).coerceIn(10, 100),
            backwards = on(Settings.System.EDGE_LIGHT_BACKWARDS, false),
            police = int(Settings.System.EDGE_LIGHT_POLICE_STYLE, PolicePatterns.OFF),
            policePlace = int(Settings.System.EDGE_LIGHT_POLICE_PLACE, PoliceLight.PLACE_EDGES)
                .coerceIn(PoliceLight.PLACE_EDGES, PoliceLight.PLACE_TOP_AND_BOTTOM),
            policeLeft = int(Settings.System.EDGE_LIGHT_POLICE_LEFT, Color.RED),
            policeRight = int(Settings.System.EDGE_LIGHT_POLICE_RIGHT, POLICE_BLUE),
            sides = int(Settings.System.EDGE_LIGHT_SIDES, SideLight.OFF),
            left = SideLook(
                colorMode = string(Settings.System.EDGE_LIGHT_LEFT_COLOR_MODE, "accent"),
                customColor = int(Settings.System.EDGE_LIGHT_LEFT_COLOR, SIDE_BLUE),
                reach = int(Settings.System.EDGE_LIGHT_LEFT_REACH, 80).coerceIn(0, 100),
                durationMs =
                    int(Settings.System.EDGE_LIGHT_LEFT_DURATION, 2000).coerceIn(500, 10000),
                reverses = on(Settings.System.EDGE_LIGHT_LEFT_REVERSES, false),
            ),
            right = SideLook(
                colorMode = string(Settings.System.EDGE_LIGHT_RIGHT_COLOR_MODE, "accent"),
                customColor = int(Settings.System.EDGE_LIGHT_RIGHT_COLOR, SIDE_BLUE),
                reach = int(Settings.System.EDGE_LIGHT_RIGHT_REACH, 80).coerceIn(0, 100),
                durationMs =
                    int(Settings.System.EDGE_LIGHT_RIGHT_DURATION, 2000).coerceIn(500, 10000),
                reverses = on(Settings.System.EDGE_LIGHT_RIGHT_REVERSES, false),
            ),
        ),
    )

    private fun int(key: String, default: Int): Int =
        Settings.System.getIntForUser(resolver, key, default, UserHandle.USER_CURRENT)

    private fun on(key: String, default: Boolean): Boolean = int(key, if (default) 1 else 0) == 1

    private fun string(key: String, default: String): String =
        Settings.System.getStringForUser(resolver, key, UserHandle.USER_CURRENT) ?: default

    private companion object {
        val KEYS = arrayOf(
            Settings.System.EDGE_LIGHT_ENABLED,
            Settings.System.EDGE_LIGHT_IN_GAME,
            Settings.System.EDGE_LIGHT_ON_NOTIFICATION,
            Settings.System.EDGE_LIGHT_ON_CHECK,
            Settings.System.EDGE_LIGHT_WHILE_IN_USE,
            Settings.System.EDGE_LIGHT_AOD,
            Settings.System.EDGE_LIGHT_AOD_SECONDS,
            Settings.System.EDGE_LIGHT_COLOR_MODE,
            Settings.System.EDGE_LIGHT_CUSTOM_COLOR,
            Settings.System.EDGE_LIGHT_PULSE_COUNT,
            Settings.System.EDGE_LIGHT_STROKE_WIDTH,
            Settings.System.EDGE_LIGHT_STYLE,
            Settings.System.EDGE_LIGHT_ANIMATION_EFFECT,
            Settings.System.EDGE_LIGHT_SPEED,
            Settings.System.EDGE_LIGHT_GLOW,
            Settings.System.EDGE_LIGHT_DESIGN_LENGTH,
            Settings.System.EDGE_LIGHT_DESIGN_SIZE,
            Settings.System.EDGE_LIGHT_DESIGN_DENSITY,
            Settings.System.EDGE_LIGHT_BACKWARDS,
            Settings.System.EDGE_LIGHT_POLICE_STYLE,
            Settings.System.EDGE_LIGHT_POLICE_PLACE,
            Settings.System.EDGE_LIGHT_POLICE_LEFT,
            Settings.System.EDGE_LIGHT_POLICE_RIGHT,
            Settings.System.EDGE_LIGHT_SIDES,
            Settings.System.EDGE_LIGHT_LEFT_COLOR_MODE,
            Settings.System.EDGE_LIGHT_LEFT_COLOR,
            Settings.System.EDGE_LIGHT_LEFT_REACH,
            Settings.System.EDGE_LIGHT_LEFT_DURATION,
            Settings.System.EDGE_LIGHT_LEFT_REVERSES,
            Settings.System.EDGE_LIGHT_RIGHT_COLOR_MODE,
            Settings.System.EDGE_LIGHT_RIGHT_COLOR,
            Settings.System.EDGE_LIGHT_RIGHT_REACH,
            Settings.System.EDGE_LIGHT_RIGHT_DURATION,
            Settings.System.EDGE_LIGHT_RIGHT_REVERSES,
        )
    }
}
