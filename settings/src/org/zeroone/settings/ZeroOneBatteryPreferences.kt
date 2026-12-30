/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.text.format.DateFormat
import android.text.format.DateUtils
import android.util.AttributeSet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceScreen
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.fuelgauge.BatteryHeaderTextPreference
import com.android.settings.fuelgauge.batteryusage.RecentBatteryLevels
import com.android.settingslib.widget.NormalPaddingMixin
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.ZeroMark
import org.zeroone.support.expressive.ZeroOneField
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rowSummaryStyle

/**
 * The field on top of the Battery page: the level and how long it lasts. It takes the place of the
 * header text, so that its controller finds it and tells it what to say.
 */
class BatteryFieldPreference(context: Context, attrs: AttributeSet?) :
    BatteryHeaderTextPreference(context, attrs), NormalPaddingMixin {

    private var line by mutableStateOf<CharSequence?>(null)

    init {
        layoutResource = R.layout.zeroone_compose_preference
        isSelectable = false
    }

    override fun setText(text: CharSequence?) {
        line = text
    }

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        holder.showComposable { BatteryField(line?.toString()) }
    }
}

@Composable
private fun BatteryField(line: String?) {
    val battery = rememberBatteryNow()
    ZeroOneField(tone = FieldTone.PRIMARY) {
        FieldStatement(
            title = battery?.let { Utils.formatPercentage(it.level) } ?: stringResource(R.string.summary_placeholder),
            text = line,
            mark = {
                ZeroMark(
                    progress = (battery?.level ?: 0) / 100f,
                    colors = LocalField.current ?: rememberFieldColors(FieldTone.PRIMARY),
                    modifier = Modifier.width(92.dp),
                )
            },
        )
    }
}

/** The battery level of the last day, one bar for every hour. */
class BatteryDayPreference(context: Context, attrs: AttributeSet?) : ZeroOneComposePreference(context, attrs) {
    @Composable
    override fun Content() {
        val battery = rememberBatteryNow() ?: return
        BatteryDay(battery.level)
    }
}

@Composable
private fun BatteryDay(level: Int) {
    val context = LocalContext.current
    var levels by remember { mutableStateOf<List<Int?>>(emptyList()) }
    LaunchedEffect(context, level) {
        levels = withContext(Dispatchers.IO) { RecentBatteryLevels.read(context, level) }
    }
    if (levels.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val title = stringResource(R.string.zeroone_battery_day)
    val known = levels.filterNotNull()
    val spoken = "$title: ${Utils.formatPercentage(known.min())} – ${Utils.formatPercentage(known.max())}"
    Section(title, modifier = Modifier.padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clearAndSetSemantics { contentDescription = spoken },
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                levels.forEachIndexed { hour, value ->
                    val before = levels.getOrNull(hour - 1)
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight((value ?: 0).coerceAtLeast(3) / 100f)
                            .background(
                                when {
                                    value == null -> rememberGrounds().well
                                    // Where it was charged
                                    before != null && value > before -> colors.primary
                                    else -> colors.primaryContainer
                                },
                                RoundedCornerShape(4.dp),
                            ),
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val time = DateFormat.getTimeFormat(context)
                val now = System.currentTimeMillis()
                listOf(24, 12, 0).forEach { hours ->
                    Text(
                        time.format(Date(now - hours * DateUtils.HOUR_IN_MILLIS)),
                        style = rowSummaryStyle(),
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** For what the XML of the page cannot say. */
object ZeroOneBatteryPage {
    /** A device without charging control has no use for the title above it. */
    @JvmStatic
    fun hideEmptyGroups(screen: PreferenceScreen?) {
        if (screen == null) return
        for (i in 0 until screen.preferenceCount) {
            val group = screen.getPreference(i) as? PreferenceCategory ?: continue
            group.isVisible = (0 until group.preferenceCount).any { group.getPreference(it).isVisible }
        }
    }
}
