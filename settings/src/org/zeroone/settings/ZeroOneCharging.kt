/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.AttributeSet
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.settings.R
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.zeroone.support.expressive.SectionNote
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroOneSegments
import org.zeroone.support.expressive.ZeroOneSliderRow
import org.zeroone.support.expressive.rememberGrounds

/** How the battery is charged; the values of SMART and BYPASS are the ones the app stores. */
private enum class ChargingMode(val id: Int) { OFF(-1), SMART(0), BYPASS(1) }

@Immutable
private data class ChargingControl(
    val mode: ChargingMode,
    val limit: Int,
    val limits: IntRange,
    val step: Int,
)

/**
 * The charging control of BypassCharging. That app holds the votes of the charger and may write to
 * its nodes; it answers the system uid, which Settings has. The keys are those of its
 * ControlProvider.
 */
private class ChargingClient(context: Context) {
    private val resolver = context.applicationContext.contentResolver

    /** Null where the app is missing or the charger cannot be controlled. */
    fun read(): ChargingControl? {
        val state = call("state", Bundle.EMPTY) ?: return null
        if (!state.getBoolean("supported")) return null
        val low = state.getInt("min_smart_limit", 60)
        val high = state.getInt("max_smart_limit", 95).coerceAtLeast(low)
        return ChargingControl(
            mode = when {
                !state.getBoolean("active") -> ChargingMode.OFF
                state.getInt("mode") == ChargingMode.BYPASS.id -> ChargingMode.BYPASS
                else -> ChargingMode.SMART
            },
            limit = state.getInt("smart_limit", 80).coerceIn(low, high),
            limits = low..high,
            step = state.getInt("step_smart_limit", 5).coerceAtLeast(1),
        )
    }

    fun setMode(mode: ChargingMode): Boolean =
        if (mode == ChargingMode.OFF) {
            change("set_bypass") { putBoolean("enabled", false) }
        } else {
            // Stored first, so that switching on applies it at once
            change("set_mode") { putInt("mode", mode.id) } &&
                change("set_bypass") { putBoolean("enabled", true) }
        }

    fun setLimit(limit: Int): Boolean = change("set_smart_limit") { putInt("smart_limit", limit) }

    private fun change(method: String, extras: Bundle.() -> Unit): Boolean {
        val result = call(method, Bundle().apply(extras)) ?: return false
        if (!result.getBoolean("ok")) Log.w(TAG, "$method: ${result.getString("error")}")
        return result.getBoolean("ok")
    }

    private fun call(method: String, extras: Bundle): Bundle? =
        try {
            resolver.call(URI, method, null, extras)
        } catch (e: RuntimeException) {
            // Not installed, or its process went away
            Log.w(TAG, "$method failed", e)
            null
        }

    companion object {
        private const val TAG = "ZeroOneCharging"
        const val AUTHORITY = "dev.fakhrads.bypasscharging.control"
        private val URI: Uri = Uri.parse("content://$AUTHORITY")
    }
}

/** Off, smart or bypass: the choice itself, on the Battery page. */
class ChargingModePreference(context: Context, attrs: AttributeSet?) : ZeroOneComposePreference(context, attrs) {
    init {
        isVisible = context.packageManager.resolveContentProvider(ChargingClient.AUTHORITY, 0) != null
    }

    @Composable
    override fun Content() {
        ChargingModeRows()
    }
}

private const val READ_AGAIN_MILLIS = 3000L

@Composable
private fun ChargingModeRows() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val client = remember(context) { ChargingClient(context) }
    var control by remember { mutableStateOf<ChargingControl?>(null) }
    // Changes go out one after the other, and no reading comes in between
    val turn = remember { Mutex() }
    LaunchedEffect(client, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                turn.withLock { control = withContext(Dispatchers.IO) { client.read() } }
                delay(READ_AGAIN_MILLIS)
            }
        }
    }
    val now = control ?: return
    val failed = stringResource(R.string.zeroone_charge_failed)
    fun change(expected: ChargingControl, act: ChargingClient.() -> Boolean) {
        control = expected
        scope.launch {
            turn.withLock {
                val (done, state) = withContext(Dispatchers.IO) { client.act() to client.read() }
                control = state
                if (!done) Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
            }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 4.dp)) {
        ZeroOneSegments(
            options = listOf(
                ChargingMode.OFF to stringResource(R.string.switch_off_text),
                ChargingMode.SMART to stringResource(R.string.zeroone_charge_smart),
                ChargingMode.BYPASS to stringResource(R.string.zeroone_charge_bypass),
            ),
            selected = now.mode,
            ground = rememberGrounds().row,
            onSelect = { mode -> if (mode != now.mode) change(now.copy(mode = mode)) { setMode(mode) } },
        )
        SectionNote(
            when (now.mode) {
                ChargingMode.OFF -> stringResource(R.string.zeroone_charge_off_text)
                ChargingMode.SMART -> stringResource(R.string.zeroone_charge_smart_text, now.limit)
                ChargingMode.BYPASS -> stringResource(R.string.zeroone_charge_bypass_text)
            },
        )
        AnimatedVisibility(visible = now.mode == ChargingMode.SMART) {
            var dragged by remember(now.limit) { mutableIntStateOf(now.limit) }
            SegmentedColumn {
                ZeroOneSliderRow(
                    title = stringResource(R.string.zeroone_charge_limit),
                    valueText = "$dragged%",
                    value = dragged.toFloat(),
                    range = now.limits.first.toFloat()..now.limits.last.toFloat(),
                    steps = ((now.limits.last - now.limits.first) / now.step - 1).coerceAtLeast(0),
                    onFinished = {
                        if (dragged != now.limit) change(now.copy(limit = dragged)) { setLimit(dragged) }
                    },
                    onChange = { dragged = it.roundToInt() },
                )
            }
        }
    }
}
