/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.app.ActionBar
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import com.android.settings.R

/** For fragments whose page has a bar of its own and is drawn up to the edges of the window. */
object ZeroOneFullPage {

    /** Takes the bar and the padding away that the activity puts around its fragments. */
    @JvmStatic
    fun claim(activity: Activity) {
        activity.findViewById<View>(R.id.app_bar)?.visibility = View.GONE
        // It would keep the page clear of the system bars, which the page does by itself
        activity.findViewById<View>(R.id.content_parent)?.fitsSystemWindows = false
        activity.findViewById<View>(R.id.content_frame)?.let { frame ->
            (frame.layoutParams as? CoordinatorLayout.LayoutParams)?.let { params ->
                params.behavior = null
                frame.layoutParams = params
            }
        }
        activity.findViewById<View>(android.R.id.content)?.let { content ->
            ViewCompat.setOnApplyWindowInsetsListener(content) { view, insets ->
                view.setPadding(0, 0, 0, 0)
                insets
            }
            ViewCompat.requestApplyInsets(content)
        }
    }
}

private fun Context.activity(): ComponentActivity? {
    var context: Context? = this
    while (context is ContextWrapper) {
        if (context is ComponentActivity) return context
        context = context.baseContext
    }
    return null
}

/** The way back, or null where the list beside the page is the way, as in two panes. */
@Composable
internal fun rememberWayBack(): (() -> Unit)? {
    val context = LocalContext.current
    return remember(context) {
        val activity = context.activity() ?: return@remember null
        val options = activity.actionBar?.displayOptions ?: ActionBar.DISPLAY_HOME_AS_UP
        if (options and ActionBar.DISPLAY_HOME_AS_UP == 0) return@remember null
        { activity.onBackPressedDispatcher.onBackPressed() }
    }
}
