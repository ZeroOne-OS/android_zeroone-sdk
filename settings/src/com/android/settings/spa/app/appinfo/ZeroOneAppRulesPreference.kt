/*
 * SPDX-FileCopyrightText: 2026 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.spa.app.appinfo

import android.content.Intent
import android.content.pm.ApplicationInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.android.settings.R
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.zeroone.settings.ZeroOneHubLink

/** Opens the rules of this app (network, sensors, autostart, refresh rate) in ZeroOne Hub. */
@Composable
fun ZeroOneAppRulesPreference(app: ApplicationInfo) {
    val context = LocalContext.current
    val rules by
        produceState<Intent?>(initialValue = null, app) {
            value = withContext(Dispatchers.IO) { ZeroOneHubLink.appRules(context, app) }
        }
    val intent = rules ?: return

    val summaryText = stringResource(R.string.zeroone_app_rules_summary)
    Preference(
        object : PreferenceModel {
            override val title = stringResource(R.string.zeroone_app_rules_title)
            override val summary = { summaryText }
            override val onClick: () -> Unit = { context.startActivity(intent) }
        }
    )
}
