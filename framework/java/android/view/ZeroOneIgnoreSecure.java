/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package android.view;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.provider.Settings;

import java.util.ArrayList;

/**
 * Refreshes the windows of the app when the choice to ignore FLAG_SECURE changes.
 * @hide
 */
final class ZeroOneIgnoreSecure {
    private ZeroOneIgnoreSecure() {
    }

    /**
     * Static observer for WINDOW_IGNORE_SECURE setting changes.
     * When the setting changes, all windows are refreshed to apply the new secure flag behavior.
     */
    private static ContentObserver sIgnoreSecureObserver;
    private static boolean sObserverRegistered = false;

    /**
     * Register a ContentObserver for WINDOW_IGNORE_SECURE setting changes.
     * When the setting changes, all windows are refreshed to apply the new secure flag behavior.
     * 
     * @param context The context to register the observer with
     */
    static void registerIgnoreSecureObserver(Context context) {
        if (sObserverRegistered) {
            return;
        }

        sIgnoreSecureObserver = new ContentObserver(new Handler(context.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                super.onChange(selfChange);
                refreshAllWindows();
            }
        };

        context.getContentResolver().registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.WINDOW_IGNORE_SECURE),
                false, sIgnoreSecureObserver);
        sObserverRegistered = true;
    }

    /**
     * Force refresh of all windows to apply the current WINDOW_IGNORE_SECURE setting.
     * This is called when the setting changes to ensure all windows respect the new behavior.
     */
    private static void refreshAllWindows() {
        // Get all window views and force a layout parameter update
        try {
            WindowManagerGlobal global = WindowManagerGlobal.getInstance();
            ArrayList<View> windowViews = global.getWindowViews();

            for (View view : windowViews) {
                if (view != null && view.getLayoutParams() instanceof WindowManager.LayoutParams) {
                    WindowManager.LayoutParams params = (WindowManager.LayoutParams) view.getLayoutParams();
                    // Force a no-op update to trigger dispatchWindowAttributesChanged
                    global.updateViewLayout(view, params);
                }
            }
        } catch (Exception e) {
            // Ignore exceptions during refresh - this is a best-effort operation
        }
    }
}
