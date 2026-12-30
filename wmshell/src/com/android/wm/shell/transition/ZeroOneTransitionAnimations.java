/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.wm.shell.transition;

import static android.app.ActivityOptions.ANIM_CUSTOM;
import static android.app.ActivityOptions.ANIM_FROM_STYLE;
import static android.app.ActivityOptions.ANIM_NONE;
import static android.app.ActivityOptions.ANIM_OPEN_CROSS_PROFILE_APPS;
import static android.view.WindowManager.TRANSIT_CHANGE;
import static android.view.WindowManager.TRANSIT_CLOSE;
import static android.view.WindowManager.TRANSIT_KEYGUARD_UNOCCLUDE;
import static android.view.WindowManager.TRANSIT_OPEN;
import static android.view.WindowManager.TRANSIT_RELAUNCH;
import static android.view.WindowManager.TRANSIT_TO_BACK;
import static android.view.WindowManager.TRANSIT_TO_FRONT;
import static android.window.TransitionInfo.FLAG_IS_VOICE_INTERACTION;
import static android.window.TransitionInfo.FLAG_STARTING_WINDOW_TRANSFER_RECIPIENT;
import static com.android.internal.policy.TransitionAnimation.MAX_ANIMATION_DURATION;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Rect;
import android.os.Handler;
import android.os.UserHandle;
import android.provider.Settings;
import android.view.WindowManager;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationSet;
import android.view.animation.Interpolator;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.view.animation.ScaleAnimation;
import android.view.animation.TranslateAnimation;
import android.window.TransitionInfo;

import com.android.wm.shell.shared.TransitionUtil;

/** The app, activity and system animations that can be picked in ZeroOne Hub. */
class ZeroOneTransitionAnimations {
    private final Context mContext;
    private final Handler mMainHandler;
    private final CounterRotatorHelper mRotator;

    ZeroOneTransitionAnimations(@NonNull Context context, @NonNull Handler mainHandler,
            @NonNull CounterRotatorHelper rotator) {
        mContext = context;
        mMainHandler = mainHandler;
        mRotator = rotator;
    }

    /** Speeds up or slows down an animation of Google the way the chosen preset does it. */
    void applyPreset(@Nullable Animation a, @WindowManager.TransitionType int type,
            @NonNull TransitionInfo info, boolean isDreamTransition) {
        final AnimationPreset preset = mAnimationPreset;
        if (a != null && preset != null && !info.isKeyguardGoingAway()
                && type != TRANSIT_KEYGUARD_UNOCCLUDE && !isDreamTransition) {
            applyAnimationPreset(a, preset);
        }
    }

    @Nullable private volatile AnimationPreset mAnimationPreset = null;
    private volatile int mAppOpenAnim = 0;

    private volatile int mAppCloseAnim = 0;
    private volatile int mActivityAnim = 0;

    private static final class AnimationPreset {
        final float durationScale;
        final Interpolator interpolator;

        AnimationPreset(float durationScale, Interpolator interpolator) {
            this.durationScale = durationScale;
            this.interpolator = interpolator;
        }
    }

    private static final AnimationPreset PRESET_COLOROS =
            new AnimationPreset(0.88f, new PathInterpolator(0.18f, 0.90f, 0.14f, 1.00f));

    private static final AnimationPreset PRESET_IOS =
            new AnimationPreset(0.96f, new PathInterpolator(0.22f, 1.00f, 0.36f, 1.00f));

    private static final AnimationPreset PRESET_HYPEROS =
            new AnimationPreset(0.78f, new PathInterpolator(0.12f, 0.96f, 0.16f, 1.00f));

    private static final AnimationPreset PRESET_ONEUI =
            new AnimationPreset(0.92f, new PathInterpolator(0.22f, 0.25f, 0.00f, 1.00f));

    private static final AnimationPreset PRESET_TURBO =
            new AnimationPreset(0.56f, new PathInterpolator(0.08f, 0.92f, 0.16f, 1.00f));

