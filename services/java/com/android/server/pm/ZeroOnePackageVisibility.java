/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.pm;

import static com.android.server.pm.PackageManagerServiceUtils.isSystemOrRootOrShell;

import android.annotation.Nullable;
import android.app.ActivityManagerInternal;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInfoList;
import android.os.Binder;
import android.os.Process;
import android.os.UserHandle;
import android.text.TextUtils;

import com.android.internal.util.CustomRomHideUtils;
import com.android.server.LocalServices;
import com.android.server.pm.pkg.PackageStateInternal;
import com.android.server.wm.AxSandboxService;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * What apps may see of other packages: hidden and sandboxed apps, the packages that tell a custom
 * ROM, and the installer that is named for them.
 */
final class ZeroOnePackageVisibility {
    private final ComputerEngine mEngine;

    ZeroOnePackageVisibility(ComputerEngine engine) {
        mEngine = engine;
    }

    private static final Set<String> PACKAGES_SHOULD_NOT_HIDE = Set.of(
            "android",
            "android.media",
            "android.uid.system",
            "android.uid.shell",
            "android.uid.systemui",
            "com.android.permissioncontroller",
            "com.android.providers.downloads",
            "com.android.providers.downloads.ui",
            "com.android.providers.media",
            "com.android.providers.media.module",
            "com.android.providers.settings",
            "com.google.android.webview",
            "com.google.android.providers.media.module"
    );
    private ActivityManagerInternal sActivityManagerInternal = null;

    private ActivityManagerInternal getAmInternal() {
        if (sActivityManagerInternal == null) {
            sActivityManagerInternal = LocalServices.getService(ActivityManagerInternal.class);
        }
        return sActivityManagerInternal;
    }

    private boolean isSystemReady() {
        final ActivityManagerInternal ami = getAmInternal();
        if (ami == null || !ami.isBooted()) {
            return false;
        }
        return true;
    }

    boolean shouldHideFromCaller(int callingUid, String targetPackage, int targetUserId) {
        if (!isSystemReady()) return false;

        if (targetPackage == null) return false;

        if (!AxSandboxService.get().isPackageHidden(targetPackage, targetUserId)) return false;

        if (PACKAGES_SHOULD_NOT_HIDE.contains(targetPackage)) return false;

        if (Process.isIsolated(callingUid) || Process.isSdkSandboxUid(callingUid)) {
            return false;
        }

        if (callingUid == Process.SYSTEM_UID || callingUid == Process.ROOT_UID) {
            return false;
        }

        String callingPkg = null;
        int callingPid = Binder.getCallingPid();
        final ActivityManagerInternal ami = getAmInternal();
        if (ami != null) {
            callingPkg = ami.getPackageNameByPid(callingPid);
        }

        if (callingPkg == null || TextUtils.isEmpty(callingPkg)) {
            return false;
        }

        if (PACKAGES_SHOULD_NOT_HIDE.contains(callingPkg)) return false;

        if (AxSandboxService.BLACKLISTED_PACKAGES.contains(callingPkg)) return false;

        if (callingPkg.equals(targetPackage)) return false;
        return true;
    }

    static final int SPOOF_INSTALL_DISABLED = 0;
    static final int SPOOF_INSTALL_USER = 1;

    static final int SPOOF_INSTALL_SYSTEM = 2;
    static final String VENDING_PACKAGE = "com.android.vending";

