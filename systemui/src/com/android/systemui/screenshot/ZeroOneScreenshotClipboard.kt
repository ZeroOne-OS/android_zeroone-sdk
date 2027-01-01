/*
 * SPDX-FileCopyrightText: 2026 grepfox
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.screenshot

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Bitmap.CompressFormat
import android.net.Uri
import android.os.PersistableBundle
import android.os.UserHandle
import android.util.Log
import android.widget.Toast
import androidx.core.content.FileProvider
import com.android.settingslib.utils.ThreadUtils
import com.android.systemui.clipboardoverlay.ClipboardOverlaySuppressionControllerImpl.Companion.EXTRA_SUPPRESS_OVERLAY
import com.android.systemui.res.R
import java.io.File
import java.util.UUID
import java.util.concurrent.Executor
import java.util.function.Consumer

/** Keeps a screenshot in the cache and the clipboard instead of the storage. */
object ZeroOneScreenshotClipboard {
    private const val TAG = "ZeroOneScreenshotClip"
    private const val DIRECTORY = "screenshot"
    private const val AUTHORITY = "com.android.systemui.fileprovider"

    /**
     * Copies the image. Only the last one is kept in the cache: it is the one that the clipboard
     * has.
     */
    fun copy(
        context: Context,
        bitmap: Bitmap,
        requestId: UUID,
        background: Executor,
        main: Executor,
        finisher: Consumer<Uri?>,
        onResult: Consumer<ImageExporter.Result>,
    ) {
        background.execute {
            val now = System.currentTimeMillis()
            val result =
                runCatching {
                        val directory = File(context.cacheDir, DIRECTORY)
                        directory.mkdirs()
                        directory.listFiles()?.forEach { it.delete() }
                        val file = File(directory, "Screenshot_$now.png")
                        file.outputStream().use { bitmap.compress(CompressFormat.PNG, 100, it) }
                        val uri = FileProvider.getUriForFile(context, AUTHORITY, file)
                        val clip = ClipData.newUri(context.contentResolver, "Screenshot", uri)
                        clip.description.extras =
                            PersistableBundle().apply { putBoolean(EXTRA_SUPPRESS_OVERLAY, true) }
                        val user = UserHandle.of(ActivityManager.getCurrentUser())
                        context
                            .createContextAsUser(user, 0)
                            .getSystemService(ClipboardManager::class.java)!!
                            .setPrimaryClip(clip)
                        ImageExporter.Result().also {
                            it.uri = uri
                            it.requestId = requestId
                            it.fileName = file.name
                            it.timestamp = now
                            it.format = CompressFormat.PNG
                        }
                    }
                    .onFailure { Log.e(TAG, "Cannot copy the screenshot", it) }
                    .getOrNull()
            main.execute {
                result?.let { onResult.accept(it) }
                finisher.accept(result?.uri)
            }
        }
    }

    /** Saves a screenshot that was only copied, like any other one. */
    fun save(context: Context, screenshot: ScreenshotData) {
        val bitmap = screenshot.bitmap ?: return
        val exporter = ImageExporter(context.contentResolver)
        ZeroOneScreenshotOptions.applyFormat(context, exporter)
        val saved =
            exporter.export(
                ThreadUtils.getBackgroundExecutor(),
                UUID.randomUUID(),
                bitmap,
                screenshot.userHandle,
                screenshot.displayId,
                null,
            )
        saved.addListener(
            {
                val done = runCatching { saved.get() }
                done.onFailure { Log.e(TAG, "Cannot save the screenshot", it) }
                val text =
                    if (done.isSuccess) R.string.screenshot_saved_title
                    else R.string.screenshot_failed_to_save_text
                Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
            },
            context.mainExecutor,
        )
    }
}
