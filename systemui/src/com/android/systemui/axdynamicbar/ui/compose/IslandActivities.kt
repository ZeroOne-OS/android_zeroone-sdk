/*
 * Copyright (C) 2026 ZeroOne-OS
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
package com.android.systemui.axdynamicbar.ui.compose

import android.graphics.drawable.Drawable
import android.service.notification.StatusBarNotification
import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMissed
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.internal.R as InternalR
import com.android.settingslib.R as SettingsLibR
import com.android.systemui.axdynamicbar.model.IslandEvent
import com.android.systemui.axdynamicbar.model.RecordingState
import com.android.systemui.axdynamicbar.shared.IslandActions
import com.android.systemui.axdynamicbar.shared.IslandLookColors
import com.android.systemui.axdynamicbar.shared.IslandTone
import com.android.systemui.axdynamicbar.shared.NotificationActionType
import com.android.systemui.axdynamicbar.shared.classify
import com.android.systemui.axdynamicbar.shared.formatCountdownLong
import com.android.systemui.axdynamicbar.shared.islandLookColors
import com.android.systemui.axdynamicbar.shared.toScaledBitmap
import com.android.systemui.res.R
import com.android.systemui.statusbar.quickactions.island.shared.toSendAction
import com.android.systemui.util.icuMessageFormat
import java.util.Date
import kotlinx.coroutines.delay

/**
 * What the island shows for [event], or null for the few events that keep a content of their own.
 * [other] is a second call that goes on at the same time.
 */
@Composable
internal fun islandActivityFor(
    event: IslandEvent,
    actions: IslandActions,
    other: IslandEvent.Call? = null,
): IslandActivity? =
    when (event) {
        is IslandEvent.Call -> callActivity(event, actions, other)
        is IslandEvent.MissedCall -> missedCallActivity(event, actions)
        is IslandEvent.Trip -> tripActivity(event, actions)
        is IslandEvent.Navigation -> navigationActivity(event, actions)
        is IslandEvent.Otp -> codeActivity(event, actions)
        is IslandEvent.Timer -> timerActivity(event, actions)
        is IslandEvent.AudioRecording -> recordingActivity(event, actions)
        is IslandEvent.PromotedOngoing -> ongoingActivity(event, actions)
        is IslandEvent.Charging -> chargingActivity(event, actions)
        is IslandEvent.LowBattery -> lowBatteryActivity(event, actions)
        is IslandEvent.Bluetooth -> bluetoothActivity(event, actions)
        is IslandEvent.Hotspot -> hotspotActivity(event, actions)
        is IslandEvent.Clipboard -> copiedActivity(event, actions)
        else -> null
    }

