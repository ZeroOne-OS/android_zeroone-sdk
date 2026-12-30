/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.inputmethod;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.annotation.UserIdInt;
import android.app.ApplicationExitInfo;
import android.inputmethodservice.InputMethodService;
import android.os.DropBoxManager;
import android.os.IBinder;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Slog;
import android.view.inputmethod.InputMethodInfo;

import com.android.internal.annotations.GuardedBy;
import com.android.internal.inputmethod.UnbindReason;

import java.util.ArrayList;
import java.util.List;

/**
 * Brings the IME back when it was asked for and does not come up.
 *
 * <p>{@link InputMethodBindingController} connects again when the binding takes too long, and
 * only that: an IME that is bound but does not answer, or no selected IME at all, left the user
 * without a keyboard until the next reboot. Some time after a show request this looks at the
 * result once, and connects the IME anew if there is none. The state found goes to the
 * dropbox, to learn why it happened.
 */
final class ZeroOneImeRecovery {
    private final InputMethodManagerService mService;

    ZeroOneImeRecovery(InputMethodManagerService outer) {
        mService = outer;
    }

    /** Long enough for the cold start of an IME while the device is still busy booting. */
    private static final long CHECK_DELAY_MS = 6 * 1000;
    /** Give up after this many attempts in a row, the IME may simply be broken. */
    private static final int MAX_ATTEMPTS = 3;
    /** Attempts longer ago than this do not count any more. */
    private static final long ATTEMPTS_RESET_MS = 30 * 60 * 1000;
    private static final String DROPBOX_TAG = "zeroone_ime_recovery";

    @GuardedBy("ImfLock.class")
    @Nullable
    private IBinder mPendingWindow;
    @GuardedBy("ImfLock.class")
    @Nullable
    private Runnable mPendingCheck;
    @GuardedBy("ImfLock.class")
    private int mAttempts;
    @GuardedBy("ImfLock.class")
    private long mLastAttemptTime;

    @GuardedBy("ImfLock.class")
    void scheduleCheckLocked(@Nullable IBinder windowToken, @UserIdInt int userId) {
        if (windowToken == null) {
            return;
        }
        if (mPendingCheck != null) {
            if (mPendingWindow == windowToken) {
                // Keep the first one: a user who taps the field again and again must not
                // put the check off.
                return;
            }
            mService.mHandler.removeCallbacks(mPendingCheck);
        }
        mPendingWindow = windowToken;
        mPendingCheck = () -> {
            synchronized (ImfLock.class) {
                mPendingWindow = null;
                mPendingCheck = null;
                checkLocked(windowToken, userId);
            }
        };
        mService.mHandler.postDelayed(mPendingCheck, CHECK_DELAY_MS);
    }

    @GuardedBy("ImfLock.class")
    private void checkLocked(@NonNull IBinder windowToken, @UserIdInt int userId) {
        if (!mService.mSystemReady || !mService.mIsInteractive || mService.mUserSwitchHandlerTask != null) {
            return;
        }
        final var userData = mService.getUserData(userId);
        if (userData.mImeBindingState.mFocusedWindow != windowToken
                || !mService.isShowRequestedForCurrentWindow(userId)
                || !userData.mVisibilityStateComputer
                        .isAllowedByAccessibilityAndDisplayPolicy()) {
            // The IME is not wanted any more, or not allowed.
            return;
        }
        final String problem = findProblemLocked(userData);
        if (problem == null) {
            mAttempts = 0;
            return;
        }

        final long now = SystemClock.uptimeMillis();
        if (mAttempts > 0 && now - mLastAttemptTime > ATTEMPTS_RESET_MS) {
            mAttempts = 0;
        }
        if (mAttempts >= MAX_ATTEMPTS) {
            return;
        }
        mAttempts++;
        mLastAttemptTime = now;
        report(problem, describeLocked(userData, now));
        recoverLocked(userData, mAttempts > 1 /* killProcess */);
        // An IME that never connects does not lead to another show request: look again.
        scheduleCheckLocked(windowToken, userId);
    }

    /** Returns what keeps the requested IME away, or {@code null} if it is there. */
    @GuardedBy("ImfLock.class")
    @Nullable
    private String findProblemLocked(@NonNull UserData userData) {
        final var bindingController = userData.mBindingController;
        if (bindingController.getSelectedImeId() == null) {
            return "no IME is selected";
        }
        if (userData.mCurClient == null) {
            return "the app is not connected";
        }
        if (bindingController.getCurIme() == null) {
            return "the IME is not bound";
        }
        if (userData.mCurClient.mCurSession == null) {
            return "the IME did not create a session";
        }
        if ((bindingController.getImeWindowVis() & InputMethodService.IME_ACTIVE) == 0
                && bindingController.getCurDisplayId()
                        == mService.mWindowManagerInternal.getTopFocusedDisplayId()
                && !mService.mWindowManagerInternal.isHardKeyboardAvailable()) {
            // The state is not kept for an IME on another display, see
            // setImeWindowStatusLocked(), and with a hardware keyboard the IME may stay away on
            // purpose.
            return "the IME did not show its window";
        }
        return null;
    }

