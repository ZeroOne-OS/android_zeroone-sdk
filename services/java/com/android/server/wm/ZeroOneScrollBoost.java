/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import static android.view.Display.DEFAULT_DISPLAY;
import static android.view.Display.INVALID_DISPLAY;

import android.app.ActivityManager;
import android.app.ActivityTaskManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.hardware.display.DisplayManager;
import android.os.SystemProperties;
import android.util.BoostFramework;
import android.util.Slog;
import android.view.Display;

import com.android.internal.os.BackgroundThread;

/** What Qualcomm's perf service is told about scrolling and the refresh rate. */
final class ZeroOneScrollBoost {
    private static final String TAG = "ZeroOneScrollBoost";

    private final Context mContext;

    ZeroOneScrollBoost(Context context) {
        mContext = context;
        final BoostFramework perf = new BoostFramework();
        SCROLL_BOOST_SS_ENABLE = Boolean.parseBoolean(
                perf.perfGetProp("vendor.perf.gestureflingboost.enable", "false"));
        SILKY_SCROLLS_ENABLE = Boolean.parseBoolean(
                perf.perfGetProp("ro.vendor.perf.ss", "false"));
        SILKY_SCROLLS_LITE_ENABLE = Boolean.parseBoolean(
                perf.perfGetProp("ro.vendor.perf.silkyscrolls_lite", "false"));
        isLowRAM = SystemProperties.getBoolean("ro.config.low_ram", false);
    }

    /** Call for the default display once the system is ready. */
    void startFpsUpdates() {
        if (mPerfFps != null) {
            return;
        }
        mPerfFps = new BoostFramework();
        final DisplayManager dm = mContext.getSystemService(DisplayManager.class);
        if (dm != null) {
            // Render rate changes, and mode switches between rates of the same size, are
            // refresh rate events, not basic display changes, so ask for those explicitly.
            // The hint is a binder call to the perf HAL: keep it off the window manager and
            // UI threads.
            dm.registerDisplayListener(mPerfFpsListener, BackgroundThread.getHandler(),
                    DisplayManager.EVENT_TYPE_DISPLAY_CHANGED
                            | DisplayManager.EVENT_TYPE_DISPLAY_REFRESH_RATE);
        }
        BackgroundThread.getHandler().post(this::notifyPerfFps);
    }

    void onScreenTurnedOn() {
        if (mPerfFps != null) {
            // Send the rate again even if unchanged, in case the perf HAL missed it (it was not
            // up yet at boot, or restarted); perfd ignores an update to the rate it already has.
            BackgroundThread.getHandler().post(() -> {
                mPerfFpsSent = 0;
                notifyPerfFps();
            });
        }
    }

    /** A list was flung, in a direction of {@link BoostFramework.Scroll}. */
    void onFling(int duration, int direction) {
        String currentPackage = getAppPackageName();
        if (currentPackage == null) {
            Slog.e(TAG, "Error: package name null");
            return;
        }
        String currentActivity = getScrollHintName(currentPackage);
        if (currentActivity == null) {
            Slog.e(TAG, "Error: activity name null");
            return;
        }
        if (SCROLL_BOOST_SS_ENABLE) {
            if (mPerfBoostFling == null) {
                mPerfBoostFling = new BoostFramework();
            }
            boolean isGame = isTopAppGame(currentPackage, mPerfBoostFling);
            if (!isGame) {
                if (mPerfBoostFling.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
                    mPerfBoostFling.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
                        mPerfBoostFling.perfHint(BoostFramework.VENDOR_HINT_SCROLL_BOOST,
                         currentPackage, duration + 160, direction);
                } else {
                        mPerfBoostFling.perfHint(BoostFramework.VENDOR_HINT_SCROLL_BOOST,
                        currentActivity, duration + 160, direction);
                }
           }
        }
    }