    /** Follows the choices of ZeroOne Hub. */
    void registerAnimationPresetObserver() {
        try {
            final ContentObserver animObserver = new ContentObserver(mMainHandler) {
                @Override
                public void onChange(boolean selfChange) {
                    updateAnimationPreset();
                }
            };
            mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.SYSTEM_ANIMATION_PRESET),
                    false, animObserver, UserHandle.USER_ALL);
            mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ZEROONE_ANIM_APP_OPEN),
                    false, animObserver, UserHandle.USER_ALL);
            mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ZEROONE_ANIM_APP_CLOSE),
                    false, animObserver, UserHandle.USER_ALL);
            mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(Settings.System.ZEROONE_ANIM_ACTIVITY),
                    false, animObserver, UserHandle.USER_ALL);
            updateAnimationPreset();
        } catch (Throwable ignored) {
            mAnimationPreset = null;
            mAppOpenAnim = 0;
            mAppCloseAnim = 0;
            mActivityAnim = 0;
        }
    }

    private void updateAnimationPreset() {
        String key;
        try {
            final android.content.ContentResolver cr = mContext.getContentResolver();
            key = Settings.System.getStringForUser(
                    cr, Settings.System.SYSTEM_ANIMATION_PRESET, UserHandle.USER_CURRENT);
            mAppOpenAnim = Settings.System.getIntForUser(
                    cr, Settings.System.ZEROONE_ANIM_APP_OPEN, 0, UserHandle.USER_CURRENT);
            mAppCloseAnim = Settings.System.getIntForUser(
                    cr, Settings.System.ZEROONE_ANIM_APP_CLOSE, 0, UserHandle.USER_CURRENT);
            mActivityAnim = Settings.System.getIntForUser(
                    cr, Settings.System.ZEROONE_ANIM_ACTIVITY, 0, UserHandle.USER_CURRENT);
        } catch (Throwable ignored) {
            key = null;
            mAppOpenAnim = 0;
            mAppCloseAnim = 0;
            mActivityAnim = 0;
        }
        mAnimationPreset = resolveAnimationPreset(key);
    }

    @Nullable
    private static AnimationPreset resolveAnimationPreset(@Nullable String key) {
        if (key == null) return null;
        return switch (key) {
            case "coloros" -> PRESET_COLOROS;
            case "ios" -> PRESET_IOS;
            case "hyperos" -> PRESET_HYPEROS;
            case "oneui" -> PRESET_ONEUI;
            case "turbo" -> PRESET_TURBO;
            default -> null;
        };
    }

    private static void applyAnimationPreset(
            @NonNull Animation a, @NonNull AnimationPreset preset) {
        a.scaleCurrentDuration(preset.durationScale);
        applyInterpolatorToMotion(a, preset.interpolator);
    }

    private static void applyInterpolatorToMotion(
            @NonNull Animation a, @NonNull Interpolator interpolator) {
        if (a instanceof AlphaAnimation) {
            return;
        }
        if (a instanceof AnimationSet set) {
            for (Animation child : set.getAnimations()) {
                applyInterpolatorToMotion(child, interpolator);
            }
            return;
        }
        a.setInterpolator(interpolator);
    }

    @Nullable
    private Animation loadZeroOneCustomAnimation(int type, boolean isTask, boolean isActivity,
            boolean isOpeningType, boolean enter, boolean isDreamTransition) {
        if (isDreamTransition) return null;
        if (isTask) {
            final int style = isOpeningType ? mAppOpenAnim : mAppCloseAnim;
            if (style <= 0) return null;
            return isOpeningType
                    ? buildAppOpenAnimation(style, enter)
                    : buildAppCloseAnimation(style, enter);
        }
        if (mActivityAnim > 0 && (isActivity || type == TRANSIT_OPEN || type == TRANSIT_CLOSE
                || type == TRANSIT_TO_FRONT || type == TRANSIT_TO_BACK)) {
            return buildActivityAnimation(mActivityAnim, isOpeningType, enter);
        }
        return null;
    }

    /**
     * The app or activity animation picked in ZeroOne Hub, for the changes that would otherwise get
     * the animation of the window's style. Null leaves the change to {@link
     * TransitionAnimationHelper#loadAnimation}.
     */
    @Nullable
    Animation loadZeroOneAnimation(@WindowManager.TransitionType int type,
            @NonNull TransitionInfo info, @NonNull TransitionInfo.Change change,
            boolean isDreamTransition, float durationScale) {
        if (mAppOpenAnim <= 0 && mAppCloseAnim <= 0 && mActivityAnim <= 0) return null;
        final int changeMode = change.getMode();
        final int changeFlags = change.getFlags();
        final boolean isOpeningType = TransitionUtil.isOpeningType(type);
        final boolean enter = TransitionUtil.isOpeningType(changeMode);
        final boolean isTask = change.getTaskInfo() != null;
        final TransitionInfo.AnimationOptions options = change.getAnimationOptions();
        final int overrideType = options != null ? options.getType() : ANIM_NONE;
        if (info.isKeyguardGoingAway() || type == TRANSIT_KEYGUARD_UNOCCLUDE
                || type == TRANSIT_RELAUNCH || changeMode == TRANSIT_CHANGE
                || (changeFlags & FLAG_IS_VOICE_INTERACTION) != 0
                || ((changeFlags & FLAG_STARTING_WINDOW_TRANSFER_RECIPIENT) != 0 && isOpeningType)
                || (overrideType != ANIM_NONE && overrideType != ANIM_FROM_STYLE
                        && !(overrideType == ANIM_CUSTOM && isTask
                                && !options.getOverrideTaskTransition())
                        && !(overrideType == ANIM_OPEN_CROSS_PROFILE_APPS && !enter))) {
            return null;
        }
        final Animation a = loadZeroOneCustomAnimation(type, isTask,
                change.getActivityComponent() != null, isOpeningType, enter, isDreamTransition);
        if (a == null) return null;
        final Rect endBounds = TransitionUtil.isClosingType(changeMode)
                ? mRotator.getEndBoundsInStartRotation(change)
                : change.getEndAbsBounds();
        final Rect animationRange = TransitionUtil.isClosingType(changeMode)
                ? change.getStartAbsBounds() : change.getEndAbsBounds();
        a.initialize(animationRange.width(), animationRange.height(),
                endBounds.width(), endBounds.height());
        a.restrictDuration(MAX_ANIMATION_DURATION);
        a.scaleCurrentDuration(durationScale);
        return a;
    }

    private static Animation buildScaleSlideFade(
            float fromScale, float toScale,
            float fromX, float toX, float fromY, float toY,
            float fromAlpha, float toAlpha,
            long durationMs, @NonNull Interpolator interp) {
        AnimationSet set = new AnimationSet(false);
        if (fromScale != 1f || toScale != 1f) {
            ScaleAnimation s = new ScaleAnimation(
                    fromScale, toScale, fromScale, toScale,
                    Animation.RELATIVE_TO_SELF, 0.5f, Animation.RELATIVE_TO_SELF, 0.5f);
            s.setDuration(durationMs);
            s.setInterpolator(interp);
            set.addAnimation(s);
        }
        if (fromX != toX || fromY != toY) {
            TranslateAnimation t = new TranslateAnimation(
                    Animation.RELATIVE_TO_SELF, fromX, Animation.RELATIVE_TO_SELF, toX,
                    Animation.RELATIVE_TO_SELF, fromY, Animation.RELATIVE_TO_SELF, toY);
            t.setDuration(durationMs);
            t.setInterpolator(interp);
            set.addAnimation(t);
        }
        if (fromAlpha != toAlpha) {
            AlphaAnimation al = new AlphaAnimation(fromAlpha, toAlpha);
            al.setDuration(Math.max(110L, (long) (durationMs * 0.65f)));
            al.setInterpolator(new PathInterpolator(0.2f, 0.0f, 0.2f, 1.0f));
            set.addAnimation(al);
        }
        set.setZAdjustment(Animation.ZORDER_NORMAL);
        return set;
    }

    private static Animation buildAppOpenAnimation(int style, boolean enter) {
        final Interpolator colorOs = new PathInterpolator(0.18f, 0.90f, 0.14f, 1.00f);
        final Interpolator ios = new PathInterpolator(0.22f, 1.00f, 0.36f, 1.00f);
        final Interpolator hyperOs = new OvershootInterpolator(0.55f);
        final Interpolator oneUi = new PathInterpolator(0.22f, 0.88f, 0.18f, 1.00f);
        final Interpolator originOs = new OvershootInterpolator(0.85f);
        final Interpolator pixelExp = new PathInterpolator(0.05f, 0.70f, 0.10f, 1.00f);
        final Interpolator nothingOs = new PathInterpolator(0.20f, 0.00f, 0.00f, 1.00f);
        final Interpolator bounce = new OvershootInterpolator(1.25f);

        return switch (style) {
            case 1 -> enter // ColorOS 17
                    ? buildScaleSlideFade(0.86f, 1f, 0f, 0f, 0.04f, 0f, 0.20f, 1f, 340, colorOs)
                    : buildScaleSlideFade(1f, 0.95f, 0f, 0f, 0f, 0f, 1f, 0.85f, 320, colorOs);
            case 2 -> enter // iOS
                    ? buildScaleSlideFade(0.82f, 1f, 0f, 0f, 0f, 0f, 0.15f, 1f, 360, ios)
                    : buildScaleSlideFade(1f, 0.94f, 0f, 0f, 0f, 0f, 1f, 0.82f, 340, ios);
            case 3 -> enter // HyperOS
                    ? buildScaleSlideFade(0.84f, 1f, 0f, 0f, 0.03f, 0f, 0.25f, 1f, 300, hyperOs)
                    : buildScaleSlideFade(1f, 0.96f, 0f, 0f, 0f, 0f, 1f, 0.88f, 280, colorOs);
            case 4 -> enter // OneUI
                    ? buildScaleSlideFade(0.88f, 1f, 0f, 0f, 0.05f, 0f, 0.10f, 1f, 350, oneUi)
                    : buildScaleSlideFade(1f, 0.96f, 0f, 0f, 0f, 0f, 1f, 0.88f, 330, oneUi);
            case 5 -> enter // OriginOS
                    ? buildScaleSlideFade(0.80f, 1f, 0f, 0f, 0.07f, 0f, 0.10f, 1f, 330, originOs)
                    : buildScaleSlideFade(1f, 0.93f, 0f, 0f, 0f, 0f, 1f, 0.82f, 310, colorOs);
            case 6 -> enter // Pixel Expressive
                    ? buildScaleSlideFade(0.85f, 1f, 0f, 0f, 0.06f, 0f, 0.0f, 1f, 340, pixelExp)
                    : buildScaleSlideFade(1f, 0.95f, 0f, 0f, 0f, 0f, 1f, 0.85f, 320, pixelExp);
            case 7 -> enter // Nothing OS
                    ? buildScaleSlideFade(0.93f, 1f, 0f, 0f, 0f, 0f, 0.30f, 1f, 210, nothingOs)
                    : buildScaleSlideFade(1f, 0.98f, 0f, 0f, 0f, 0f, 1f, 0.90f, 200, nothingOs);
            case 8 -> enter // Slide Up
                    ? buildScaleSlideFade(1f, 1f, 0f, 0f, 1.0f, 0f, 1f, 1f, 320, colorOs)
                    : buildScaleSlideFade(1f, 0.95f, 0f, 0f, 0f, 0f, 1f, 0.80f, 320, colorOs);
            case 9 -> enter // Slide Left
                    ? buildScaleSlideFade(1f, 1f, 1.0f, 0f, 0f, 0f, 1f, 1f, 300, colorOs)
                    : buildScaleSlideFade(1f, 1f, 0f, -0.28f, 0f, 0f, 1f, 0.80f, 300, colorOs);
            case 10 -> enter // Pop Bounce
                    ? buildScaleSlideFade(0.72f, 1f, 0f, 0f, 0f, 0f, 0.0f, 1f, 340, bounce)
                    : buildScaleSlideFade(1f, 0.94f, 0f, 0f, 0f, 0f, 1f, 0.82f, 300, colorOs);
            default -> enter // 11: Depth Rise
                    ? buildScaleSlideFade(0.76f, 1f, 0f, 0f, 0.18f, 0f, 0.0f, 1f, 360, ios)
                    : buildScaleSlideFade(1f, 0.90f, 0f, 0f, 0f, 0f, 1f, 0.70f, 340, ios);
        };
    }

    private static Animation buildAppCloseAnimation(int style, boolean enter) {
        final Interpolator colorOs = new PathInterpolator(0.18f, 0.90f, 0.14f, 1.00f);
        final Interpolator ios = new PathInterpolator(0.22f, 1.00f, 0.36f, 1.00f);
        final Interpolator hyperOs = new PathInterpolator(0.20f, 0.94f, 0.22f, 1.00f);
        final Interpolator oneUi = new PathInterpolator(0.22f, 0.88f, 0.18f, 1.00f);
        final Interpolator pixelExp = new PathInterpolator(0.05f, 0.70f, 0.10f, 1.00f);
        final Interpolator nothingOs = new PathInterpolator(0.20f, 0.00f, 0.00f, 1.00f);

        return switch (style) {
            case 1 -> enter // ColorOS 17
                    ? buildScaleSlideFade(0.95f, 1f, 0f, 0f, 0f, 0f, 0.85f, 1f, 320, colorOs)
                    : buildScaleSlideFade(1f, 0.86f, 0f, 0f, 0f, 0.04f, 1f, 0.0f, 320, colorOs);
            case 2 -> enter // iOS
                    ? buildScaleSlideFade(0.94f, 1f, 0f, 0f, 0f, 0f, 0.82f, 1f, 340, ios)
                    : buildScaleSlideFade(1f, 0.82f, 0f, 0f, 0f, 0f, 1f, 0.0f, 340, ios);
            case 3 -> enter // HyperOS
                    ? buildScaleSlideFade(0.96f, 1f, 0f, 0f, 0f, 0f, 0.88f, 1f, 270, hyperOs)
                    : buildScaleSlideFade(1f, 0.84f, 0f, 0f, 0f, 0.03f, 1f, 0.0f, 270, hyperOs);
            case 4 -> enter // OneUI
                    ? buildScaleSlideFade(0.96f, 1f, 0f, 0f, 0f, 0f, 0.88f, 1f, 330, oneUi)
                    : buildScaleSlideFade(1f, 0.88f, 0f, 0f, 0f, 0.05f, 1f, 0.0f, 330, oneUi);
            case 5 -> enter // OriginOS
                    ? buildScaleSlideFade(0.93f, 1f, 0f, 0f, 0f, 0f, 0.82f, 1f, 310, colorOs)
                    : buildScaleSlideFade(1f, 0.80f, 0f, 0f, 0f, 0.08f, 1f, 0.0f, 310, colorOs);
            case 6 -> enter // Pixel Expressive
                    ? buildScaleSlideFade(0.95f, 1f, 0f, 0f, 0f, 0f, 0.85f, 1f, 320, pixelExp)
                    : buildScaleSlideFade(1f, 0.85f, 0f, 0f, 0f, 0.06f, 1f, 0.0f, 320, pixelExp);
            case 7 -> enter // Nothing OS
                    ? buildScaleSlideFade(0.98f, 1f, 0f, 0f, 0f, 0f, 0.90f, 1f, 190, nothingOs)
                    : buildScaleSlideFade(1f, 0.92f, 0f, 0f, 0f, 0f, 1f, 0.0f, 190, nothingOs);
            case 8 -> enter // Slide Down
                    ? buildScaleSlideFade(0.95f, 1f, 0f, 0f, 0f, 0f, 0.80f, 1f, 300, colorOs)
                    : buildScaleSlideFade(1f, 1f, 0f, 0f, 0f, 1.0f, 1f, 1f, 300, colorOs);
            case 9 -> enter // Slide Right
                    ? buildScaleSlideFade(1f, 1f, -0.28f, 0f, 0f, 0f, 0.80f, 1f, 290, colorOs)
                    : buildScaleSlideFade(1f, 1f, 0f, 1.0f, 0f, 0f, 1f, 1f, 290, colorOs);
            case 10 -> enter // Shrink Fade
                    ? buildScaleSlideFade(0.94f, 1f, 0f, 0f, 0f, 0f, 0.80f, 1f, 320, ios)
                    : buildScaleSlideFade(1f, 0.65f, 0f, 0f, 0f, 0f, 1f, 0.0f, 320, ios);
            default -> enter // 11: Depth Sink
                    ? buildScaleSlideFade(0.90f, 1f, 0f, 0f, 0f, 0f, 0.70f, 1f, 340, ios)
                    : buildScaleSlideFade(1f, 0.74f, 0f, 0f, 0f, 0.14f, 1f, 0.0f, 340, ios);
        };
    }

    private static Animation buildActivityAnimation(
            int style, boolean isOpeningType, boolean enter) {
        final Interpolator colorOs = new PathInterpolator(0.18f, 0.90f, 0.14f, 1.00f);
        final Interpolator ios = new PathInterpolator(0.22f, 1.00f, 0.36f, 1.00f);
        final Interpolator hyperOs = new PathInterpolator(0.20f, 0.96f, 0.22f, 1.00f);
        final Interpolator oneUi = new PathInterpolator(0.22f, 0.88f, 0.18f, 1.00f);
        final Interpolator fly = new OvershootInterpolator(0.75f);

        return switch (style) {
            case 1 -> isOpeningType // ColorOS Fluid
                    ? (enter ? buildScaleSlideFade(1f, 1f, 1.0f, 0f, 0f, 0f, 1f, 1f, 310, colorOs)
                             : buildScaleSlideFade(1f, 0.97f, 0f, -0.22f, 0f, 0f, 1f, 0.82f, 310, colorOs))
                    : (enter ? buildScaleSlideFade(0.97f, 1f, -0.22f, 0f, 0f, 0f, 0.82f, 1f, 300, colorOs)
                             : buildScaleSlideFade(1f, 1f, 0f, 1.0f, 0f, 0f, 1f, 1f, 300, colorOs));
            case 2 -> isOpeningType // iOS Parallax
                    ? (enter ? buildScaleSlideFade(1f, 1f, 1.0f, 0f, 0f, 0f, 1f, 1f, 350, ios)
                             : buildScaleSlideFade(1f, 1f, 0f, -0.30f, 0f, 0f, 1f, 0.78f, 350, ios))
                    : (enter ? buildScaleSlideFade(1f, 1f, -0.30f, 0f, 0f, 0f, 0.78f, 1f, 330, ios)
                             : buildScaleSlideFade(1f, 1f, 0f, 1.0f, 0f, 0f, 1f, 1f, 330, ios));
            case 3 -> isOpeningType // HyperOS Glide
                    ? (enter ? buildScaleSlideFade(0.98f, 1f, 0.90f, 0f, 0f, 0f, 0.35f, 1f, 270, hyperOs)
                             : buildScaleSlideFade(1f, 0.96f, 0f, -0.18f, 0f, 0f, 1f, 0.84f, 270, hyperOs))
                    : (enter ? buildScaleSlideFade(0.96f, 1f, -0.18f, 0f, 0f, 0f, 0.84f, 1f, 260, hyperOs)
                             : buildScaleSlideFade(1f, 0.98f, 0f, 0.90f, 0f, 0f, 1f, 0.20f, 260, hyperOs));
            case 4 -> isOpeningType // OneUI Slide
                    ? (enter ? buildScaleSlideFade(1f, 1f, 1.0f, 0f, 0f, 0f, 0.5f, 1f, 340, oneUi)
                             : buildScaleSlideFade(1f, 0.98f, 0f, -0.25f, 0f, 0f, 1f, 0.85f, 340, oneUi))
                    : (enter ? buildScaleSlideFade(0.98f, 1f, -0.25f, 0f, 0f, 0f, 0.85f, 1f, 320, oneUi)
                             : buildScaleSlideFade(1f, 1f, 0f, 1.0f, 0f, 0f, 1f, 0.5f, 320, oneUi));
            case 5 -> isOpeningType // Slide Vertical
                    ? (enter ? buildScaleSlideFade(1f, 1f, 0f, 0f, 1.0f, 0f, 1f, 1f, 320, colorOs)
                             : buildScaleSlideFade(1f, 0.96f, 0f, 0f, 0f, -0.05f, 1f, 0.82f, 320, colorOs))
                    : (enter ? buildScaleSlideFade(0.96f, 1f, 0f, 0f, -0.05f, 0f, 0.82f, 1f, 300, colorOs)
                             : buildScaleSlideFade(1f, 1f, 0f, 0f, 0f, 1.0f, 1f, 1f, 300, colorOs));
            case 6 -> isOpeningType // Cross Zoom
                    ? (enter ? buildScaleSlideFade(0.88f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 300, colorOs)
                             : buildScaleSlideFade(1f, 1.06f, 0f, 0f, 0f, 0f, 1f, 0f, 300, colorOs))
                    : (enter ? buildScaleSlideFade(1.06f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 290, colorOs)
                             : buildScaleSlideFade(1f, 0.88f, 0f, 0f, 0f, 0f, 1f, 0f, 290, colorOs));
            case 7 -> enter // Fade
                    ? buildScaleSlideFade(1f, 1f, 0f, 0f, 0f, 0f, 0f, 1f, 220, colorOs)
                    : buildScaleSlideFade(1f, 1f, 0f, 0f, 0f, 0f, 1f, 0f, 220, colorOs);
            case 8 -> isOpeningType // Push Depth
                    ? (enter ? buildScaleSlideFade(1f, 1f, 1.0f, 0f, 0f, 0f, 1f, 1f, 330, ios)
                             : buildScaleSlideFade(1f, 0.90f, 0f, 0f, 0f, 0f, 1f, 0.65f, 330, ios))
                    : (enter ? buildScaleSlideFade(0.90f, 1f, 0f, 0f, 0f, 0f, 0.65f, 1f, 310, ios)
                             : buildScaleSlideFade(1f, 1f, 0f, 1.0f, 0f, 0f, 1f, 1f, 310, ios));
            default -> isOpeningType // 9: Fly In
                    ? (enter ? buildScaleSlideFade(0.92f, 1f, 0.85f, 0f, 0f, 0f, 0.2f, 1f, 300, fly)
                             : buildScaleSlideFade(1f, 0.95f, 0f, -0.20f, 0f, 0f, 1f, 0.8f, 280, colorOs))
                    : (enter ? buildScaleSlideFade(0.95f, 1f, -0.20f, 0f, 0f, 0f, 0.8f, 1f, 280, colorOs)
                             : buildScaleSlideFade(1f, 0.92f, 0f, 0.85f, 0f, 0f, 1f, 0.2f, 280, colorOs));
        };
    }
}
