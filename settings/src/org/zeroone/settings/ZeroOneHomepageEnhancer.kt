/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import com.android.settings.R
import com.android.settings.activityembedding.ActivityEmbeddingUtils
import com.android.settings.homepage.SettingsHomepageActivity
import com.android.settings.homepage.TopLevelSettings

/**
 * Puts [ZeroOneHome] over Settings' own home page. The page below stays alive without being shown:
 * its controllers fill the rows with their summaries, and a tap is passed on to its preferences.
 *
 * Beside a second pane, on a tablet or an open foldable, Settings' own list is shown instead,
 * because it marks the page that is open.
 */
object ZeroOneHomepageEnhancer {

    /** Whether our page is in front, up to the edges of the window. */
    @JvmStatic
    fun ownsWindow(activity: Activity): Boolean = !ActivityEmbeddingUtils.isAlreadyEmbedded(activity)

    @JvmStatic
    fun attach(activity: SettingsHomepageActivity) {
        val root = activity.findViewById<ViewGroup>(R.id.settings_homepage_container) ?: return
        if (root.findViewById<View>(R.id.zeroone_home) != null) return
        val state = ZeroOneHomeState()
        // SearchFeatureProvider has set the bar up, or left it alone when there is no search
        activity.findViewById<View>(R.id.search_action_bar)?.takeIf { it.hasOnClickListeners() }?.let { bar ->
            state.onSearch = { bar.callOnClick() }
        }
        val home = ComposeView(activity).apply {
            id = R.id.zeroone_home
            setTag(R.id.zeroone_tag_home_state, state)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent { ZeroOneHome(state) }
        }
        root.addView(
            home,
            CoordinatorLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        updateMode(activity)
    }

    /** Shows our page or Settings' own list, whichever suits the window now. */
    @JvmStatic
    fun updateMode(activity: SettingsHomepageActivity) {
        val home = activity.findViewById<View>(R.id.zeroone_home) ?: return
        val owns = ownsWindow(activity)
        if (home.isVisible == owns && home.isAttachedToWindow) return
        home.isVisible = owns
        activity.findViewById<View>(R.id.main_content_scrollable_container)?.isVisible = !owns
        activity.findViewById<View>(R.id.app_bar)?.isVisible = !owns
        activity.findViewById<View>(android.R.id.content)?.let(ViewCompat::requestApplyInsets)
    }

    @JvmStatic
    fun onPreferencesChanged(activity: SettingsHomepageActivity, fragment: TopLevelSettings) {
        val state = stateOf(activity) ?: return
        updateMode(activity)
        val placeholder = activity.getString(R.string.summary_placeholder)
        state.onItemClick = { key -> fragment.triggerHomepagePreferenceClick(key) }
        state.items = fragment.collectVisibleHomepagePreferences().mapNotNull { preference ->
            val key = preference.key ?: return@mapNotNull null
            val title = preference.title?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            LiveHomepageItem(
                key = key,
                title = title,
                summary = preference.summary?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() && it != placeholder },
                icon = preference.icon,
            )
        }
    }

    /** The tip of this visit, or null when there is none or it was put away. */
    @JvmStatic
    fun onSuggestion(activity: Activity?, suggestion: HomeSuggestion?) {
        stateOf(activity ?: return)?.suggestion = suggestion
    }

    private fun stateOf(activity: Activity): ZeroOneHomeState? =
        activity.findViewById<View>(R.id.zeroone_home)?.getTag(R.id.zeroone_tag_home_state) as? ZeroOneHomeState
}
