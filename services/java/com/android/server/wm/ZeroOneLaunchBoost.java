/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.wm;

import android.app.ActivityManager;
import android.app.ActivityManagerInternal;
import android.content.Intent;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.Message;
import android.os.RemoteException;
import android.util.BoostFramework;
import android.util.Slog;

import com.android.internal.app.procstats.ProcessStats;
import com.android.internal.util.function.pooled.PooledLambda;

import java.util.ArrayList;
import java.util.Arrays;

/** What Qualcomm's perf service is told when an app is launched. */
final class ZeroOneLaunchBoost {
    private static final String TAG = "ZeroOneLaunchBoost";

    private final ActivityTaskManagerService mService;
    // Created with the first use: the perf library may not be there yet while the system starts
    private BoostFramework mPerfBoost;

    ZeroOneLaunchBoost(ActivityTaskManagerService service) {
        mService = service;
    }

    private BoostFramework getPerfBoost() {
        if (mPerfBoost == null) {
            mPerfBoost = new BoostFramework();
        }
        return mPerfBoost;
    }

    /** An activity starts in a process that is there already. */
    void onStartInRunningProcess(ActivityRecord r, WindowProcessController wpc) {
        getPerfBoost().perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST, r.processName,
                wpc.getPid(), BoostFramework.Launch.TYPE_START_APP_FROM_BG);
    }

    /** A stopped activity comes back. */
    void onWarmLaunch(ActivityRecord r) {
        final BoostFramework perf = new BoostFramework();
        if (perf.board_first_api_lvl < BoostFramework.VENDOR_T_API_LEVEL
                && perf.board_api_lvl < BoostFramework.VENDOR_T_API_LEVEL) {
            perf.perfUXEngine_events(BoostFramework.UXE_EVENT_SUB_LAUNCH, 0, r.packageName, 0);
        } else {
            perf.perfEvent(BoostFramework.VENDOR_HINT_WARM_LAUNCH, r.packageName, 2, 0, 0);
        }
    }

    void startPreferredApps() {
        try {
            new PreferredAppsTask().execute();
        } catch (Exception e) {
            Slog.v (TAG, "Exception while calling PreferredAppsTask: " + e);
        }
    }

    /** An app is launched that does not run yet. */
    void acquire(ActivityRecord r) {
        final BoostFramework perf = getPerfBoost();

        int pkgType = perf.perfGetFeedback(BoostFramework.VENDOR_FEEDBACK_WORKLOAD_TYPE,
                                                 r.packageName);
        int wpcPid = -1;
        if (mService != null && r != null && r.info != null && r.info.applicationInfo !=null) {
            final WindowProcessController wpc =
                    mService.getProcessController(r.processName, r.info.applicationInfo.uid);
            if (wpc != null && wpc.hasThread()) {
               //If target process didn't start yet, this operation will be done when app call attach
               wpcPid = wpc.getPid();
            }
        }
        if (perf.board_first_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL &&
                         perf.board_api_lvl <= BoostFramework.VENDOR_V_API_LEVEL) {
           if (perf.getPerfHalVersion() >= BoostFramework.PERF_HAL_V23) {
               perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                       r.packageName, -1, BoostFramework.Launch.BOOST_V1, 2, pkgType, wpcPid);
               perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                       r.packageName, -1, BoostFramework.Launch.BOOST_V2, 2, pkgType, wpcPid);
               if (wpcPid != -1) {
                  perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                       r.packageName, wpcPid, BoostFramework.Launch.TYPE_ATTACH_APPLICATION,
                       2, pkgType, wpcPid);
               }
               if (pkgType == BoostFramework.WorkloadType.GAME)
               {
                   perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                          r.packageName, -1, BoostFramework.Launch.BOOST_GAME, 2, pkgType, wpcPid);
               } else {
                   perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                           r.packageName, -1, BoostFramework.Launch.BOOST_V3, 2, pkgType, wpcPid);
               }

           } else {
               perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST, r.packageName,
                                   -1, BoostFramework.Launch.BOOST_V1);
               perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST, r.packageName,
                   -1, BoostFramework.Launch.BOOST_V2);
               if (wpcPid != -1) {
                   perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                       r.packageName, wpcPid, BoostFramework.Launch.TYPE_ATTACH_APPLICATION);
               }

               if (pkgType == BoostFramework.WorkloadType.GAME)
               {
                   perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                                   r.packageName, -1, BoostFramework.Launch.BOOST_GAME);
               } else {
                   perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
                       r.packageName, -1, BoostFramework.Launch.BOOST_V3);
               }
           }
   }
   else{
        if (perf.getPerfHalVersion() >= BoostFramework.PERF_HAL_V23) {
            perf.perfHintAcqRel(-1, BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST,
              r.packageName, wpcPid, BoostFramework.Launch.BOOST_V1, 2, pkgType, wpcPid);
        }else {
            perf.perfHint(BoostFramework.VENDOR_HINT_FIRST_LAUNCH_BOOST, r.packageName,
              wpcPid, BoostFramework.Launch.BOOST_V1);
       }
   }
        // Start IOP
        if (r.info.applicationInfo != null && r.info.applicationInfo.sourceDir != null) {
            if (perf.board_first_api_lvl < BoostFramework.VENDOR_T_API_LEVEL &&
                perf.board_api_lvl < BoostFramework.VENDOR_T_API_LEVEL) {
                    perf.perfIOPrefetchStart(-1,r.packageName,
                       r.info.applicationInfo.sourceDir.substring(0, r.info.applicationInfo.sourceDir.lastIndexOf('/')));
            }
        }
    }

    private class PreferredAppsTask extends AsyncTask<Void, Void, Void> {
        @Override
        protected Void doInBackground(Void... params) {
            String res = null;
            final Intent intent = new Intent(Intent.ACTION_MAIN);
            int trimLevel = 0;
            try {
                trimLevel = ActivityManager.getService().getMemoryTrimLevel();
            } catch (RemoteException e) {
                return null;
            }
            final BoostFramework perf = new BoostFramework();
            if (trimLevel < ProcessStats.ADJ_MEM_FACTOR_CRITICAL) {
                if (perf.board_first_api_lvl < BoostFramework.VENDOR_T_API_LEVEL &&
                    perf.board_api_lvl < BoostFramework.VENDOR_T_API_LEVEL) {
                    res = perf.perfUXEngine_trigger(BoostFramework.UXE_TRIGGER);
                } else {
                    res = perf.perfSyncRequest(BoostFramework.VENDOR_FEEDBACK_PA_FW);
                }
                if (res == null)
                    return null;
                String[] p_apps = res.trim().split("/");
                if (p_apps.length != 0) {
                    ArrayList<String> apps_l = new ArrayList(Arrays.asList(p_apps));
                    Bundle bParams = new Bundle();
                    if (bParams == null)
                        return null;
                    bParams.putStringArrayList("start_empty_apps", apps_l);
                    final Message msg = PooledLambda.obtainMessage(
                                            ActivityManagerInternal::startActivityAsUserEmpty, mService.mAmInternal, bParams);
                    mService.mH.sendMessage(msg);
                }
            }
            return null;
        }
    }
}
