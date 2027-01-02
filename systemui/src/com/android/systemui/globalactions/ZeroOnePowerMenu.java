/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.globalactions;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.BaseAdapter;

import com.android.internal.R;
import com.android.internal.powermenu.PowerMenuItem;
import com.android.internal.powermenu.PowerMenuLook;
import com.android.internal.powermenu.PowerMenuView;
import com.android.settingslib.Utils;
import com.android.systemui.globalactions.GlobalActionsDialogLite.Action;
import com.android.systemui.globalactions.GlobalActionsDialogLite.ActionsDialogLiteDelegate;
import com.android.systemui.globalactions.GlobalActionsDialogLite.LongPressAction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shows the actions of {@link GlobalActionsDialogLite} in the style that the user has chosen. The
 * actions, and when each of them is there, stay as they are; only their look is another one.
 */
final class ZeroOnePowerMenu implements PowerMenuView.Listener {
    /** The adapters of the dialog, which know what the user may do at the moment. */
    record Actions(BaseAdapter shown, BaseAdapter overflow, BaseAdapter power,
            BaseAdapter restart) {}

    private final ActionsDialogLiteDelegate mDialog;
    private final Context mContext;
    private final Actions mSource;
    private final View mAndroidMenu;
    private final PowerMenuView mView;
    private final Map<PowerMenuItem, Action> mActions = new HashMap<>();

    /** Whether the user has chosen one of the styles, and not the menu of Android. */
    static boolean isChosen(@NonNull Context context) {
        return getLook(context).style != PowerMenuLook.STYLE_ANDROID;
    }

    /** Whether the window has to blur what is behind it. */
    static boolean wantsBlur(@NonNull Context context) {
        final PowerMenuLook look = getLook(context);
        return look.style == PowerMenuLook.STYLE_ANDROID || look.wantsBlur();
    }

    private static PowerMenuLook getLook(Context context) {
        return PowerMenuLook.read(context.getContentResolver());
    }

    /**
     * Puts the menu over the one of Android, which comes back when the screen is too low for the
     * styles, as in landscape.
     *
     * @param isBlurred whether the window is going to blur what is behind it
     * @return null if the user wants the menu of Android
     */
    @Nullable
    static ZeroOnePowerMenu attach(@NonNull ActionsDialogLiteDelegate dialog,
            @NonNull Window window, @NonNull ViewGroup container, @NonNull View androidMenu,
            @NonNull Actions actions, boolean isBlurred) {
        final PowerMenuLook look = getLook(container.getContext());
        if (look.style == PowerMenuLook.STYLE_ANDROID) return null;
        return new ZeroOnePowerMenu(
                dialog, window, container, androidMenu, actions, look, isBlurred);
    }