    int shouldSpoofInstallSource(int callingUid, String targetPackage, int targetUserId) {
        if (!isSystemReady() || targetPackage == null) {
            return SPOOF_INSTALL_DISABLED;
        }
        if (!AxSandboxService.get().isPackageHidden(targetPackage, targetUserId)) {
            return SPOOF_INSTALL_DISABLED;
        }
        if (callingUid == Process.SYSTEM_UID || callingUid == Process.ROOT_UID) {
            return SPOOF_INSTALL_DISABLED;
        }
        if (Process.isIsolated(callingUid) || Process.isSdkSandboxUid(callingUid)) {
            return SPOOF_INSTALL_DISABLED;
        }

        String callingPkg = null;
        final ActivityManagerInternal ami = getAmInternal();
        if (ami != null) {
            callingPkg = ami.getPackageNameByPid(Binder.getCallingPid());
        }
        if (callingPkg == null || AxSandboxService.BLACKLISTED_PACKAGES.contains(callingPkg) || callingPkg.equals(targetPackage)) {
            return SPOOF_INSTALL_DISABLED;
        }

        final PackageStateInternal ps = mEngine.mSettings.getPackage(targetPackage);
        if (ps != null && ps.isSystem()) {
            return SPOOF_INSTALL_SYSTEM;
        }
        return SPOOF_INSTALL_USER;
    }

    boolean isAppDetached(String packageName, int userId) {
        if (!isSystemReady()) return false;

        if (packageName == null || TextUtils.isEmpty(packageName)) {
            return false;
        }

        if (!AxSandboxService.get().isPackageSandboxed(packageName, userId)) {
            return false;
        }

        final int callingUid = Binder.getCallingUid();
        String callingPackage = null;
        int callingPid = Binder.getCallingPid();
        final ActivityManagerInternal ami = getAmInternal();
        if (ami != null) {
            callingPackage = ami.getPackageNameByPid(callingPid);
        }

        if (callingPackage == null || TextUtils.isEmpty(callingPackage)) {
            return false;
        }

        boolean isFinsky = callingPackage.contains("com.android.vending");

        if (isFinsky) return true;

        if (packageName == null || TextUtils.isEmpty(packageName)) {
            return false;
        }

        if (callingPackage.contains(packageName)) return false;

        if (packageName.contains("youtube")
            || packageName.contains("microg")
            || packageName.contains("revanced")
            || packageName.contains("gms")) {
            return false;
        }

        return !isCallerSystem(callingUid)
            && !Process.isIsolated(callingUid)
            && !Process.isSdkSandboxUid(callingUid);
    }

    boolean isCallerSystem(int callingUid) {
        if (isSystemOrRootOrShell(callingUid)) {
            return true;
        }
        final SettingBase callingPs = mEngine.mSettings.getSettingBase(UserHandle.getAppId(callingUid));
        if (callingPs == null) return false;
        final int callingFlags = callingPs.getFlags();
        if (((callingFlags & ApplicationInfo.FLAG_SYSTEM) == ApplicationInfo.FLAG_SYSTEM)
                || ((callingFlags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)
                        == ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) {
            return true;
        }
        return false;
    }

    boolean shouldHideCustomRomPackage(int callingUid,
            @Nullable PackageStateInternal ps) {
        try {
            if (isSystemOrRootOrShell(callingUid)) {
                return false;
            }
            if (ps == null || !ps.isSystem()) {
                return false;
            }
            final String pkgName = ps.getPackageName();
            if (!CustomRomHideUtils.isHiddenPackageName(pkgName)) {
                return false;
            }
            int effectiveUid = callingUid;
            if (Process.isSdkSandboxUid(effectiveUid)) {
                effectiveUid = Process.getAppUidForSdkSandboxUid(effectiveUid);
            }
            if (Process.isIsolated(effectiveUid)) {
                effectiveUid = mEngine.getIsolatedOwner(effectiveUid);
            }
            if (isCallerSystem(effectiveUid)) {
                return false;
            }
            if (mEngine.isCallerSameApp(pkgName, effectiveUid)) {
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    PackageInfoList recreatePackageList(int userId, PackageInfoList list) {
        List<PackageInfo> appList = new ArrayList<>(list.getList());
        appList.removeIf(info -> isAppDetached(info.packageName, userId));
        return new PackageInfoList(appList);
    }

    List<ApplicationInfo> recreateApplicationList(int userId, List<ApplicationInfo> list) {
        List<ApplicationInfo> appList = new ArrayList<>(list);
        appList.removeIf(info -> isAppDetached(info.packageName, userId));
        return appList;
    }
}
