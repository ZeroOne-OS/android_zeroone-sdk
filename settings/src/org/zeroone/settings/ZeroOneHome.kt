/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.SystemProperties
import android.os.UserManager
import android.provider.Settings
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.settings.R
import com.android.settings.system.SystemUpdateRepository
import org.zeroone.support.expressive.FieldStatement
import org.zeroone.support.expressive.FieldTone
import org.zeroone.support.expressive.Haptic
import org.zeroone.support.expressive.LocalAnimationsEnabled
import org.zeroone.support.expressive.LocalField
import org.zeroone.support.expressive.RowBadge
import org.zeroone.support.expressive.Section
import org.zeroone.support.expressive.SectionTitle
import org.zeroone.support.expressive.SegmentedColumn
import org.zeroone.support.expressive.ZeroMark
import org.zeroone.support.expressive.ZeroOneBarButton
import org.zeroone.support.expressive.ZeroOneExpressiveTheme
import org.zeroone.support.expressive.ZeroOneFrame
import org.zeroone.support.expressive.ZeroOnePage
import org.zeroone.support.expressive.ZeroOneRow
import org.zeroone.support.expressive.expressiveSpring
import org.zeroone.support.expressive.rememberFieldColors
import org.zeroone.support.expressive.rememberGrounds
import org.zeroone.support.expressive.rememberHaptic
import org.zeroone.support.expressive.rowSummaryStyle

/** Settings.System: list or tiles. 0 and 1 are the card layouts of before, which are lists now. */
private const val KEY_HOME_LAYOUT = "zeroone_settings_home_layout"
private const val LAYOUT_LIST = 2
private const val LAYOUT_TILES = 3

private val ENGINE = ComponentName("com.fakhrads.zeroengine", "com.fakhrads.zeroengine.ui.MainActivity")
private val LOG = ComponentName("org.zeroone.zerolog", "org.zeroone.zerolog.ui.MainActivity")

/** What SettingsLib calls the summary of an app's own entry in Settings. */
private const val META_SUMMARY = "com.android.settings.summary"

/** A row of Settings' own home page, as its controllers have filled it in. */
data class LiveHomepageItem(
    val key: String,
    val title: String,
    val summary: String?,
    val icon: Drawable?,
)

/** A tip that may be put away. */
class HomeSuggestion(
    val title: String,
    val summary: String?,
    val onOpen: () -> Unit,
    val onDismiss: (() -> Unit)?,
)

/** What the activity knows and the page shows. */
@Stable
class ZeroOneHomeState {
    var items by mutableStateOf<List<LiveHomepageItem>>(emptyList())
    var suggestion by mutableStateOf<HomeSuggestion?>(null)

    /** Opens the search page; null where there is none, as before the phone is set up. */
    var onSearch by mutableStateOf<(() -> Unit)?>(null)
    var onItemClick: (String) -> Unit = {}
}

/** The groups are always in this order, and so are the pages in them. */
private enum class HomeGroup(val title: Int, vararg val keys: String) {
    DEVICE(
        R.string.zeroone_home_device,
        "top_level_network",
        "top_level_connected_devices",
        "top_level_display",
        "top_level_sound",
        "top_level_battery",
        "top_level_storage",
    ),
    PERSONAL(
        R.string.zeroone_home_personal,
        "top_level_apps",
        "top_level_notifications",
        "top_level_priority_modes",
        "top_level_wallpaper",
        "top_level_communal",
        "top_level_accessibility",
    ),
    SAFETY(
        R.string.zeroone_home_safety,
        "top_level_safety_center",
        "top_level_security",
        "top_level_privacy",
        "top_level_location",
        "top_level_accounts",
        "top_level_accounts_and_backup",
        "top_level_supervision",
        "top_level_emergency",
    ),
    SYSTEM(
        R.string.header_category_system,
        "top_level_system",
    ),
}

/** These close the page, after whatever other apps have added to Settings. */
private val LAST_KEYS = listOf("top_level_support", "top_level_about_device")

/** Settings' own list has a row for the Hub too; here the Hub is at the top, with our apps. */
private const val HUB_KEY = "top_level_zeroone_hub"

