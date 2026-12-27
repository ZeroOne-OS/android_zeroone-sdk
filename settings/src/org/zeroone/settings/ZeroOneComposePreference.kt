/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package org.zeroone.settings

import android.content.Context
import android.util.AttributeSet
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.preference.Preference
import androidx.preference.PreferenceViewHolder
import com.android.settings.R
import com.android.settingslib.widget.GroupSectionDividerMixin
import com.android.settingslib.widget.NormalPaddingMixin
import org.zeroone.support.expressive.ZeroOneExpressiveTheme

/**
 * A place in a list of preferences that is drawn by composables. It is as wide as the list and has
 * neither ground nor padding of its own.
 */
abstract class ZeroOneComposePreference(context: Context, attrs: AttributeSet? = null) :
    Preference(context, attrs), GroupSectionDividerMixin, NormalPaddingMixin {

    init {
        layoutResource = R.layout.zeroone_compose_preference
        isSelectable = false
    }

    @Composable
    protected abstract fun Content()

    override fun onBindViewHolder(holder: PreferenceViewHolder) {
        super.onBindViewHolder(holder)
        holder.showComposable { Content() }
    }
}

/** Shows [content] in a row that is laid out by zeroone_compose_preference. */
internal fun PreferenceViewHolder.showComposable(content: @Composable () -> Unit) {
    itemView.background = null
    itemView.setPadding(0, 0, 0, 0)
    (itemView as? ComposeView)?.setContent { ZeroOneExpressiveTheme { content() } }
}
