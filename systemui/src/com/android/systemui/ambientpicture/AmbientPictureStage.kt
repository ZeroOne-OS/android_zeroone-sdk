/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.ambientpicture

import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.positionInWindow

/**
 * Where the picture of the always-on display meets the window of the lock screen. The window can be
 * there before the picture or after it, and it can be made anew, so each side only leaves here what
 * it has. All of this happens on the main thread.
 */
object AmbientPictureStage {
    private var container: ViewGroup? = null
    private var view: View? = null
    /** How much of the clock of the lock screen has made room for the picture: 0-1. */
    private val clockGone = mutableFloatStateOf(0f)
    /** Where the digits of the picture end in the window, in pixels. */
    private val digitsBottom = mutableFloatStateOf(0f)

    /** The cover of an album is shown behind the lock screen. */
    internal var hasMediaArt = false
        private set

    internal var onMediaArtChanged: (() -> Unit)? = null

    /** The window is ready for the picture. */
    fun setContainer(newContainer: ViewGroup) {
        container = newContainer
        attach()
    }

    /** The window has gone. There may be another one already. */
    fun releaseContainer(oldContainer: ViewGroup) {
        view?.let { if (it.parent === oldContainer) oldContainer.removeView(it) }
        if (container === oldContainer) container = null
    }

    internal fun setView(newView: View) {
        view = newView
        attach()
    }

    private fun attach() {
        val parent = container ?: return
        val child = view ?: return
        (child.parent as? ViewGroup)?.removeView(child)
        parent.addView(child, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
    }

    fun setMediaArtShown(shown: Boolean) {
        if (hasMediaArt == shown) return
        hasMediaArt = shown
        onMediaArtChanged?.invoke()
    }

    /** The picture tells the time itself, so the clock of the lock screen makes room for it. */
    internal fun setClock(gone: Float, bottom: Float) {
        clockGone.floatValue = gone
        digitsBottom.floatValue = bottom
    }

    /** For the clock of the lock screen, which fades out while the picture is a clock. */
    fun Modifier.givesWayToAmbientPicture(): Modifier = graphicsLayer {
        alpha = 1f - clockGone.floatValue
    }

    /** For what stands under the clock. It goes below the digits of the picture while they show. */
    fun Modifier.staysBelowAmbientPicture(): Modifier = layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            val top = coordinates?.takeIf { it.isAttached }?.positionInWindow()?.y
            placeable.placeWithLayer(0, 0) {
                val gone = clockGone.floatValue
                translationY =
                    if (top == null || gone == 0f) 0f
                    else (digitsBottom.floatValue + GAP_DP * density - top).coerceAtLeast(0f) * gone
            }
        }
    }

    private const val GAP_DP = 18
}