private class HomeEntry(
    val key: String,
    val title: String,
    val summary: String?,
    val glyph: HomeGlyph,
    val onClick: () -> Unit,
)

private class HomeNeed(
    val title: String,
    val summary: String?,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent) }
}

/** The entry of one of our apps, with the name and summary it gives itself; null if not there. */
private fun appEntry(context: Context, component: ComponentName, icon: ImageVector): HomeEntry? {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).setComponent(component)
    if (pm.resolveActivity(intent, 0) == null) return null
    val info = runCatching { pm.getActivityInfo(component, PackageManager.GET_META_DATA) }.getOrNull()
        ?: return null
    val summary = info.metaData?.getInt(META_SUMMARY, 0)?.takeIf { it != 0 }
        ?.let { pm.getText(info.packageName, it, info.applicationInfo) }
    return HomeEntry(
        key = component.packageName,
        title = info.loadLabel(pm).toString(),
        summary = summary?.toString(),
        glyph = HomeGlyph.Vector(icon),
        // In the task of Settings, so that going back leads here
        onClick = { context.open(intent) },
    )
}

@Composable
fun ZeroOneHome(state: ZeroOneHomeState) {
    ZeroOneExpressiveTheme {
        val search = state.onSearch
        ZeroOneFrame(
            key = null,
            bottomBar = if (search == null) null else ({ SearchPill(search) }),
        ) {
            HomePage(state)
        }
    }
}

@Composable
private fun HomePage(state: ZeroOneHomeState) {
    val context = LocalContext.current
    val battery = rememberBatteryNow()
    val phone = rememberPhoneNow()
    val tiles = rememberSystemInt(KEY_HOME_LAYOUT, LAYOUT_LIST) == LAYOUT_TILES
    val configuration = LocalConfiguration.current
    val byKey = remember(state.items) { state.items.associateBy { it.key } }

    val updater = remember(context) {
        // Only the admin may update the phone, as on the System page
        if (context.getSystemService(UserManager::class.java)?.isAdminUser == true) {
            SystemUpdateRepository(context).getSystemUpdateIntent()
        } else {
            null
        }
    }
    val needs = homeNeeds(state, byKey, battery, phone, updater)
    val groups = homeGroups(state, phone, updater, configuration)

    val batteryLine = byKey["top_level_battery"]?.summary
        ?: battery?.let { com.android.settings.Utils.formatPercentage(it.level) }
    val systemLine = listOfNotNull(
        stringResource(R.string.zeroone_home_current).takeIf { phone?.update?.current == true },
        remember(configuration) { patchMonth() }?.let { stringResource(R.string.zeroone_home_patch, it) },
    ).joinToString(" · ")
    ZeroOnePage(
        title = stringResource(R.string.settings_label),
        onBack = null,
        tone = when {
            battery?.low == true -> FieldTone.HOT
            needs.isNotEmpty() -> FieldTone.WARM
            else -> FieldTone.PRIMARY
        },
        listState = rememberLazyListState(),
        bottomPadding = if (state.onSearch != null) 104.dp else 28.dp,
        actions = {
            ZeroOneBarButton(
                icon = if (tiles) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                contentDescription = stringResource(
                    if (tiles) R.string.zeroone_home_as_list else R.string.zeroone_home_as_tiles,
                ),
            ) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        KEY_HOME_LAYOUT,
                        if (tiles) LAYOUT_LIST else LAYOUT_TILES,
                    )
                }
            }
        },
        hero = {
            FieldStatement(
                title = if (needs.isEmpty()) {
                    stringResource(R.string.zeroone_home_good)
                } else {
                    pluralStringResource(R.plurals.zeroone_home_needs, needs.size, needs.size)
                },
                text = listOfNotNull(batteryLine, systemLine.ifBlank { null }).joinToString("\n"),
                mark = battery?.let { now ->
                    {
                        ZeroMark(
                            progress = now.level / 100f,
                            colors = LocalField.current ?: rememberFieldColors(FieldTone.PRIMARY),
                            modifier = Modifier.width(92.dp),
                            description = stringResource(R.string.power_usage_summary_title) + ", " +
                                com.android.settings.Utils.formatPercentage(now.level),
                        )
                    }
                },
            )
        },
    ) {
        if (needs.isNotEmpty()) {
            item(key = "needs") {
                Section(stringResource(R.string.zeroone_home_needs_title)) {
                    needs.forEach { ZeroOneRow(it.title, summary = it.summary, icon = it.icon, onClick = it.onClick) }
                }
            }
        }
        state.suggestion?.let { tip ->
            item(key = "tip") { SuggestionRow(tip) }
        }
        groups.forEach { (title, entries) ->
            item(key = "group_$title") {
                if (tiles) {
                    TileGroup(title, entries)
                } else {
                    Section(title) { entries.forEach { EntryRow(it) } }
                }
            }
        }
    }
}

