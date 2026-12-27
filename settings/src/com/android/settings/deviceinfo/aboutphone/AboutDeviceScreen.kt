/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo.aboutphone

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PersistableBundle
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import android.view.View
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.android.internal.logging.nano.MetricsProto.MetricsEvent
import com.android.settings.LegalSettings
import com.android.settings.R
import com.android.settings.core.SubSettingLauncher
import com.android.settings.deviceinfo.StorageDashboardFragment
import com.android.settings.deviceinfo.firmwareversion.FirmwareVersionSettings
import com.android.settings.deviceinfo.hardwareinfo.HardwareInfoFragment
import com.android.settings.system.SystemUpdateRepository
import com.android.settings.wifi.tether.WifiDeviceNameTextValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.zeroone.settings.ZeroOneHubLink
import org.zeroone.settings.rememberPhoneNow
import org.zeroone.settings.rememberWayBack
import org.zeroone.support.expressive.FieldText
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.LocalZeroOneToast
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.ZeroMark
import org.zeroone.support.expressive.ZeroOneExpressiveTheme
import org.zeroone.support.expressive.ZeroOneFrame
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rowSummaryStyle

/** Lets [AboutDevice] have the page read everything again. */
class AboutDeviceRefreshState {
    var tick by mutableIntStateOf(0)
        private set

    fun notifyChanged() {
        tick += 1
    }
}

/** What the page asks of [AboutDevice]. */
interface AboutDeviceActions {
    fun onRenameDevice(newName: String)
    fun onSecurityPatchClick()
    fun onBuildNumberClick()
}

/** Creates the ComposeView hosted by [AboutDevice]. */
fun createAboutDeviceComposeView(
    context: Context,
    refreshState: AboutDeviceRefreshState,
    actions: AboutDeviceActions,
): View = ComposeView(context).apply {
    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    setContent {
        ZeroOneExpressiveTheme {
            ZeroOneFrame(key = null) { AboutDeviceScreen(refreshState, actions) }
        }
    }
}

@Composable
private fun AboutDeviceScreen(refresh: AboutDeviceRefreshState, actions: AboutDeviceActions) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var facts by remember { mutableStateOf<AboutDeviceFacts?>(null) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(context, owner, refresh.tick) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            facts = withContext(Dispatchers.IO) { readAboutDeviceFacts(context) }
        }
    }
    val data = facts
    ZeroOnePage(
        title = stringResource(R.string.about_settings),
        onBack = rememberWayBack(),
        tone = FieldTone.NEUTRAL,
        heroFlush = true,
        hero = { DeviceField(data) { renaming = true } },
    ) {
        if (data == null) return@ZeroOnePage
        item(key = "links") { Links() }
        item(key = "software") { Software(data, actions) }
        item(key = "hardware") { Hardware(data) }
        item(key = "owner") { Owner() }
        item(key = "more") { More(data) }
    }
    if (renaming && data != null) {
        val toast = LocalZeroOneToast.current
        val label = stringResource(R.string.my_device_info_device_name_preference_title)
        RenameDialog(data.name, onDismiss = { renaming = false }) { name ->
            renaming = false
            if (name != data.name) {
                val before = data.name
                actions.onRenameDevice(name)
                toast?.show("$label: $name") { actions.onRenameDevice(before) }
            }
        }
    }
}

/** The name of the phone, with the mark behind it, as large as it goes. */
@Composable
private fun DeviceField(data: AboutDeviceFacts?, onRename: () -> Unit) {
    val colors = LocalField.current ?: rememberFieldColors(FieldTone.NEUTRAL)
    Box(Modifier.fillMaxWidth().heightIn(min = 348.dp)) {
        ZeroMark(
            progress = 1f,
            colors = colors,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 104.dp, y = (-6).dp).width(306.dp),
        )
        if (data != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .widthIn(max = 230.dp)
                    .padding(top = 120.dp, bottom = 52.dp),
            ) {
                Text(
                    text = data.name,
                    style = MaterialTheme.typography.displaySmall.copy(fontSize = 42.sp, lineHeight = 43.sp),
                    modifier = Modifier.semantics { heading() },
                )
                if (data.canRename) {
                    TextButton(
                        onClick = onRename,
                        colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                        modifier = Modifier.offset(x = (-12).dp),
                    ) {
                        Text(stringResource(R.string.bluetooth_rename_button), fontWeight = FontWeight.Bold)
                    }
                }
                FieldText(
                    listOf("ZeroOne OS ${data.zeroOne}", data.release)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                )
            }
        }
    }
}