@Composable
private fun callActivity(
    event: IslandEvent.Call,
    actions: IslandActions,
    other: IslandEvent.Call?,
): IslandActivity {
    val controls = event.controls
    val isIncoming = event.isRinging
    val isDialer = controls.mute != null || controls.speaker != null
    val name = event.callerName ?: event.number ?: stringResource(R.string.ax_dynamic_bar_call)
    val isUnknown = name.looksLikeNumber()
    val kind =
        stringResource(
            when {
                event.isGroup -> R.string.zeroone_island_group_call
                event.isVideo -> R.string.zeroone_island_video_call
                else -> R.string.zeroone_island_voice_call
            }
        )
    val time = callTime(event)
    val note = event.number?.trim()?.takeIf { it.isNotEmpty() && it != name }

    // The dialer turns its own microphone off. An app without a button for it gets the system's.
    val isMicOffHere by actions.isCallMicMuted.collectAsStateWithLifecycle()
    val isMicOff = controls.muted ?: isMicOffHere
    val canMute = controls.mute != null || (event.connected && !isDialer)

    val open = event.sbn.openAction(actions)
    val decline = controls.decline.toSendAction()
    val answer = controls.answer.toSendAction()
    val hangUp = controls.hangUp.toSendAction()
    val mute = controls.mute.toSendAction()
    val speaker = controls.speaker.toSendAction()
    val appButtons = appButtons(event.appActions, event.sbn.packageName)

    val buttons = buildList {
        if (isIncoming) {
            decline?.let {
                add(
                    IslandButton(
                        stringResource(InternalR.string.call_notification_decline_action),
                        Icons.Filled.CallEnd,
                        IslandButtonRole.END,
                        onClick = it,
                    )
                )
            }
            answer?.let {
                add(
                    IslandButton(
                        if (event.isGroup) stringResource(R.string.zeroone_island_join)
                        else stringResource(InternalR.string.call_notification_answer_action),
                        if (event.isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                        IslandButtonRole.ANSWER,
                        onClick = it,
                    )
                )
            }
        } else {
            if (canMute) {
                add(
                    IslandButton(
                        stringResource(R.string.screen_record_mute),
                        if (isMicOff) Icons.Filled.MicOff else Icons.Filled.Mic,
                        isOn = isMicOff,
                        onClick = mute ?: { actions.toggleCallMic() },
                    )
                )
            }
            if (speaker != null) {
                add(
                    IslandButton(
                        stringResource(SettingsLibR.string.bluetooth_talkback_speaker),
                        Icons.Filled.VolumeUp,
                        isOn = controls.speakerOn == true,
                        onClick = speaker,
                    )
                )
            } else if (event.isVideo && open != null) {
                add(
                    IslandButton(
                        stringResource(R.string.zeroone_island_return),
                        Icons.Filled.Videocam,
                        IslandButtonRole.MAIN,
                        onClick = open,
                    )
                )
            } else {
                appButtons.firstOrNull()?.let { add(it.button) }
            }
            hangUp?.let {
                add(
                    IslandButton(
                        stringResource(InternalR.string.call_notification_hang_up_action),
                        Icons.Filled.CallEnd,
                        IslandButtonRole.END,
                        onClick = it,
                    )
                )
            }
        }
    }

    val incomingText = stringResource(InternalR.string.call_notification_incoming_text)
    val unknownText = stringResource(R.string.zeroone_island_not_in_contacts)
    val otherTime = other?.let { callTime(it) }
    return IslandActivity(
        tone = if (isMicOff && !isIncoming) IslandTone.ALERT else IslandTone.CALL,
        symbol =
            when {
                isMicOff && !isIncoming -> Icons.Filled.MicOff
                event.isVideo -> Icons.Filled.Videocam
                else -> Icons.Filled.Call
            },
        lobes = 6,
        value = time ?: name,
        app = event.appName,
        side = time ?: kind,
        title = name,
        sub =
            when {
                // The dialer's own words come along, as they may warn about spam.
                isIncoming && isUnknown ->
                    listOfNotNull(unknownText, note?.takeIf { it != incomingText })
                        .joinToString(" · ")
                isIncoming -> note ?: incomingText
                time != null -> note ?: kind
                else -> stringResource(R.string.zeroone_island_calling)
            },
        lead =
            event.callerPhoto?.let { IslandLead.Picture(it) }
                ?: name.firstOrNull { it.isLetter() }
                    ?.takeUnless { isUnknown }
                    ?.let { IslandLead.Letter(it.uppercase()) }
                ?: IslandLead.Symbol(Icons.Filled.Call),
        strip =
            other?.let {
                IslandStrip(
                    name = it.callerName ?: it.number ?: it.appName,
                    side = otherTime ?: "",
                    onClick = it.sbn.openAction(actions),
                )
            },
        buttons = buttons,
        onOpen = open,
    )
}

/** How long the call has been going, or null before anyone answered. */
@Composable
private fun callTime(event: IslandEvent.Call): String? {
    val isTalking = event.connected && event.callStartTimeMs > 0L
    val elapsedMs = rememberElapsedMs(event.callStartTimeMs, isTalking)
    return if (isTalking) formatCountdownLong(elapsedMs) else null
}

@Composable
private fun missedCallActivity(
    event: IslandEvent.MissedCall,
    actions: IslandActions,
): IslandActivity {
    val context = LocalContext.current
    val time =
        remember(event.timeMs) { DateFormat.getTimeFormat(context).format(Date(event.timeMs)) }
    val buttons = appButtons(event.actions, event.sbn.packageName).map { it.button }
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = Icons.Filled.CallMissed,
        lobes = 6,
        value = event.title,
        app = event.appName,
        side = time,
        title = event.title,
        sub = event.text,
        lead =
            event.callerPhoto?.let { IslandLead.Picture(it) }
                ?: event.title.firstOrNull { it.isLetter() }
                    ?.takeUnless { event.title.looksLikeNumber() }
                    ?.let { IslandLead.Letter(it.uppercase()) }
                ?: IslandLead.Symbol(Icons.Filled.CallMissed),
        // Calling back comes first in the notification, and stands out at the end of the row here.
        buttons =
            buttons.drop(1) + buttons.take(1).map { it.copy(role = IslandButtonRole.MAIN) },
        onOpen = event.sbn.openAction(actions),
    )
}