@Composable
private fun homeNeeds(
    state: ZeroOneHomeState,
    byKey: Map<String, LiveHomepageItem>,
    battery: BatteryNow?,
    phone: PhoneNow?,
    updater: Intent?,
): List<HomeNeed> {
    val context = LocalContext.current
    return buildList {
        if (battery?.low == true) {
            add(
                HomeNeed(
                    title = stringResource(R.string.battery_tip_low_battery_title),
                    summary = byKey["top_level_battery"]?.summary,
                    icon = Icons.Rounded.BatteryAlert,
                ) { state.onItemClick("top_level_battery") },
            )
        }
        if (phone?.storageLow == true) {
            add(
                HomeNeed(
                    title = stringResource(com.android.internal.R.string.low_internal_storage_view_title),
                    summary = byKey["top_level_storage"]?.summary,
                    icon = Icons.Rounded.Storage,
                ) { state.onItemClick("top_level_storage") },
            )
        }
        if (phone?.hotCharge != null) {
            add(
                HomeNeed(
                    title = stringResource(R.string.zeroone_home_hot_charge),
                    summary = phone.hotCharge,
                    icon = Icons.Rounded.DeviceThermostat,
                ) { state.onItemClick("top_level_battery") },
            )
        }
        val update = phone?.update?.available
        if (update != null && updater != null) {
            add(
                HomeNeed(
                    title = stringResource(R.string.android_version_pending_update_summary),
                    summary = "ZeroOne $update",
                    icon = Icons.Rounded.SystemUpdate,
                ) { context.open(updater) },
            )
        }
    }
}

/** Every page of Settings, each exactly once: what no group names ends up under System. */
@Composable
private fun homeGroups(
    state: ZeroOneHomeState,
    phone: PhoneNow?,
    updater: Intent?,
    configuration: Any,
): List<Pair<String, List<HomeEntry>>> {
    val context = LocalContext.current
    val hub = stringResource(R.string.zeroone_home_hub)
    val current = stringResource(R.string.zeroone_home_current)
    val pending = stringResource(R.string.android_version_pending_update_summary)
    val updates = stringResource(R.string.system_update_settings_list_item_title)
    val titles = HomeGroup.entries.map { stringResource(it.title) }

    val apps = remember(context, configuration) {
        listOfNotNull(
            HomeEntry("hub", "ZeroOne Hub", hub, HomeGlyph.Vector(Icons.Rounded.Tune)) {
                context.open(ZeroOneHubLink.intent(null))
            },
            appEntry(context, ENGINE, Icons.Rounded.Speed),
            appEntry(context, LOG, Icons.Rounded.Terminal),
        )
    }
    return remember(state.items, apps, phone?.update, titles, configuration) {
        val iconPack = hasIconPack(context)
        val left = LinkedHashMap(state.items.associateBy { it.key })
        left.remove(HUB_KEY)
        fun entry(item: LiveHomepageItem) = HomeEntry(
            key = item.key,
            title = item.title,
            summary = item.summary,
            glyph = homeGlyph(context, item, iconPack),
        ) { state.onItemClick(item.key) }
        fun take(keys: Iterable<String>) = keys.mapNotNull { left.remove(it) }.map(::entry)

        val sorted = HomeGroup.entries.map { group -> take(group.keys.asIterable()).toMutableList() }
        val last = take(LAST_KEYS)
        val system = sorted.last()
        if (updater != null && state.items.isNotEmpty()) {
            system += HomeEntry(
                key = "updates",
                title = updates,
                summary = when {
                    phone?.update?.available != null -> pending
                    phone?.update?.current == true -> current
                    else -> "ZeroOne " + SystemProperties.get("ro.zeroone.version")
                },
                glyph = HomeGlyph.Vector(Icons.Rounded.SystemUpdate),
            ) { context.open(updater) }
        }
        system += left.values.map(::entry)
        system += last
        listOf("ZeroOne" to apps) + titles.zip(sorted).filter { it.second.isNotEmpty() }
    }
}

