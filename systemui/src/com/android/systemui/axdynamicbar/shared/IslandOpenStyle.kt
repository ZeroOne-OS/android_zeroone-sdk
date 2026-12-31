/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.axdynamicbar.shared

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** What a tap on the centered Dynamic Island opens, stored in Secure [KEY]. */
internal enum class IslandOpenStyle(val id: Int) {
    /** The whole card, grown out of the pill and around the camera. Holding opens [COMPACT]. */
    FULL(0),
    /** Only the pill and its buttons. Holding opens the whole card. */
    COMPACT(1),
    /** The whole card below the status bar, with the pill still in view. Holding opens [COMPACT]. */
    BELOW(2);

    companion object {
        const val KEY = "zeroone_island_open_style"

        fun fromId(id: Int): IslandOpenStyle = entries.firstOrNull { it.id == id } ?: FULL
    }
}

@Composable
internal fun rememberIslandOpenStyle(): State<IslandOpenStyle> {
    val resolver = LocalContext.current.contentResolver
    fun read() =
        IslandOpenStyle.fromId(
            Settings.Secure.getIntForUser(resolver, IslandOpenStyle.KEY, 0, UserHandle.USER_CURRENT)
        )
    val style = remember(resolver) { mutableStateOf(read()) }
    DisposableEffect(resolver) {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    style.value = read()
                }
            }
        resolver.registerContentObserver(
            Settings.Secure.getUriFor(IslandOpenStyle.KEY),
            false,
            observer,
            UserHandle.USER_ALL,
        )
        style.value = read()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return style
}
