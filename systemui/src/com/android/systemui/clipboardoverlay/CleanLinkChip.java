/*
 * SPDX-FileCopyrightText: 2026 ASCP OS
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.clipboardoverlay;

import android.content.ClipboardManager;
import android.content.Context;

import com.android.internal.linkcleaner.LinkCleaner;
import com.android.systemui.res.R;
import com.android.systemui.screenshot.TimeoutHandler;

import java.util.concurrent.Executor;
import java.util.function.Supplier;

/** The button next to copied text that copies its links again, without the tracking codes. */
final class CleanLinkChip {

    private CleanLinkChip() {
    }

    /** Shows the button if the text has a link. {@code shown} is what the overlay shows now. */
    static void offer(ClipboardOverlayView view, ClipboardModel model,
            Supplier<ClipboardModel> shown, Context userContext, Executor background,
            TimeoutHandler timeout) {
        if (model.getType() != ClipboardModel.Type.TEXT || model.isSensitive()
                || model.isRemote()) {
            return;
        }
        background.execute(() -> {
            if (!LinkCleaner.canCleanClip(userContext, model.getClipData())) {
                return;
            }
            view.post(() -> {
                if (!model.equals(shown.get())) {
                    return;
                }
                final Context context = view.getContext();
                view.setCleanLinkChip(context.getString(R.string.clipboard_clean_link),
                        context.getDrawable(R.drawable.ic_clipboard_clean_link), () -> {
                            timeout.resetTimeout();
                            // What was copied has the same time until the cleaned link replaces it,
                            // so a second tap does nothing
                            LinkCleaner.copyClean(userContext,
                                    userContext.getSystemService(ClipboardManager.class),
                                    model.getText(), () -> { });
                        });
            });
        });
    }
}
