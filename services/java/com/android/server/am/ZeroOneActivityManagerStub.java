/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.am;

import android.annotation.PermissionName;
import android.app.IActivityManager;
import android.content.Intent;
import android.content.pm.ParceledListSlice;

import com.android.internal.app.HiddenNotificationInfo;
import com.android.internal.app.IAppLockStateListener;
import com.android.internal.app.IAppSessionListener;
import com.android.internal.app.IHiddenNotificationListener;
import com.android.internal.dualapps.IAxDualAppsReceiver;
import com.android.server.axdualapps.AxDualAppsService;
import com.android.server.wm.AxSandboxService;

import java.util.Collections;
import java.util.List;

/**
 * The calls that ZeroOne OS adds to the activity manager: the app sandbox (app lock, hidden apps)
 * and dual apps. The service of Google extends this class instead of the plain stub.
 */
abstract class ZeroOneActivityManagerStub extends IActivityManager.Stub {
    abstract void enforceCallingPermission(@PermissionName String permission, String func);

    /**
     * The app sandbox and dual apps calls change what other apps can see and open, so only the
     * system (SystemUI, the system uid apps) may make them.
     */
    private void enforceAppSandboxAccess(String method) {
        enforceCallingPermission(android.Manifest.permission.MANAGE_ACTIVITY_TASKS, method);
    }

    @Override
    public boolean isSandboxAppLocked(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxAppLocked");
        return AxSandboxService.getInstance().isAppLocked(packageName, userId);
    }

    @Override
    public int getSandboxAppLockState(String packageName, int userId) {
        enforceAppSandboxAccess("getSandboxAppLockState");
        return AxSandboxService.getInstance().getAppLockState(packageName, userId);
    }

    @Override
    public boolean isSandboxPackageHidden(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxPackageHidden");
        return AxSandboxService.getInstance().isPackageHidden(packageName, userId);
    }

    @Override
    public boolean isSandboxPackageHiddenFromLauncher(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxPackageHiddenFromLauncher");
        return AxSandboxService.getInstance().isPackageHiddenFromLauncher(packageName, userId);
    }

    @Override
    public void addSandboxLockedApp(String packageName, int userId) {
        enforceAppSandboxAccess("addSandboxLockedApp");
        AxSandboxService.getInstance().addLockedApp(packageName, userId);
    }

    @Override
    public void removeSandboxLockedApp(String packageName, int userId) {
        enforceAppSandboxAccess("removeSandboxLockedApp");
        AxSandboxService.getInstance().removeLockedApp(packageName, userId);
    }

    @Override
    public void setSandboxPackageHidden(String packageName, boolean hidden, int userId) {
        enforceAppSandboxAccess("setSandboxPackageHidden");
        AxSandboxService.getInstance().setPackageHidden(packageName, hidden, userId);
    }

    @Override
    public void setSandboxPackageHiddenFromLauncher(String packageName, boolean hidden, int userId) {
        enforceAppSandboxAccess("setSandboxPackageHiddenFromLauncher");
        AxSandboxService.getInstance().setPackageHiddenFromLauncher(packageName, hidden, userId);
    }

    @Override
    public List<String> getSandboxLockedPackages(int userId) {
        enforceAppSandboxAccess("getSandboxLockedPackages");
        return AxSandboxService.getInstance().getLockedPackages(userId);
    }

    @Override
    public List<String> getSandboxHiddenPackages(int userId) {
        enforceAppSandboxAccess("getSandboxHiddenPackages");
        return AxSandboxService.getInstance().getHiddenPackages(userId);
    }

    @Override
    public List<String> getSandboxHiddenFromLauncherPackages(int userId) {
        enforceAppSandboxAccess("getSandboxHiddenFromLauncherPackages");
        return AxSandboxService.getInstance().getHiddenFromLauncherPackages(userId);
    }

    @Override
    public List<String> getSandboxLockablePackages(int userId) {
        enforceAppSandboxAccess("getSandboxLockablePackages");
        return AxSandboxService.getInstance().getLockablePackages(userId);
    }

    @Override
    public boolean isSandboxPackageLockable(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxPackageLockable");
        return AxSandboxService.getInstance().isPackageLockable(packageName, userId);
    }

    @Override
    public void unlockSandboxApp(String packageName, int userId) {
        enforceAppSandboxAccess("unlockSandboxApp");
        AxSandboxService.getInstance().unlockApp(packageName, userId);
    }