    @GuardedBy("ImfLock.class")
    private void recoverLocked(@NonNull UserData userData, boolean killProcess) {
        final int userId = userData.mUserId;
        final var bindingController = userData.mBindingController;
        final ClientState focusedClient = userData.mImeBindingState.mFocusedWindowClient;
        final ClientState curClient = userData.mCurClient;

        if (bindingController.getSelectedImeId() == null) {
            // Selects and enables a default IME if the settings have none.
            mService.postInputMethodSettingUpdatedLocked(false /* resetDefaultEnabledIme */, userId);
            mService.updateInputMethodsFromSettingsLocked(true /* enabledMayChange */, userId);
        } else {
            final InputMethodInfo imi = InputMethodSettingsRepository.get(userId)
                    .getMethodMap().get(bindingController.getSelectedImeId());
            bindingController.unbindIme();
            if (killProcess && imi != null) {
                // Connecting again was not enough: start its process anew, too.
                final var serviceInfo = imi.getServiceInfo();
                mService.mActivityManagerInternal.killProcess(serviceInfo.processName,
                        UserHandle.getUid(userId,
                                UserHandle.getAppId(serviceInfo.applicationInfo.uid)),
                        "IME did not come up", ApplicationExitInfo.SUBREASON_UNKNOWN);
            }
        }
        // The app starts its input again when it is told so, which binds the IME, and the IME
        // is shown then because this window still asks for it.
        if (curClient != null) {
            mService.unbindCurrentClientLocked(UnbindReason.DISCONNECT_IME, userId);
        }
        if (focusedClient != null && focusedClient != curClient) {
            focusedClient.mClient.scheduleStartInputIfNecessary(userData.mInFullscreenMode);
        }
    }

    /** The state without anything about the app or the text in it. */
    @GuardedBy("ImfLock.class")
    @NonNull
    private String describeLocked(@NonNull UserData userData, long now) {
        final var bindingController = userData.mBindingController;
        final ClientState client = userData.mCurClient;
        final InputMethodSettings settings = InputMethodSettingsRepository.get(userData.mUserId);
        final List<String> installed = new ArrayList<>();
        for (InputMethodInfo imi : settings.getMethodList()) {
            installed.add(imi.getId());
        }
        return "attempt=" + mAttempts + "/" + MAX_ATTEMPTS
                + "\nuptime=" + now + "ms bootCount=" + Settings.Global.getInt(
                        mService.mContext.getContentResolver(), Settings.Global.BOOT_COUNT, -1)
                + "\nuser=" + userData.mUserId
                + " unlocked=" + userData.mIsUnlockingOrUnlocked.get()
                + " setupComplete=" + Settings.Secure.getIntForUser(
                        mService.mContext.getContentResolver(), Settings.Secure.USER_SETUP_COMPLETE, 0,
                        userData.mUserId)
                + "\nselected=" + bindingController.getSelectedImeId()
                + "\ncurrent=" + bindingController.getCurImeId()
                + "\nstored=" + settings.getSelectedInputMethod()
                + "\nenabled=" + settings.getEnabledInputMethodsStr()
                + "\ninstalled=" + installed
                + "\nmainConnection=" + bindingController.hasMainConnection()
                + " visibleConnection=" + bindingController.hasVisibleConnection()
                + " bound=" + (bindingController.getCurIme() != null)
                + " token=" + (bindingController.getCurToken() != null)
                + "\nselectedDisplay=" + bindingController.getSelectedDisplayId()
                + " currentDisplay=" + bindingController.getCurDisplayId()
                + " windowVis=" + bindingController.getImeWindowVis()
                + " inputShown=" + userData.mVisibilityStateComputer.isInputShown()
                + "\nclient=" + (client != null)
                + " session=" + (client != null && client.mCurSession != null)
                + " sessionRequested=" + (client != null && client.mSessionRequested)
                + " boundToMethod=" + userData.mBoundToMethod
                + "\nhardKeyboard=" + mService.mWindowManagerInternal.isHardKeyboardAvailable();
    }

    private void report(@NonNull String problem, @NonNull String state) {
        Slog.w(InputMethodManagerService.TAG, "Keyboard asked for, but " + problem + ". Connecting it again. "
                + state.replace('\n', ' '));
        mService.mIoHandler.post(() -> {
            final DropBoxManager dropBox = mService.mContext.getSystemService(DropBoxManager.class);
            if (dropBox != null) {
                dropBox.addText(DROPBOX_TAG, "problem=" + problem + "\n" + state + "\n");
            }
        });
    }
}