    /** A drag started or ended. */
    void onScroll(boolean started) {
        String currentPackage = getAppPackageName();
        if (currentPackage == null) {
            Slog.e(TAG, "Error: package name null");
            return;
        }
        String currentActivity = getScrollHintName(currentPackage);
        if (currentActivity == null) {
            Slog.e(TAG, "Error: activity name null");
            return;
        }
        boolean isGame;
        if (mPerfBoostDrag == null) {
            mPerfBoostDrag = new BoostFramework();
        }
        if (SCROLL_BOOST_SS_ENABLE && started) {
            if (mPerfBoostPrefling == null) {
                mPerfBoostPrefling = new BoostFramework();
            }
            isGame = isTopAppGame(currentPackage, mPerfBoostPrefling);
            if (!isGame) {
                if (mPerfBoostPrefling.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
                    mPerfBoostPrefling.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
                        mPerfBoostPrefling.perfHint(BoostFramework.VENDOR_HINT_SCROLL_BOOST,
                        currentPackage, -1, BoostFramework.Scroll.PREFILING);
                } else {
                mPerfBoostPrefling.perfHint(BoostFramework.VENDOR_HINT_SCROLL_BOOST,
                        currentActivity, -1, BoostFramework.Scroll.PREFILING);
                }
            }
        }
        isGame = isTopAppGame(currentPackage, mPerfBoostDrag);
        if (!isGame && started) {
            if (SILKY_SCROLLS_ENABLE) {
                if(mPerfBoostDrag.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
                    mPerfBoostDrag.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
                        mPerfBoostDrag.perfEvent(BoostFramework.VENDOR_HINT_DRAG_START, currentPackage);
                    } else {
                        mPerfBoostDrag.perfEvent(BoostFramework.VENDOR_HINT_DRAG_START, currentActivity);
                    }
            }
            if(mPerfBoostDrag.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
               mPerfBoostDrag.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
                    mPerfBoostDrag.perfHint(BoostFramework.VENDOR_HINT_DRAG_BOOST,
                            currentPackage, -1, 1);
            } else {
                mPerfBoostDrag.perfHint(BoostFramework.VENDOR_HINT_DRAG_BOOST,
                            currentActivity, -1, 1);
            }
        } else {
            if (!started && !isGame) {
                // The drag boost ends as the finger lifts, but what follows still
                // animates (the shade settling, a list snapping back): keep the GPU
                // floor for that with a short lock perfd times out by itself.
                if (mPerfBoostDragEnd == null) {
                    mPerfBoostDragEnd = new BoostFramework();
                }
                mPerfBoostDragEnd.perfLockAcquire(DRAG_END_BOOST_MS,
                        PERF_GPU_MIN_FREQ, DRAG_END_GPU_MIN_FREQ_MHZ);
            }
            if (SILKY_SCROLLS_ENABLE || SILKY_SCROLLS_LITE_ENABLE){
            if(mPerfBoostDrag.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
               mPerfBoostDrag.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
                    mPerfBoostDrag.perfEvent(BoostFramework.VENDOR_HINT_DRAG_END, currentPackage);
               } else {
                   mPerfBoostDrag.perfEvent(BoostFramework.VENDOR_HINT_DRAG_END, currentActivity);
               }
            } else if (mPerfBoostDrag.board_first_api_lvl >= BoostFramework.VENDOR_V_API_LEVEL) {
               mPerfBoostDrag.perfHintRelease();
            }
            mPerfBoostDrag.perfLockRelease();
        }
    }

    private final boolean SCROLL_BOOST_SS_ENABLE;
    private final boolean SILKY_SCROLLS_ENABLE;

    private final boolean SILKY_SCROLLS_LITE_ENABLE;
    private final boolean isLowRAM;

    private BoostFramework mPerfBoostDrag;
    private BoostFramework mPerfBoostFling;

    private BoostFramework mPerfBoostPrefling;

    /**
     * Perf lock held for the moments after a drag ends: GPU min frequency (MHz) for
     * DRAG_END_BOOST_MS. A direct lock rather than a VENDOR_HINT_DRAG_BOOST type, because
     * scenariod rewrites the type of every drag hint to the app's workload class, which turns
     * it into a drag boost with no timeout that nothing ever releases.
     */
    private static final int DRAG_END_BOOST_MS = 400;
    private static final int PERF_GPU_MIN_FREQ = 0x4280C000;