    private ZeroOnePowerMenu(ActionsDialogLiteDelegate dialog, Window window, ViewGroup container,
            View androidMenu, Actions actions, PowerMenuLook look, boolean isBlurred) {
        mDialog = dialog;
        mContext = container.getContext();
        mSource = actions;
        mAndroidMenu = androidMenu;
        mView = new PowerMenuView(mContext);
        mView.setListener(this);
        mView.setLook(look, Utils.getColorAccentDefaultColor(mContext));
        final WindowManager windowManager = mContext.getSystemService(WindowManager.class);
        mView.setBlurred(isBlurred && windowManager != null
                && windowManager.isCrossWindowBlurEnabled());
        refresh();
        // The view darkens the screen itself, as much as the user wants, and behind the bars too
        window.setDimAmount(0);
        window.setDecorFitsSystemWindows(false);
        window.setNavigationBarContrastEnforced(false);
        container.addView(mView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.addOnLayoutChangeListener(
                (v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) ->
                        onSize(right - left, bottom - top));
        mView.open();
    }

    private void onSize(int width, int height) {
        final boolean fits = PowerMenuView.fits(mContext, width, height);
        final int visibility = fits ? View.VISIBLE : View.GONE;
        if (mView.getVisibility() != visibility || mAndroidMenu.getVisibility() == visibility) {
            // Not in the middle of a layout
            mView.post(() -> {
                mView.setVisibility(visibility);
                mAndroidMenu.setVisibility(fits ? View.GONE : View.VISIBLE);
            });
        }
        final boolean upright = mContext.getDisplay() == null
                || mContext.getDisplay().getRotation() == Surface.ROTATION_0;
        mView.setKeyY(!upright ? -1 : mContext.getResources().getDimensionPixelSize(
                com.android.systemui.res.R.dimen.physical_power_button_center_screen_location_y));
    }

    /** Reads the actions again. */
    void refresh() {
        mActions.clear();
        mView.setItems(getItems());
    }

    /** Follows the animation of the window on its way out. On the way in the view has its own. */
    void onWindowAnimation(boolean isEnter, float progress) {
        if (!isEnter) mView.setClosing(progress);
    }

    // --- The actions ---------------------------------------------------------------------------

    private List<PowerMenuItem> getItems() {
        final List<Action> actions = new ArrayList<>();
        for (Action action : read(mSource.shown())) {
            if (action.getMessageResId() == R.string.global_action_power_options) {
                // With many actions these two go into a list of their own
                actions.addAll(read(mSource.power()));
            } else {
                actions.add(action);
            }
        }
        actions.addAll(read(mSource.overflow()));

        final List<PowerMenuItem> items = new ArrayList<>();
        final Set<Integer> kinds = new HashSet<>();
        for (Action action : actions) {
            if (action.getMessageResId()
                    == com.android.systemui.res.R.string.global_action_restart_more) {
                for (Action way : read(mSource.restart())) add(items, kinds, way);
            } else {
                add(items, kinds, action);
            }
        }
        return items;
    }

    private static List<Action> read(BaseAdapter adapter) {
        final List<Action> actions = new ArrayList<>();
        for (int i = 0; i < adapter.getCount(); i++) actions.add((Action) adapter.getItem(i));
        return actions;
    }

    private void add(List<PowerMenuItem> items, Set<Integer> kinds, Action action) {
        // The ringer has three buttons instead of a name, which the styles cannot show
        if (action.getMessageResId() == 0 && action.getMessage() == null) return;
        int kind = getKind(action.getMessageResId());
        // Two of a kind would look the same
        if (kind != PowerMenuItem.OTHER && !kinds.add(kind)) kind = PowerMenuItem.OTHER;
        final CharSequence label = kind == PowerMenuItem.RESTART
                ? mContext.getString(R.string.global_action_restart)
                : action.getLabelForAccessibility(mContext);
        final PowerMenuItem item = new PowerMenuItem(kind, String.valueOf(label),
                action.getIcon(mContext),
                action.getMessageResId() == R.string.global_actions_airplane_mode_on_status,
                action instanceof LongPressAction);
        mActions.put(item, action);
        items.add(item);
    }

    private static int getKind(int message) {
        if (message == R.string.global_action_power_off) return PowerMenuItem.POWER_OFF;
        if (message == R.string.global_action_restart
                || message == com.android.systemui.res.R.string.global_action_restart_system) {
            return PowerMenuItem.RESTART;
        }
        if (message == com.android.systemui.res.R.string.global_action_restart_recovery) {
            return PowerMenuItem.RECOVERY;
        }
        if (message == com.android.systemui.res.R.string.global_action_restart_bootloader) {
            return PowerMenuItem.BOOTLOADER;
        }
        if (message == com.android.systemui.res.R.string.global_action_restart_fastboot) {
            return PowerMenuItem.FASTBOOT;
        }
        if (message == com.android.systemui.res.R.string.global_action_restart_download) {
            return PowerMenuItem.DOWNLOAD;
        }
        if (message == com.android.systemui.res.R.string.global_action_restart_systemui) {
            return PowerMenuItem.SYSTEM_UI;
        }
        if (message == R.string.global_action_screenshot) return PowerMenuItem.SCREENSHOT;
        if (message == R.string.global_action_lockdown
                || message == R.string.global_action_unrestricted_lock) {
            return PowerMenuItem.LOCK;
        }
        if (message == com.android.systemui.res.R.string.global_action_users) {
            return PowerMenuItem.USERS;
        }
        if (message == R.string.global_actions_airplane_mode_on_status
                || message == R.string.global_actions_airplane_mode_off_status) {
            return PowerMenuItem.AIRPLANE;
        }
        if (message == R.string.global_action_emergency) return PowerMenuItem.EMERGENCY;
        return PowerMenuItem.OTHER;
    }

    @Override
    public void onChosen(@NonNull PowerMenuItem item) {
        final Action action = mActions.get(item);
        if (action == null) {
            // The list has changed in this very moment
            mView.resume();
            return;
        }
        if (item.kind == PowerMenuItem.USERS) {
            // This one opens a list over the menu, and the user may come back from it
            mView.resume();
        } else {
            // As the dialog itself does before an action
            mDialog.dismissWithoutAnimation();
        }
        action.onPress();
    }

    @Override
    public void onLongPressed(@NonNull PowerMenuItem item) {
        final Action action = mActions.get(item);
        if (!(action instanceof LongPressAction)) {
            mView.resume();
            return;
        }
        mDialog.dismissWithoutAnimation();
        ((LongPressAction) action).onLongPress();
    }

    @Override
    public void onClosed() {
        mDialog.dismiss();
    }
}