    @Override
    public void promptSandboxUnlock(String packageName, int userId) {
        enforceAppSandboxAccess("promptSandboxUnlock");
        AxSandboxService.getInstance().promptUnlock(packageName, userId);
    }

    @Override
    public void registerSandboxAppLockStateListener(IAppLockStateListener listener) {
        enforceAppSandboxAccess("registerSandboxAppLockStateListener");
        AxSandboxService.getInstance().registerAppLockStateListener(listener);
    }

    @Override
    public void unregisterSandboxAppLockStateListener(IAppLockStateListener listener) {
        enforceAppSandboxAccess("unregisterSandboxAppLockStateListener");
        AxSandboxService.getInstance().unregisterAppLockStateListener(listener);
    }

    @Override
    public void registerSandboxAppSessionListener(IAppSessionListener listener) {
        enforceAppSandboxAccess("registerSandboxAppSessionListener");
        AxSandboxService.getInstance().registerAppSessionListener(listener);
    }

    @Override
    public void unregisterSandboxAppSessionListener(IAppSessionListener listener) {
        enforceAppSandboxAccess("unregisterSandboxAppSessionListener");
        AxSandboxService.getInstance().unregisterAppSessionListener(listener);
    }

    @Override
    public void registerSandboxHiddenNotificationListener(IHiddenNotificationListener listener) {
        enforceAppSandboxAccess("registerSandboxHiddenNotificationListener");
        AxSandboxService.getInstance().registerHiddenNotificationListener(listener);
    }

    @Override
    public void unregisterSandboxHiddenNotificationListener(IHiddenNotificationListener listener) {
        enforceAppSandboxAccess("unregisterSandboxHiddenNotificationListener");
        AxSandboxService.getInstance().unregisterHiddenNotificationListener(listener);
    }

    @Override
    public List<HiddenNotificationInfo> getSandboxHiddenNotifications() {
        enforceAppSandboxAccess("getSandboxHiddenNotifications");
        return AxSandboxService.getInstance().getHiddenNotifications();
    }

    @Override
    public void onSandboxHiddenNotificationPosted(HiddenNotificationInfo info) {
        enforceAppSandboxAccess("onSandboxHiddenNotificationPosted");
        AxSandboxService.getInstance().onHiddenNotificationPosted(info);
    }

    @Override
    public void onSandboxHiddenNotificationRemoved(String key) {
        enforceAppSandboxAccess("onSandboxHiddenNotificationRemoved");
        AxSandboxService.getInstance().onHiddenNotificationRemoved(key);
    }

    @Override
    public boolean isSandboxPackageSandboxed(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxPackageSandboxed");
        return AxSandboxService.getInstance().isPackageSandboxed(packageName, userId);
    }

    @Override
    public void addSandboxPackage(String packageName, int userId) {
        enforceAppSandboxAccess("addSandboxPackage");
        AxSandboxService.getInstance().addSandboxedPackage(packageName, userId);
    }

    @Override
    public void removeSandboxPackage(String packageName, int userId) {
        enforceAppSandboxAccess("removeSandboxPackage");
        AxSandboxService.getInstance().removeSandboxedPackage(packageName, userId);
    }

    @Override
    public List<String> getSandboxPackages(int userId) {
        enforceAppSandboxAccess("getSandboxPackages");
        return AxSandboxService.getInstance().getSandboxedPackages(userId);
    }

    @Override
    public void setSandboxRestrictedGids(String packageName, int[] gids, int userId) {
        enforceAppSandboxAccess("setSandboxRestrictedGids");
        AxSandboxService.getInstance().setRestrictedGids(packageName, gids, userId);
    }

    @Override
    public int[] getSandboxRestrictedGids(String packageName, int userId) {
        enforceAppSandboxAccess("getSandboxRestrictedGids");
        return AxSandboxService.getInstance().getRestrictedGids(packageName, userId);
    }

    @Override
    public boolean isSandboxDataIsolationEnabled(String packageName, int userId) {
        enforceAppSandboxAccess("isSandboxDataIsolationEnabled");
        return AxSandboxService.getInstance().isSandboxDataIsolationEnabled(packageName, userId);
    }

