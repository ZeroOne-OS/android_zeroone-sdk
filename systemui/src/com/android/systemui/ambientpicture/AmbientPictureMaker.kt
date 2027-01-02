/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.ambientpicture

import android.content.Context
import android.util.Size
import com.android.internal.graphics.AmbientLook
import com.android.internal.graphics.AmbientPhoto
import com.android.internal.graphics.AmbientPicture

/** Makes the [AmbientPicture], and keeps it until something about it changes. */
internal class AmbientPictureMaker(private val context: Context) {
    /** Everything the picture depends on. */
    private class Recipe(
        val look: AmbientLook,
        val photo: Int,
        val subject: Long,
        val accent: Int,
        val size: Size,
    ) {
        fun isGoodFor(other: Recipe): Boolean =
            !other.look.needsNewPicture(look) &&
                photo == other.photo &&
                subject == other.subject &&
                accent == other.accent &&
                size == other.size
    }

    private var recipe: Recipe? = null
    private var picture: AmbientPicture? = null

    /**
     * Takes a moment if there is something new to make, so not for the main thread.
     *
     * @return null when there is no photo, as with a live wallpaper
     */
    @Synchronized
    fun get(look: AmbientLook, accent: Int, screen: Size): AmbientPicture? {
        val wanted =
            Recipe(
                look,
                AmbientPhoto.getId(context, look.source),
                AmbientPhoto.getSubjectVersion(context, look),
                accent,
                screen,
            )
        if (recipe?.isGoodFor(wanted) == true) return picture
        // They are large, so the old one goes first
        forget()
        val width = AmbientPhoto.getWidth(screen.width)
        val height = screen.height * width / screen.width
        val photo = AmbientPhoto.read(context, look.source, width, height)
        if (photo != null) {
            val subject = AmbientPhoto.readSubject(context, look, width, height)
            picture = AmbientPicture.make(look, photo, subject, accent, width, height)
            photo.recycle()
            subject?.recycle()
        }
        recipe = wanted
        return picture
    }

    @Synchronized
    fun forget() {
        recipe = null
        picture = null
    }
}