@Composable
private fun tripActivity(event: IslandEvent.Trip, actions: IslandActions): IslandActivity {
    val open = event.sbn.openAction(actions)
    val tone =
        when (event.type) {
            IslandEvent.TripType.RIDE -> IslandTone.CALL
            IslandEvent.TripType.FOOD -> IslandTone.WARM
            IslandEvent.TripType.PACKAGE -> IslandTone.INFO
        }
    val symbol =
        when (event.type) {
            IslandEvent.TripType.RIDE -> Icons.Filled.DirectionsCar
            IslandEvent.TripType.FOOD -> Icons.Filled.Fastfood
            IslandEvent.TripType.PACKAGE -> Icons.Filled.LocalShipping
        }
    val stageLabel = tripStageLabel(event.type, event.stage)
    val eta = event.eta
    val pillValue = eta ?: event.shortText.ifBlank { event.plate ?: stageLabel }
    val appBtns = appButtons(event.actions, event.sbn.packageName).map { it.button }
    val openBtn = openButton(open)?.copy(role = IslandButtonRole.NORMAL)
    val buttons =
        when {
            appBtns.isEmpty() && openBtn != null -> listOf(openBtn.copy(role = IslandButtonRole.MAIN))
            appBtns.size == 1 && openBtn != null -> listOf(appBtns.first(), openBtn)
            else -> appBtns.take(2)
        }
    return IslandActivity(
        tone = tone,
        symbol = symbol,
        picture = event.appIcon,
        value = pillValue,
        app = event.appName,
        side = eta ?: event.vehicle ?: stageLabel,
        title = "",
        extra =
            IslandExtra.Content {
                TripCardHero(
                    event = event,
                    symbol = symbol,
                    stageLabel = stageLabel,
                    colors = islandLookColors(tone),
                    onOpen = open,
                )
            },
        buttons = buttons,
        onOpen = open,
    )
}

private fun tripStageLabel(type: IslandEvent.TripType, stage: Int): String =
    when (type) {
        IslandEvent.TripType.RIDE ->
            when (stage) {
                0 -> "Finding driver"
                1 -> "On the way"
                2 -> "Arriving"
                else -> "In progress"
            }
        IslandEvent.TripType.FOOD ->
            when (stage) {
                0 -> "Confirmed"
                1 -> "Preparing"
                2 -> "Delivering"
                else -> "Arriving"
            }
        IslandEvent.TripType.PACKAGE ->
            when (stage) {
                0 -> "Confirmed"
                1 -> "Packed"
                2 -> "Out for delivery"
                else -> "Delivered"
            }
    }