@Composable
private fun EntryRow(entry: HomeEntry) {
    val glyph = entry.glyph
    ZeroOneRow(
        title = entry.title,
        summary = entry.summary,
        icon = (glyph as? HomeGlyph.Vector)?.icon,
        painter = (glyph as? HomeGlyph.Tinted)?.let { remember(it) { BitmapPainter(it.bitmap) } },
        leading = (glyph as? HomeGlyph.Picture)?.let { { RowBadge(null, picture = it.bitmap) } },
        onClick = entry.onClick,
    )
}

@Composable
private fun SuggestionRow(tip: HomeSuggestion) {
    SegmentedColumn {
        ZeroOneRow(
            title = tip.title,
            summary = tip.summary,
            icon = Icons.Rounded.AutoAwesome,
            trailing = tip.onDismiss?.let { dismiss ->
                {
                    IconButton(onClick = dismiss) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.suggestion_button_close),
                        )
                    }
                }
            },
            onClick = tip.onOpen,
        )
    }
}

/** The same pages as tiles, for those who look for a shape rather than for a word. */
@Composable
private fun TileGroup(title: String, entries: List<HomeEntry>) {
    val columns = if (LocalConfiguration.current.screenWidthDp >= 600) 3 else 2
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(title)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            entries.chunked(columns).forEachIndexed { row, tiles ->
                Row(
                    modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tiles.forEachIndexed { column, entry ->
                        EntryTile(entry, row * columns + column, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(columns - tiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun EntryTile(entry: HomeEntry, turn: Int, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val haptic = rememberHaptic()
    val animate = LocalAnimationsEnabled.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 44.dp else 28.dp,
        animationSpec = expressiveSpring(animate, Spring.DampingRatioMediumBouncy),
        label = "tile_corner",
    )
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(rememberGrounds().row)
            .clickable(interactionSource = source, indication = null, role = Role.Button) {
                haptic(Haptic.CLICK)
                entry.onClick()
            }
            .graphicsLayer { alpha = if (pressed) 0.72f else 1f }
            .defaultMinSize(minHeight = 132.dp)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        when (val glyph = entry.glyph) {
            is HomeGlyph.Vector -> RowBadge(glyph.icon, size = 46.dp, turn = turn)
            is HomeGlyph.Tinted ->
                RowBadge(null, remember(glyph) { BitmapPainter(glyph.bitmap) }, size = 46.dp, turn = turn)
            is HomeGlyph.Picture -> RowBadge(null, size = 46.dp, turn = turn, picture = glyph.bitmap)
        }
        Column(Modifier.padding(top = 16.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            if (!entry.summary.isNullOrBlank()) {
                Text(
                    entry.summary,
                    style = rowSummaryStyle(),
                    color = colors.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Search waits at the lower edge, where the thumb is. */
@Composable
private fun SearchPill(onSearch: () -> Unit) {
    val grounds = rememberGrounds()
    val colors = MaterialTheme.colorScheme
    val haptic = rememberHaptic()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0f to grounds.page.copy(alpha = 0f),
                    0.6f to grounds.page.copy(alpha = 0.94f),
                    1f to grounds.page,
                ),
            )
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, top = 22.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            onClick = {
                haptic(Haptic.CLICK)
                onSearch()
            },
            shape = RoundedCornerShape(29.dp),
            color = grounds.row,
            contentColor = colors.onSurfaceVariant,
            shadowElevation = 8.dp,
            modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.defaultMinSize(minHeight = 58.dp).padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(
                    stringResource(R.string.homepage_search),
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