    @Override
    public void setSandboxDataIsolationEnabled(String packageName, boolean enabled, int userId) {
        enforceAppSandboxAccess("setSandboxDataIsolationEnabled");
        AxSandboxService.getInstance().setSandboxDataIsolationEnabled(packageName, enabled, userId);
    }

    @Override
    public boolean isSandboxSpoofSettingEnabled(String packageName, String settingKey, int userId) {
        enforceAppSandboxAccess("isSandboxSpoofSettingEnabled");
        return AxSandboxService.getInstance().isSpoofSettingEnabled(packageName, settingKey, userId);
    }

    @Override
    public void setSandboxSpoofSettingEnabled(String packageName, String settingKey,
            boolean enabled, int userId) {
        enforceAppSandboxAccess("setSandboxSpoofSettingEnabled");
        AxSandboxService.getInstance().setSpoofSettingEnabled(packageName, settingKey, enabled, userId);
    }

    @Override
    public List<String> getSandboxEnabledSpoofSettings(String packageName, int userId) {
        enforceAppSandboxAccess("getSandboxEnabledSpoofSettings");
        return AxSandboxService.getInstance().getEnabledSpoofSettings(packageName, userId);
    }

    @Override
    public String getSandboxSpoofedSetting(String callingPackage, String settingName, int userId) {
        return AxSandboxService.getInstance().getSpoofedSetting(callingPackage, settingName, userId);
    }

    @Override
    public boolean isDualSpaceExists() {
        return AxDualAppsService.get() != null && AxDualAppsService.get().isDualSpaceExists();
    }

    @Override
    public boolean isDualSpaceInitialized() {
        return AxDualAppsService.get() != null && AxDualAppsService.get().isDualSpaceInitialized();
    }

    @Override
    public boolean isCloneProfile(int userId) {
        return AxDualAppsService.get() != null && AxDualAppsService.get().isDualAppsUserId(userId);
    }

    @Override
    public int getCloneProfileId() {
        return AxDualAppsService.get() != null ? AxDualAppsService.get().findDualAppsUserId() : -10000;
    }

    @Override
    public void prepareDualSpace(IAxDualAppsReceiver receiver) {
        enforceAppSandboxAccess("prepareDualSpace");
        if (AxDualAppsService.get() != null) {
            AxDualAppsService.get().prepareDualSpace(receiver);
        }
    }

    @Override
    public void clearDualSpace(IAxDualAppsReceiver receiver) {
        enforceAppSandboxAccess("clearDualSpace");
        if (AxDualAppsService.get() != null) {
            AxDualAppsService.get().clearDualSpace(receiver);
        }
    }

    @Override
    public int installDualApp(String packageName, int callingUid) {
        enforceAppSandboxAccess("installDualApp");
        return AxDualAppsService.get() != null ? AxDualAppsService.get().installApp(packageName, callingUid) : 0;
    }

    @Override
    public void uninstallDualApp(String packageName, int callingUid, IAxDualAppsReceiver receiver) {
        enforceAppSandboxAccess("uninstallDualApp");
        if (AxDualAppsService.get() != null) {
            AxDualAppsService.get().uninstallApp(packageName, callingUid, receiver);
        }
    }

    @Override
    public ParceledListSlice queryRecommendedAppList(Intent intent, int flags) {
        enforceAppSandboxAccess("queryRecommendedAppList");
        return AxDualAppsService.get() != null ? AxDualAppsService.get().queryRecommendedAppList(intent, flags) : null;
    }

    @Override
    public ParceledListSlice queryAvailableAppList(Intent intent, int flags) {
        enforceAppSandboxAccess("queryAvailableAppList");
        return AxDualAppsService.get() != null ? AxDualAppsService.get().queryAvailableAppList(intent, flags) : null;
    }

    @Override
    public List<String> queryAllowPackages() {
        return AxDualAppsService.get() != null ? AxDualAppsService.get().queryAllowPackages() : Collections.emptyList();
    }

    @Override
    public List<String> queryHiddenPackages() {
        return AxDualAppsService.get() != null ? AxDualAppsService.get().queryHiddenPackages() : Collections.emptyList();
    }

    @Override
    public boolean isAuthorityRedirectedForDualAppsProfile(String[] authorities) {
        return AxDualAppsService.get() != null && AxDualAppsService.get().isAuthorityRedirectedForDualAppsProfile(authorities);
    }
}