@Composable
private fun TripCardHero(
    event: IslandEvent.Trip,
    symbol: ImageVector,
    stageLabel: String,
    colors: IslandLookColors,
    onOpen: (() -> Unit)? = null,
) {
    val tileShape = RoundedCornerShape(16.dp)
    val (inkTileBg, inkTileBorder) =
        when (event.type) {
            IslandEvent.TripType.RIDE -> Color(0xFF0D2619) to Color(0x485FE08A)
            IslandEvent.TripType.FOOD -> Color(0xFF2A1D0D) to Color(0x48FFB74D)
            IslandEvent.TripType.PACKAGE -> Color(0xFF0E2030) to Color(0x487CC4FF)
        }
    val tileBg = if (colors.ink) inkTileBg else colors.accent.copy(alpha = 0.16f)
    val tileBorder = if (colors.ink) inkTileBorder else colors.accent.copy(alpha = 0.28f)
    val headline = event.title.ifBlank { event.text.ifBlank { stageLabel } }
    val subtitle = event.text.takeIf { it.isNotBlank() && it != headline }.orEmpty()
    val metaLine =
        listOfNotNull(
                event.driver?.takeIf { it.isNotBlank() },
                event.vehicle?.takeIf { it.isNotBlank() },
            )
            .distinct()
            .joinToString(" · ")
    val plate = event.plate?.takeIf { it.isNotBlank() }

    Column(
        modifier =
            Modifier.fillMaxWidth()
                .then(
                    if (onOpen != null) {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = onOpen,
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier.size(52.dp)
                        .clip(tileShape)
                        .background(tileBg)
                        .border(1.dp, tileBorder, tileShape),
                contentAlignment = Alignment.Center,
            ) {
                if (event.appIcon != null) {
                    Image(
                        bitmap = event.appIcon.toScaledBitmap(32.dp),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Icon(
                        imageVector = symbol,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = headline,
                    color = colors.text,
                    style =
                        TextStyle(
                            fontSize = 17.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        color = colors.secondary,
                        style = TextStyle(fontSize = 13.sp, lineHeight = 17.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (plate != null || metaLine.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        if (plate != null) {
                            val plateShape = RoundedCornerShape(6.dp)
                            Box(
                                modifier =
                                    Modifier.clip(plateShape)
                                        .background(colors.track)
                                        .border(1.dp, tileBorder, plateShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = plate,
                                    color = colors.text,
                                    style =
                                        TextStyle(
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.3.sp,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    maxLines = 1,
                                )
                            }
                        }
                        if (metaLine.isNotEmpty()) {
                            Text(
                                text = metaLine,
                                color = colors.secondary,
                                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        val progress = event.progress
        if (progress != null) {
            Box(
                modifier =
                    Modifier.fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.track),
            ) {
                Box(
                    modifier =
                        Modifier.fillMaxWidth(progress.coerceIn(0.05f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent),
                )
            }
        } else {
            val activeSteps = (event.stage + 1).coerceIn(1, 4)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                for (step in 1..4) {
                    Box(
                        modifier =
                            Modifier.weight(1f)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (step <= activeSteps) colors.accent else colors.track
                                ),
                    )
                }
            }
        }
    }
}

private data class NavigationDisplay(
    val distance: String,
    val instruction: String,
    val detail: String,
)

private val NavDistancePrefixRegex =
    Regex("""^(\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft|yd)\.?)(?:\s*[·•\-—–:]\s*|\s+)(.+)$""", RegexOption.IGNORE_CASE)
private val NavDistanceOnlyRegex =
    Regex("""^\d+(?:[.,]\d+)?\s*(?:km|m|mi|ft|yd)\.?$""", RegexOption.IGNORE_CASE)

private fun parseNavigationDisplay(event: IslandEvent.Navigation): NavigationDisplay {
    val rawTitle = event.title.trim()
    val rawText = event.text.trim()
    val rawShort = event.shortText.trim()

    val titleMatch = NavDistancePrefixRegex.matchEntire(rawTitle)
    val distance: String
    val instruction: String
    when {
        rawShort.isNotEmpty() -> {
            distance = rawShort
            instruction =
                if (titleMatch != null) titleMatch.groupValues[2].trim()
                else rawTitle.removePrefix(rawShort).trimStart(' ', '·', '•', '-', '—', '–', ':')
        }
        titleMatch != null -> {
            distance = titleMatch.groupValues[1].trim()
            instruction = titleMatch.groupValues[2].trim()
        }
        NavDistanceOnlyRegex.matches(rawTitle) && rawText.isNotEmpty() -> {
            distance = rawTitle
            instruction = rawText
        }
        NavDistanceOnlyRegex.matches(rawText) -> {
            distance = rawText
            instruction = rawTitle
        }
        else -> {
            distance = ""
            instruction = rawTitle.ifEmpty { rawText }
        }
    }
    val detail =
        rawText
            .takeIf { it.isNotEmpty() && it != instruction && it != distance && it != rawTitle }
            .orEmpty()
    return NavigationDisplay(
        distance = distance,
        instruction = instruction.ifEmpty { distance },
        detail = detail,
    )
}

@Composable
private fun navigationActivity(
    event: IslandEvent.Navigation,
    actions: IslandActions,
): IslandActivity {
    val parsed = remember(event.title, event.text, event.shortText) { parseNavigationDisplay(event) }
    val appButtons = appButtons(event.actions, event.sbn.packageName)
    val mappedButtons =
        appButtons.mapIndexed { index, item ->
            if (index == appButtons.lastIndex) {
                item.button.copy(
                    icon = item.button.icon ?: Icons.Filled.Close,
                    role = IslandButtonRole.END,
                )
            } else {
                item.button
            }
        }
    val open = event.sbn.openAction(actions)
    val openBtn = openButton(open)?.copy(role = IslandButtonRole.NORMAL)
    val buttons =
        when {
            mappedButtons.size == 1 && openBtn != null -> listOf(openBtn, mappedButtons.first())
            mappedButtons.isEmpty() && openBtn != null -> listOf(openBtn.copy(role = IslandButtonRole.MAIN))
            else -> mappedButtons
        }
    val pillValue = parsed.distance.ifBlank { parsed.instruction }
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = Icons.Filled.Navigation,
        lobes = 4,
        picture = event.turnIcon,
        value = pillValue,
        app = event.appName,
        side = event.side,
        title = "",
        extra =
            IslandExtra.Content {
                NavigationTurnHero(
                    turnIcon = event.turnIcon,
                    distance = parsed.distance,
                    instruction = parsed.instruction,
                    detail = parsed.detail,
                    colors = islandLookColors(IslandTone.INFO),
                    onOpen = open,
                )
            },
        buttons = buttons,
        onOpen = open,
    )
}

@Composable
private fun NavigationTurnHero(
    turnIcon: Drawable?,
    distance: String,
    instruction: String,
    detail: String,
    colors: IslandLookColors,
    onOpen: (() -> Unit)? = null,
) {
    val tileShape = RoundedCornerShape(18.dp)
    val tileBg = if (colors.ink) Color(0xFF0E2924) else colors.accent.copy(alpha = 0.16f)
    val tileBorder = if (colors.ink) Color(0x482DD4BF) else colors.accent.copy(alpha = 0.28f)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .then(
                    if (onOpen != null) {
                        Modifier.clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = onOpen,
                        )
                    } else {
                        Modifier
                    }
                )
                .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier =
                Modifier.size(56.dp)
                    .clip(tileShape)
                    .background(tileBg)
                    .border(1.dp, tileBorder, tileShape),
            contentAlignment = Alignment.Center,
        ) {
            if (turnIcon != null) {
                Image(
                    bitmap = turnIcon.toScaledBitmap(34.dp),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(34.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Navigation,
                    contentDescription = null,
                    tint = if (colors.ink) Color(0xFF5EEAD4) else colors.accent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (distance.isNotEmpty() && instruction != distance) {
                Text(
                    text = distance,
                    color = colors.text,
                    style =
                        TextStyle(
                            fontSize = 27.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            fontFeatureSettings = "tnum",
                        ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = instruction,
                    color = colors.text.copy(alpha = 0.86f),
                    style =
                        TextStyle(
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = instruction,
                    color = colors.text,
                    style =
                        TextStyle(
                            fontSize = 19.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum",
                        ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (detail.isNotEmpty()) {
                Text(
                    text = detail,
                    color = colors.secondary,
                    style = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun codeActivity(event: IslandEvent.Otp, actions: IslandActions): IslandActivity =
    IslandActivity(
        tone = IslandTone.INFO,
        symbol = Icons.Filled.Password,
        value = event.code,
        app = event.appName,
        side = stringResource(InternalR.string.now_string_shortest),
        title = event.code,
        sub =
            event.sender
                .ifBlank { event.appName }
                .let { stringResource(R.string.zeroone_island_code_from, it) },
        lead = IslandLead.Symbol(Icons.Filled.Password),
        buttons =
            listOf(
                IslandButton(
                    stringResource(R.string.zeroone_island_copy_code),
                    Icons.Filled.ContentCopy,
                    IslandButtonRole.MAIN,
                ) {
                    actions.copySensitiveToClipboard(event.code)
                    actions.dismissEvent(event)
                }
            ),
        onOpen = event.sbn.openAction(actions),
    )

@Composable
private fun timerActivity(event: IslandEvent.Timer, actions: IslandActions): IslandActivity {
    val timerName = stringResource(R.string.ax_dynamic_bar_timer)
    val runningMs = rememberRemainingMs(event.endTimeMs, !event.isPaused && event.endTimeMs > 0L)
    val remainingMs =
        when {
            event.isPaused -> event.pausedRemainingMs
            event.endTimeMs > 0L -> runningMs
            else -> 0L
        }
    val time = formatCountdownLong(remainingMs)
    val total = event.originalDurationMs
    return IslandActivity(
        tone = IslandTone.WARM,
        symbol = Icons.Filled.Timer,
        lobes = 10,
        isWarm = true,
        value = time,
        app = timerName,
        side =
            when {
                event.isPaused -> stringResource(R.string.quick_settings_work_mode_paused_state)
                total > 0L -> formatCountdownLong(total)
                else -> ""
            },
        title = time,
        sub = event.label.takeIf { it != timerName && it != time }.orEmpty(),
        lead = IslandLead.Symbol(Icons.Filled.Timer),
        progress =
            if (total > 0L) (remainingMs.toFloat() / total).coerceIn(0f, 1f) else null,
        buttons =
            appButtons(event.actions, event.sbn?.packageName).map { item ->
                when (item.type) {
                    NotificationActionType.PAUSE,
                    NotificationActionType.RESUME ->
                        item.button.copy(role = IslandButtonRole.MAIN)
                    else -> item.button
                }
            },
        onOpen = event.sbn.openAction(actions),
    )
}

@Composable
private fun recordingActivity(
    event: IslandEvent.AudioRecording,
    actions: IslandActions,
): IslandActivity {
    val isLive = event.state == RecordingState.RECORDING
    val elapsedMs = rememberElapsedMs(event.startTimeMs, isLive)
    val time = formatCountdownLong((elapsedMs - event.pausedDurationMs).coerceAtLeast(0L))
    val state =
        when (event.state) {
            RecordingState.RECORDING -> stringResource(R.string.ax_dynamic_bar_recording)
            RecordingState.PAUSED ->
                stringResource(R.string.quick_settings_work_mode_paused_state)
            RecordingState.SAVED -> stringResource(R.string.ax_dynamic_bar_saved)
        }
    val isSaved = event.state == RecordingState.SAVED
    return IslandActivity(
        tone = if (isSaved) IslandTone.CALL else IslandTone.ALERT,
        symbol = if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Mic,
        lobes = 6,
        value = if (isSaved) state else time,
        app = event.appName,
        side = if (isSaved) "" else state,
        title = if (isSaved) state else time,
        sub = "",
        lead = IslandLead.Symbol(if (isSaved) Icons.Filled.CheckCircle else Icons.Filled.Mic),
        extra = if (isSaved) null else IslandExtra.Sound(isLive),
        buttons =
            appButtons(event.actions, event.sbn?.packageName).map { item ->
                when (item.type) {
                    NotificationActionType.STOP ->
                        item.button.copy(role = IslandButtonRole.MAIN)
                    NotificationActionType.DELETE ->
                        item.button.copy(role = IslandButtonRole.END)
                    else -> item.button
                }
            },
        onOpen = event.sbn.openAction(actions),
    )
}

@Composable
private fun ongoingActivity(
    event: IslandEvent.PromotedOngoing,
    actions: IslandActions,
): IslandActivity {
    val progress = event.progress.takeIf { it >= 0f && !event.isIndeterminate }
    val percent = progress?.let { "${(it * 100).toInt()}%" }
    // A plain progress bar reads better as a card of our own. Everything else, such as the stages
    // of a trip, is drawn the way its app made it.
    val isOwnCard = progress != null && !event.sbn.hasProgressStyle()
    val title = event.title.ifEmpty { event.appName }
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = if (isOwnCard) Icons.Filled.Download else Icons.Filled.Notifications,
        picture = event.appIcon,
        value = event.shortText.ifEmpty { percent ?: title },
        app = event.appName,
        side = event.shortText.takeIf { it != percent }.orEmpty(),
        title = if (isOwnCard) percent.orEmpty() else "",
        sub =
            if (!isOwnCard) ""
            else listOf(title, event.text).filter { it.isNotBlank() }.distinct().joinToString("\n"),
        lead = if (isOwnCard) IslandLead.Symbol(Icons.Filled.Download) else null,
        progress = progress,
        extra =
            if (isOwnCard) null
            else IslandExtra.Content { PromotedOngoingExpanded(event, actions) },
        buttons =
            appButtons(event.actions, event.sbn.packageName)
                .map { it.button }
                .filter { it.label.lowercase() !in SHADE_ONLY_ACTIONS },
        hasButtonsInCard = isOwnCard,
        onOpen = event.sbn.openAction(actions),
    )
}

@Composable
private fun chargingActivity(event: IslandEvent.Charging, actions: IslandActions): IslandActivity {
    val isLimited by actions.isChargeLimitOn.collectAsStateWithLifecycle()
    val level = "${event.level}%"
    val limitLabel = stringResource(R.string.zeroone_island_protect_battery)
    return IslandActivity(
        tone = IslandTone.CALL,
        symbol = Icons.Filled.Bolt,
        lobes = 10,
        value = level,
        app =
            event.speedLabel.ifEmpty {
                stringResource(SettingsLibR.string.battery_info_status_charging)
            },
        side = if (event.wattage >= 1f) "${event.wattage.toInt()} W" else "",
        title = level,
        sub =
            event.timeRemaining
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    stringResource(SettingsLibR.string.power_remaining_charging_duration_only, it)
                }
                .orEmpty(),
        lead = IslandLead.Symbol(Icons.Filled.Bolt),
        progress = event.level / 100f,
        buttons =
            listOfNotNull(
                isLimited?.let {
                    IslandButton(
                        limitLabel,
                        Icons.Filled.Shield,
                        if (it) IslandButtonRole.NORMAL else IslandButtonRole.MAIN,
                        isOn = it,
                        onClick = actions::toggleChargeLimit,
                    )
                }
            ),
    )
}

@Composable
private fun lowBatteryActivity(
    event: IslandEvent.LowBattery,
    actions: IslandActions,
): IslandActivity {
    val level = "${event.level}%"
    return IslandActivity(
        tone = IslandTone.ALERT,
        symbol = Icons.Filled.BatteryAlert,
        lobes = 10,
        value = level,
        app = stringResource(R.string.battery),
        title = level,
        sub = stringResource(R.string.zeroone_island_battery_low),
        lead = IslandLead.Symbol(Icons.Filled.BatteryAlert),
        progress = event.level / 100f,
        buttons =
            listOf(
                IslandButton(
                    stringResource(R.string.battery_detail_switch_title),
                    Icons.Filled.BatterySaver,
                    IslandButtonRole.MAIN,
                ) {
                    actions.turnOnBatterySaver()
                    actions.collapseIsland()
                }
            ),
    )
}

@Composable
private fun bluetoothActivity(
    event: IslandEvent.Bluetooth,
    actions: IslandActions,
): IslandActivity {
    val left = stringResource(R.string.tuner_left)
    val right = stringResource(R.string.tuner_right)
    val case = stringResource(R.string.zeroone_island_earbuds_case)
    val battery = stringResource(R.string.battery)
    val meters =
        listOfNotNull(
                event.leftBatteryLevel?.let { IslandExtra.Meter(left, it) },
                event.rightBatteryLevel?.let { IslandExtra.Meter(right, it) },
                event.caseBatteryLevel?.let { IslandExtra.Meter(case, it) },
            )
            .ifEmpty {
                listOfNotNull(
                    event.batteryLevel.takeIf { it in 0..100 }?.let {
                        IslandExtra.Meter(battery, it)
                    }
                )
            }
    val lowest = meters.filter { it.label != case }.minOfOrNull { it.percent }
    val symbol = if (event.leftBatteryLevel != null) Icons.Filled.Headphones else Icons.Filled.Bluetooth
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = symbol,
        value = lowest?.let { "$it%" } ?: event.deviceName,
        app = event.deviceTypeLabel.ifBlank { stringResource(R.string.ax_dynamic_bar_bluetooth_device) },
        side = stringResource(R.string.quick_settings_bluetooth_device_connected),
        title = event.deviceName,
        isLongTitle = event.deviceName.length > 14,
        lead =
            event.deviceImage?.let { IslandLead.Picture(it) } ?: IslandLead.Symbol(symbol),
        extra = meters.takeIf { it.isNotEmpty() }?.let { IslandExtra.Meters(it) },
        buttons =
            listOf(
                IslandButton(
                    stringResource(R.string.inline_bridged_open_device_settings),
                    Icons.Filled.Settings,
                ) {
                    actions.openBluetoothSettings()
                    actions.collapseIsland()
                },
                IslandButton(
                    stringResource(R.string.quick_settings_cast_disconnect),
                    Icons.Filled.Close,
                ) {
                    actions.disconnectBluetooth(event.address)
                    actions.collapseIsland()
                },
            ),
    )
}

@Composable
private fun hotspotActivity(event: IslandEvent.Hotspot, actions: IslandActions): IslandActivity {
    val resources = LocalResources.current
    val devices =
        remember(event.numDevices, resources) {
            icuMessageFormat(
                resources,
                R.string.quick_settings_hotspot_secondary_label_num_devices,
                event.numDevices,
            )
        }
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = Icons.Filled.WifiTethering,
        value = event.numDevices.toString(),
        app = stringResource(R.string.quick_settings_hotspot_label),
        side = stringResource(R.string.switch_bar_on),
        title = devices,
        isLongTitle = devices.length > 14,
        lead = IslandLead.Symbol(Icons.Filled.WifiTethering),
        buttons =
            listOf(
                IslandButton(
                    stringResource(R.string.inline_turn_off_notifications),
                    Icons.Filled.PowerSettingsNew,
                    IslandButtonRole.MAIN,
                ) {
                    actions.turnOffHotspot()
                    actions.collapseIsland()
                }
            ),
    )
}

@Composable
private fun copiedActivity(event: IslandEvent.Clipboard, actions: IslandActions): IslandActivity {
    val copied = stringResource(R.string.clipboard_overlay_text_copied)
    val image = stringResource(R.string.ax_dynamic_bar_image)
    val text = event.preview
    val shareLabel = stringResource(InternalR.string.share)
    val openLabel = stringResource(InternalR.string.whichViewApplicationLabel)
    return IslandActivity(
        tone = IslandTone.INFO,
        symbol = Icons.Filled.ContentCopy,
        value = copied,
        app = copied,
        side = stringResource(InternalR.string.now_string_shortest),
        title = if (event.isImage) image else text.ifBlank { event.label },
        isLongTitle = true,
        lead =
            IslandLead.Symbol(if (event.isUrl) Icons.Filled.Link else Icons.Filled.ContentCopy),
        buttons =
            if (event.isImage || text.isBlank()) {
                emptyList()
            } else {
                buildList {
                    add(
                        IslandButton(
                            shareLabel,
                            Icons.Filled.Share,
                            if (event.isUrl) IslandButtonRole.NORMAL else IslandButtonRole.MAIN,
                        ) {
                            actions.shareText(text)
                            actions.collapseIsland()
                        }
                    )
                    if (event.isUrl) {
                        add(
                            IslandButton(
                                openLabel,
                                Icons.Filled.OpenInNew,
                                IslandButtonRole.MAIN,
                            ) {
                                actions.openUrl(text)
                                actions.collapseIsland()
                            }
                        )
                    }
                }
            },
    )
}

@Composable
internal fun openButton(onOpen: (() -> Unit)?): IslandButton? {
    val label = stringResource(InternalR.string.whichViewApplicationLabel)
    return onOpen?.let {
        IslandButton(label, Icons.Filled.OpenInNew, IslandButtonRole.MAIN, onClick = it)
    }
}

/** A button the app put on its notification, with what it seems to do. */
private class AppButton(val type: NotificationActionType, val button: IslandButton)

@Composable
private fun appButtons(
    items: List<IslandEvent.NotificationAction>,
    packageName: String?,
): List<AppButton> {
    val context = LocalContext.current
    return remember(items, packageName) {
        items.mapNotNull { item ->
            val send = item.action.actionIntent.toSendAction() ?: return@mapNotNull null
            val owner =
                packageName ?: item.action.actionIntent?.creatorPackage ?: context.packageName
            val type = item.action.classify(context, owner)
            AppButton(type, IslandButton(item.label.toString(), type.symbol(), onClick = send))
        }
    }
}

private fun NotificationActionType.symbol(): ImageVector? =
    when (this) {
        NotificationActionType.STOP -> Icons.Filled.Stop
        NotificationActionType.PAUSE -> Icons.Filled.Pause
        NotificationActionType.RESUME -> Icons.Filled.PlayArrow
        NotificationActionType.LAP -> Icons.Filled.Timer
        NotificationActionType.RESET -> Icons.Filled.Replay
        NotificationActionType.DELETE -> Icons.Filled.Delete
        NotificationActionType.ADD_MINUTE -> Icons.Filled.Add
        NotificationActionType.SNOOZE -> Icons.Filled.Snooze
        NotificationActionType.DISMISS -> Icons.Filled.Close
        NotificationActionType.OTHER -> null
    }

private fun StatusBarNotification?.openAction(actions: IslandActions): (() -> Unit)? {
    val open = this?.notification?.contentIntent.toSendAction() ?: return null
    return {
        open()
        actions.collapseIsland()
    }
}

private fun StatusBarNotification.hasProgressStyle(): Boolean =
    notification?.extras?.getString(android.app.Notification.EXTRA_TEMPLATE) ==
        "android.app.Notification\$ProgressStyle"

private fun String.looksLikeNumber(): Boolean =
    any { it.isDigit() } && all { it.isDigit() || it in "+-() .#*\u00a0\u202a\u202c\u2011" }

/** Milliseconds since [startMs], again every full second while [isRunning]. */
@Composable
internal fun rememberElapsedMs(startMs: Long, isRunning: Boolean): Long {
    var nowMs by remember(startMs, isRunning) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startMs, isRunning) {
        while (isRunning) {
            nowMs = System.currentTimeMillis()
            delay(1_000L - (nowMs - startMs).mod(1_000L))
        }
    }
    return (nowMs - startMs).coerceAtLeast(0L)
}

/** Milliseconds until [endMs], again every full second while [isRunning]. */
@Composable
internal fun rememberRemainingMs(endMs: Long, isRunning: Boolean): Long {
    var nowMs by remember(endMs, isRunning) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(endMs, isRunning) {
        while (isRunning) {
            nowMs = System.currentTimeMillis()
            if (nowMs >= endMs) break
            delay((endMs - nowMs).mod(1_000L) + 1L)
        }
    }
    return (endMs - nowMs).coerceAtLeast(0L)
}

/** Buttons that only make sense for the notification in the shade. */
private val SHADE_ONLY_ACTIONS = setOf("collapse", "expand", "minimize")