    private static final int DRAG_END_GPU_MIN_FREQ_MHZ = 688;
    private BoostFramework mPerfBoostDragEnd;

    /**
     * Refresh rate update for the vendor perf HAL (the hint type carries the fps). perfd picks
     * the fps specific variants of its boosts by the last rate it was sent (scenariod's
     * FpsUpdateAction, which starts at 0); without an update it keeps the default variants.
     */
    private static final int VENDOR_HINT_FPS_UPDATE = 0x00001094;
    private volatile BoostFramework mPerfFps;

    private int mPerfFpsSent;

    private final DisplayManager.DisplayListener mPerfFpsListener =
            new DisplayManager.DisplayListener() {
                @Override
                public void onDisplayAdded(int displayId) {}

                @Override
                public void onDisplayRemoved(int displayId) {}

                @Override
                public void onDisplayChanged(int displayId) {
                    if (displayId == DEFAULT_DISPLAY) {
                        notifyPerfFps();
                    }
                }
            };

    private String getAppPackageName() {
        String currentPackage;
        try {
            ActivityManager.RunningTaskInfo rti = ActivityTaskManager.getService().getTasks(
                1, false /* filterVisibleRecents */, false /*keepIntentExtra */,
                INVALID_DISPLAY).get(0);
            currentPackage = rti.topActivity.getPackageName();
        } catch (Exception e) {
            currentPackage = null;
        }
        return currentPackage;
    }

    private String getActivityName() {
        String activityName;
        try {
            ActivityManager.RunningTaskInfo rti = ActivityTaskManager.getService().getTasks(
                1, false /* filterVisibleRecents */, false /*keepIntentExtra */,
                INVALID_DISPLAY).get(0);
            activityName = rti.topActivity.flattenToShortString();
        } catch (Exception e) {
            activityName = null;
        }
        return activityName;
    }

    /**
     * The name perfd gets with a scroll hint. It looks the app up in its workload classifier, which
     * knows apps by package, and picks the strength of the boost from that: with the name of an
     * activity it finds nothing and every app counts as light. Only the full SilkyScrolls learns
     * per activity.
     */
    private String getScrollHintName(String currentPackage) {
        return SILKY_SCROLLS_ENABLE ? getActivityName() : currentPackage;
    }

    private boolean isTopAppGame(String currentPackage, BoostFramework BoostType) {
        boolean isGame = false;
        if (isLowRAM) {
            try {
                ApplicationInfo ai = mContext.getPackageManager().getApplicationInfo(currentPackage, 0);
                if(ai != null) {
                    isGame = (ai.category == ApplicationInfo.CATEGORY_GAME) ||
                            ((ai.flags & ApplicationInfo.FLAG_IS_GAME) ==
                                ApplicationInfo.FLAG_IS_GAME);
                }
            } catch (Exception e) {
                return false;
            }
        } else {
            isGame = (BoostType.perfGetFeedback(BoostFramework.VENDOR_FEEDBACK_WORKLOAD_TYPE,
                      currentPackage) == BoostFramework.WorkloadType.GAME);
        }
        return isGame;
    }

    /**
     * Runs on the background thread: sends the default display's render frame rate, the rate
     * frames are actually drawn at once every vote (an app's range, a power or thermal limit)
     * is applied, which can be below the panel mode's rate.
     */
    private void notifyPerfFps() {
        final DisplayManager dm = mContext.getSystemService(DisplayManager.class);
        final Display display = dm != null ? dm.getDisplay(DEFAULT_DISPLAY) : null;
        if (display == null) {
            return;
        }
        final int fps = Math.round(display.getRefreshRate());
        if (fps <= 0 || fps == mPerfFpsSent) {
            return;
        }
        mPerfFpsSent = fps;
        mPerfFps.perfHint(VENDOR_HINT_FPS_UPDATE, "android", Integer.MAX_VALUE, fps);
    }
}