@Composable
private fun Links() {
    val context = LocalContext.current
    val phone = rememberPhoneNow()
    val updater = remember(context) {
        // Only the admin may update the phone, as on the System page
        if (isAdmin(context)) SystemUpdateRepository(context).getSystemUpdateIntent() else null
    }
    Section(title = null, modifier = Modifier.padding(top = 4.dp)) {
        if (updater != null) {
            val available = phone?.update?.available
            ZeroOneRow(
                title = stringResource(R.string.system_update_settings_list_item_title),
                summary = when {
                    available != null ->
                        stringResource(R.string.android_version_pending_update_summary) + ": ZeroOne " + available
                    phone?.update?.current == true -> stringResource(R.string.zeroone_home_current)
                    else -> null
                },
                icon = Icons.Rounded.SystemUpdate,
                onClick = { runCatching { context.startActivity(updater) } },
            )
        }
        ZeroOneRow(
            title = "ZeroOne Hub",
            summary = stringResource(R.string.zeroone_home_hub),
            icon = Icons.Rounded.Tune,
            onClick = { runCatching { context.startActivity(ZeroOneHubLink.intent(null)) } },
        )
    }
}

@Composable
private fun Software(data: AboutDeviceFacts, actions: AboutDeviceActions) {
    val context = LocalContext.current
    Section(stringResource(R.string.about_bento_section_software_short)) {
        Fact(
            stringResource(R.string.zeroone_version),
            listOf(data.zeroOne, data.release, data.buildDate).filter { it.isNotBlank() }.joinToString(", "),
        )
        Fact(stringResource(R.string.about_bento_maintainer_title), data.maintainer)
        Fact(stringResource(R.string.firmware_version), data.android) {
            launch(context, FirmwareVersionSettings::class.java.name, R.string.firmware_version)
        }
        Fact(
            stringResource(R.string.security_patch),
            if (data.vendorPatch.isBlank() || data.vendorPatch == data.patch) {
                data.patch
            } else {
                data.patch + "\n" + stringResource(R.string.about_bento_vendor_patch_suffix, data.vendorPatch)
            },
            onOpen = actions::onSecurityPatchClick,
        )
        Fact(stringResource(R.string.kernel_version), data.kernel)
        // Seven taps make a developer, so a tap does not copy here; a long press does
        Fact(
            stringResource(R.string.build_number),
            data.build,
            arrow = false,
            onOpen = actions::onBuildNumberClick,
        )
        Fact(stringResource(R.string.selinux_status), data.selinux)
    }
}

@Composable
private fun Hardware(data: AboutDeviceFacts) {
    val context = LocalContext.current
    Section(stringResource(R.string.about_bento_section_hardware)) {
        Fact(stringResource(R.string.about_bento_spec_processor), data.processor)
        Fact(stringResource(R.string.about_bento_spec_memory), data.memory)
        Fact(stringResource(R.string.storage_settings), data.storage) { openStorage(context) }
        Fact(stringResource(R.string.about_bento_spec_display), data.display)
        Fact(stringResource(R.string.about_bento_spec_battery), data.battery)
        Fact(stringResource(R.string.model_info), data.model) {
            launch(context, HardwareInfoFragment::class.java.name, R.string.model_info)
        }
    }
}

/** Numbers that tell whose phone it is stay covered until asked for, and are covered again after. */
@Composable
private fun Owner() {
    val context = LocalContext.current
    var shown by remember { mutableStateOf(false) }
    var secrets by remember { mutableStateOf<AboutDeviceSecrets?>(null) }
    LaunchedEffect(shown) {
        secrets = if (shown) withContext(Dispatchers.IO) { readAboutDeviceSecrets(context) } else null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { shown = false }
    val radio = remember(context) { hasRadio(context) }
    val admin = remember(context) { isAdmin(context) }
    Section(stringResource(R.string.zeroone_about_owner)) {
        if (radio) {
            val reveal = { shown = true }
            Secret(stringResource(R.string.status_number), secrets?.number, reveal)
            Secret(stringResource(R.string.sim_status_title), secrets?.sim, reveal)
            if (admin) Secret(stringResource(R.string.status_imei), secrets?.imei, reveal)
        }
        Uptime()
    }
}

@Composable
private fun Secret(label: String, value: String?, onReveal: () -> Unit) {
    if (value == null) {
        Fact(
            label,
            stringResource(R.string.device_info_protected_single_press),
            arrow = false,
            copies = false,
            onOpen = onReveal,
        )
    } else {
        Fact(label, value, sensitive = true)
    }
}

@Composable
private fun Uptime() {
    val owner = LocalLifecycleOwner.current
    var seconds by remember { mutableStateOf(SystemClock.elapsedRealtime() / 1000) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                seconds = SystemClock.elapsedRealtime() / 1000
                delay(1000)
            }
        }
    }
    Fact(stringResource(R.string.status_up_time), DateUtils.formatElapsedTime(seconds))
}

