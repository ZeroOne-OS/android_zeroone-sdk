/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toolbar
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.core.view.children
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.android.settings.R
import com.android.settings.core.SettingsBaseActivity
import com.android.settingslib.widget.theme.R as ThemeR
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.CollapsingToolbarLayout
import org.zeroone.support.expressive.ZeroOneStyle
import org.zeroone.support.expressive.fieldColors

/** The colors our look gives to views; the same ones its composables use. */
internal class PagePaint(private val context: Context) {
    val expressive = ZeroOneStyle.read(context) == ZeroOneStyle.EXPRESSIVE

    @ColorInt val page = color(R.color.zeroone_page)
    @ColorInt val row = color(R.color.zeroone_row)
    @ColorInt val ink = color(ThemeR.color.settingslib_materialColorOnSurface)
    @ColorInt val accent = color(ThemeR.color.settingslib_materialColorPrimary)

    private val onSystemColor = fieldColors(
        container = Color(color(ThemeR.color.settingslib_materialColorPrimaryContainer)),
        content = Color(color(ThemeR.color.settingslib_materialColorOnPrimaryContainer)),
        accent = Color(accent),
        dark = context.resources.configuration.isNightModeActive,
    )
    @ColorInt val field = onSystemColor.container.toArgb()
    @ColorInt val onField = onSystemColor.content.toArgb()

    @ColorInt
    fun color(@ColorRes id: Int): Int = ContextCompat.getColor(context, id)
}

/**
 * Gives the bar above the pages of Settings the look chosen in the Hub: a field of color that the
 * page goes on from ([SlashDecoration]), or the plain ground with a round back button.
 */
object ZeroOneSubPageStyler {

    @JvmStatic
    fun attach(
        activity: SettingsBaseActivity,
        toolbar: Toolbar?,
        collapsingToolbar: CollapsingToolbarLayout?,
        appBarLayout: AppBarLayout?,
    ) {
        val paint = PagePaint(activity)
        followStyle(activity, paint.expressive)

        // Without the collapsing layout the bar is part of a second pane and stays plain
        val field = !paint.expressive && collapsingToolbar != null && appBarLayout != null
        val density = activity.resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }
        collapsingToolbar?.apply {
            setExpandedTitleTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
            setCollapsedTitleTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD))
            expandedTitleMarginStart = dp(20)
            expandedTitleMarginEnd = dp(20)
            expandedTitleMarginBottom = dp(16)
            setContentScrimColor(if (field) paint.field else paint.page)
            if (field) {
                setExpandedTitleColor(paint.onField)
                setCollapsedTitleTextColor(paint.onField)
            }
        }
        appBarLayout?.elevation = 0f
        if (field) {
            appBarLayout!!.setBackgroundColor(paint.field)
            appBarLayout.setTag(R.id.zeroone_tag_field, true)
            // The activity keeps its content clear of the status bar with a padding
            activity.findViewById<View>(android.R.id.content)?.let { content ->
                content.background = TopBand(content, paint.field, content.background)
            }
            // The theme cannot tell: the field may be bright in the dark theme
            val window = activity.window
            WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars =
                ColorUtils.calculateLuminance(paint.onField) < ColorUtils.calculateLuminance(paint.field)
        }
        if (toolbar != null) styleNavigationButton(activity, toolbar, paint, field)
    }

    /** A page that was opened before the other look was chosen takes it on when one comes back. */
    private fun followStyle(activity: SettingsBaseActivity, expressive: Boolean) {
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onResume(owner: LifecycleOwner) {
                    if ((ZeroOneStyle.read(activity) == ZeroOneStyle.EXPRESSIVE) != expressive) {
                        activity.recreate()
                    }
                }
            },
        )
    }

    /** The button is only there once the action bar is set up, after the views are created. */
    private fun styleNavigationButton(
        activity: SettingsBaseActivity,
        toolbar: Toolbar,
        paint: PagePaint,
        field: Boolean,
    ) {
        val listener = object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                val button = toolbar.children.firstOrNull { it is ImageButton } as? ImageButton ?: return
                style(activity, button, paint, field)
                if (toolbar.viewTreeObserver.isAlive) toolbar.viewTreeObserver.removeOnGlobalLayoutListener(this)
            }
        }
        toolbar.viewTreeObserver.addOnGlobalLayoutListener(listener)
    }

    private fun style(context: Context, button: ImageButton, paint: PagePaint, field: Boolean) {
        if (button.getTag(R.id.zeroone_tag_nav_styled) == true) return
        button.setTag(R.id.zeroone_tag_nav_styled, true)
        // SettingsLib's drawable holds a filled circle of its own that a tint would turn into a dot
        button.setImageResource(R.drawable.ic_arrow_back)
        button.imageTintList = ColorStateList.valueOf(if (field) paint.onField else paint.ink)
        button.scaleType = ImageView.ScaleType.CENTER_INSIDE
        if (field) {
            val ripple = TypedValue()
            context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
            button.setBackgroundResource(ripple.resourceId)
        } else {
            button.setBackgroundResource(R.drawable.zeroone_circle_nav_bg)
        }
        val density = context.resources.displayMetrics.density
        val size = (48 * density).toInt()
        val pad = (12 * density).toInt()
        button.minimumWidth = size
        button.minimumHeight = size
        button.setPadding(pad, pad, pad, pad)
        (button.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
            params.width = size
            params.height = size
            params.marginStart = (8 * density).toInt()
            params.marginEnd = (4 * density).toInt()
            button.layoutParams = params
        }
    }

    /** Colors what is behind the status bar: the padding on top of [view]. */
    private class TopBand(
        private val view: View,
        @ColorInt color: Int,
        private val below: Drawable?,
    ) : Drawable() {
        private val paint = Paint().apply { this.color = color }

        override fun draw(canvas: Canvas) {
            below?.let {
                it.bounds = bounds
                it.draw(canvas)
            }
            canvas.drawRect(0f, 0f, bounds.width().toFloat(), view.paddingTop.toFloat(), paint)
        }

        override fun setAlpha(alpha: Int) = Unit

        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }
}
