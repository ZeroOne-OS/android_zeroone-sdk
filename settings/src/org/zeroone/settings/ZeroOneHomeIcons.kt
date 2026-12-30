/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.content.res.ThemeEngine
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import android.provider.Settings
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Help
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TabletAndroid
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.core.graphics.createBitmap
import com.android.settingslib.widget.AdaptiveIcon

/** The icon of a page Settings always has: our drawing of it, and its names in icon packs. */
private class HomeIcon(val icon: ImageVector, vararg val themed: String)

private val HOME_ICONS = mapOf(
    "top_level_network" to HomeIcon(Icons.Rounded.Wifi, "ic_settings_wireless", "ic_wifi_signal_4"),
    "top_level_connected_devices" to HomeIcon(Icons.Rounded.DevicesOther, "ic_devices_other"),
    "top_level_display" to HomeIcon(Icons.Rounded.Brightness6, "ic_settings_display"),
    "top_level_sound" to HomeIcon(Icons.AutoMirrored.Rounded.VolumeUp, "ic_volume_up"),
    "top_level_battery" to HomeIcon(Icons.Rounded.BatteryFull, "ic_settings_battery"),
    "top_level_storage" to HomeIcon(Icons.Rounded.Storage, "ic_storage"),
    "top_level_apps" to HomeIcon(Icons.Rounded.Apps, "ic_apps"),
    "top_level_notifications" to HomeIcon(Icons.Rounded.Notifications, "ic_notifications"),
    "top_level_priority_modes" to HomeIcon(Icons.Rounded.DoNotDisturbOn, "ic_zen_priority_modes"),
    "top_level_wallpaper" to HomeIcon(Icons.Rounded.Wallpaper, "ic_settings_wallpaper"),
    "top_level_communal" to HomeIcon(Icons.Rounded.TabletAndroid, "ia_settings_communal"),
    "top_level_accessibility" to HomeIcon(Icons.Rounded.AccessibilityNew, "ic_settings_accessibility"),
    "top_level_safety_center" to HomeIcon(Icons.Rounded.Shield, "ic_settings_safety_center"),
    "top_level_security" to HomeIcon(Icons.Rounded.Shield, "ic_settings_security"),
    "top_level_privacy" to HomeIcon(Icons.Rounded.Visibility, "ic_settings_privacy"),
    "top_level_location" to HomeIcon(Icons.Rounded.LocationOn, "ic_settings_location"),
    "top_level_accounts" to HomeIcon(Icons.Rounded.Key, "ic_settings_passwords"),
    "top_level_accounts_and_backup" to
        HomeIcon(Icons.Rounded.AccountCircle, "ic_settings_accounts_and_backup"),
    "top_level_supervision" to HomeIcon(Icons.Rounded.FamilyRestroom, "ic_account_child_invert"),
    "top_level_emergency" to HomeIcon(Icons.Rounded.Emergency, "ic_settings_emergency"),
    "top_level_system" to HomeIcon(Icons.Rounded.Info, "ic_settings_system_dashboard"),
    "top_level_support" to HomeIcon(Icons.AutoMirrored.Rounded.Help, "ic_help"),
    "top_level_about_device" to HomeIcon(Icons.Rounded.Smartphone, "ic_settings_about_device"),
)

/** How a row of the home page is drawn: a tinted glyph, or a picture that keeps its colors. */
sealed interface HomeGlyph {
    class Vector(val icon: ImageVector) : HomeGlyph
    class Tinted(val bitmap: ImageBitmap) : HomeGlyph
    class Picture(val bitmap: ImageBitmap) : HomeGlyph
}

/** Whether the user has chosen icons other than ours, in the Hub or with an overlay. */
internal fun hasIconPack(context: Context): Boolean {
    fun secure(key: String) =
        runCatching { Settings.Secure.getString(context.contentResolver, key) }.getOrNull().orEmpty()
    val overlays = secure(Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES)
    val engine = secure("theme_engine_data")
    return "icon_pack." in overlays || "systemThemeIcons" in engine ||
        "\"android\"" in engine || "\"systemui\"" in engine
}

private fun themedIcon(context: Context, names: Array<out String>): ImageBitmap? {
    val engine = runCatching { ThemeEngine.getInstance(context) }.getOrNull()
    for (name in names) {
        val drawable = runCatching { engine?.getSystemThemeIconDrawable(name) }.getOrNull()
            ?: runCatching {
                // An overlay replaces the drawable of this app under the same name
                context.resources.getIdentifier(name, "drawable", context.packageName)
                    .takeIf { it != 0 }?.let(context::getDrawable)
            }.getOrNull()
        drawable?.render()?.let { return it }
    }
    return null
}

/** Drawn at its own size and scaled as a whole: layers with a fixed size do not follow the bounds. */
private fun Drawable.render(size: Int = 160): ImageBitmap? = runCatching {
    val copy = constantState?.newDrawable()?.mutate() ?: this
    val width = intrinsicWidth.takeIf { it > 0 } ?: size
    val height = intrinsicHeight.takeIf { it > 0 } ?: size
    val scale = size / maxOf(width, height).toFloat()
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    canvas.translate((size - width * scale) / 2f, (size - height * scale) / 2f)
    canvas.scale(scale, scale)
    copy.setBounds(0, 0, width, height)
    copy.draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()

/** Both layers up to the edges, without the mask of the launcher: the badge gives the shape. */
private fun AdaptiveIconDrawable.renderFull(size: Int = 160): ImageBitmap? = runCatching {
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val extra = (size * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
    listOfNotNull(background, foreground).forEach { layer ->
        val copy = layer.constantState?.newDrawable()?.mutate() ?: layer
        copy.setBounds(-extra, -extra, size + extra, size + extra)
        copy.draw(canvas)
    }
    bitmap.asImageBitmap()
}.getOrNull()

/** The glyph for a row; pages that other apps add to Settings bring their own icon. */
internal fun homeGlyph(context: Context, item: LiveHomepageItem, iconPack: Boolean): HomeGlyph {
    val known = HOME_ICONS[item.key]
    if (known != null) {
        val themed = if (iconPack) themedIcon(context, known.themed) else null
        return if (themed != null) HomeGlyph.Tinted(themed) else HomeGlyph.Vector(known.icon)
    }
    if ("wellbeing" in item.key) return HomeGlyph.Vector(Icons.Rounded.SelfImprovement)
    val own = item.icon
    return when (own) {
        null -> null
        // Settings has put the glyph of the app on a ground of its own color; ours takes its place
        is AdaptiveIcon -> own.getDrawable(1)?.render()?.let(HomeGlyph::Tinted)
        is AdaptiveIconDrawable ->
            own.monochrome?.render()?.let(HomeGlyph::Tinted) ?: own.renderFull()?.let(HomeGlyph::Picture)
        // The photo of the account
        is LayerDrawable, is BitmapDrawable -> own.render()?.let(HomeGlyph::Picture)
        else -> own.render()?.let(HomeGlyph::Tinted)
    } ?: HomeGlyph.Vector(Icons.Rounded.Info)
}