@Composable
private fun More(data: AboutDeviceFacts) {
    val context = LocalContext.current
    Section(stringResource(R.string.about_bento_section_more)) {
        ZeroOneRow(
            title = stringResource(R.string.about_bento_status_title),
            summary = stringResource(R.string.about_bento_status_summary),
            icon = Icons.Rounded.SimCard,
            onClick = {
                launch(context, MyDeviceInfoFragment::class.java.name, R.string.about_bento_status_title)
            },
        )
        ZeroOneRow(
            title = stringResource(R.string.legal_information),
            summary = stringResource(R.string.about_bento_legal_summary),
            icon = Icons.Rounded.Gavel,
            onClick = { launch(context, LegalSettings::class.java.name, R.string.legal_information) },
        )
        ZeroOneRow(
            title = stringResource(R.string.about_bento_copy_summary_title),
            summary = stringResource(R.string.zeroone_about_copy_text),
            icon = Icons.Rounded.ContentCopy,
            chevron = null,
            onClick = { copy(context, context.getString(R.string.about_settings), data.report()) },
        )
    }
}

/**
 * A fact and what it is about. A tap copies it, or opens its page when it has one ([onOpen]); a
 * long press always copies. Long facts get a line of their own.
 */
@Composable
private fun Fact(
    label: String,
    value: String,
    arrow: Boolean = true,
    copies: Boolean = true,
    sensitive: Boolean = false,
    onOpen: (() -> Unit)? = null,
) {
    if (value.isBlank()) return
    val context = LocalContext.current
    val haptic = rememberHaptic()
    val colors = MaterialTheme.colorScheme
    val copyLabel = stringResource(android.R.string.copy)
    val doCopy = {
        haptic(Haptic.CONFIRM)
        copy(context, label, value, sensitive)
    }
    val lines = value.length > 26 || LocalDensity.current.fontScale > 1.3f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                role = Role.Button,
                onClickLabel = if (onOpen == null) copyLabel else null,
                onLongClickLabel = copyLabel.takeIf { copies },
                onLongClick = doCopy.takeIf { copies },
            ) {
                if (onOpen == null) {
                    doCopy()
                } else {
                    haptic(Haptic.CLICK)
                    onOpen()
                }
            }
            .defaultMinSize(minHeight = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val name: @Composable (Modifier) -> Unit = { modifier ->
            Text(label, style = rowSummaryStyle(), color = colors.onSurfaceVariant, modifier = modifier)
        }
        if (lines) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                name(Modifier)
                Text(value, style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp))
            }
        } else {
            name(Modifier.weight(1f))
            Text(
                value,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1.4f),
            )
        }
        if (onOpen != null && arrow) {
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun RenameDialog(current: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val validator = remember { WifiDeviceNameTextValidator() }
    var text by rememberSaveable { mutableStateOf(current) }
    val name = text.trim()
    val valid = name.isNotEmpty() && validator.isTextValid(name)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.my_device_info_device_name_preference_title)) },
        text = {
            Column {
                Text(stringResource(R.string.about_phone_device_name_warning))
                Spacer(Modifier.size(16.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = !valid,
                    supportingText = if (valid) {
                        null
                    } else {
                        { Text(stringResource(R.string.about_bento_rename_error)) }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { onConfirm(name) }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

private fun launch(context: Context, destination: String, title: Int) {
    SubSettingLauncher(context)
        .setDestination(destination)
        .setTitleRes(title)
        .setArguments(Bundle())
        .setSourceMetricsCategory(MetricsEvent.DEVICEINFO)
        .launch()
}

private fun openStorage(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    } catch (e: RuntimeException) {
        launch(context, StorageDashboardFragment::class.java.name, R.string.storage_settings)
    }
}

/** The system shows what was copied, so the page need not; it hides what is [sensitive]. */
private fun copy(context: Context, label: String, text: String, sensitive: Boolean = false) {
    val clip = ClipData.newPlainText(label, text)
    if (sensitive) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(clip)
}
