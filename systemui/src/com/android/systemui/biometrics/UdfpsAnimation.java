/**
 * Copyright (C) 2019 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.biometrics;

import static android.content.Intent.ACTION_USER_SWITCHED;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.PixelFormat;
import android.hardware.fingerprint.FingerprintSensorPropertiesInternal;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.DisplayUtils;
import android.util.Log;
import android.util.MathUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

import com.android.systemui.Dependency;
import com.android.systemui.res.R;
import com.android.systemui.statusbar.policy.KeyguardStateController;

public class UdfpsAnimation extends View {

    private static final boolean DEBUG = false;
    private static final String LOG_TAG = "UdfpsAnimations";

    private Context mContext;
    private int mAnimationSize;
    private final UdfpsFramePlayer mPlayer;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    /** Goes up when another animation is being read, so that the one before is dropped. */
    private int mLoad;
    /** The finger is on the sensor. The animation may still have to be read. */
    private boolean mRequested;

    private final WindowManager.LayoutParams mAnimParams = new WindowManager.LayoutParams();
    private WindowManager mWindowManager;

    private boolean mIsKeyguard;

    private static final String UDFPS_ANIMATIONS_PACKAGE = "org.derpfest.overlay.customization.udfps.animations";

    private final KeyguardStateController mKeyguardStateController;
    private final FingerprintSensorPropertiesInternal mProps;

    private boolean mAnimationAdded = false;

    private final KeyguardStateController.Callback keyguardStateCallback = new KeyguardStateController.Callback() {
        @Override
        public void onKeyguardFadingAwayChanged() {
            removeAnimation();
        }
        @Override
        public void onKeyguardGoingAwayChanged() {
            removeAnimation();
        }
    };

    private BroadcastReceiver mIntentReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            final String action = intent.getAction();
            if (Intent.ACTION_USER_SWITCHED.equals(action)) {
                updateAnimationStyle();
            }
        }
    };

    private final ContentObserver mAnimStyleObserver = new ContentObserver(mHandler) {
        @Override
        public void onChange(boolean selfChange, Uri uri) {
            if (Settings.System.getUriFor(Settings.System.UDFPS_ANIM_STYLE).equals(uri)) {
                updateAnimationStyle();
            } else {
                updatePosition();
            }
        }
    };

    public UdfpsAnimation(Context context, WindowManager windowManager,
           FingerprintSensorPropertiesInternal props) {
        super(context);
        mContext = context;
        mProps = props;

        mWindowManager = windowManager;

        mKeyguardStateController = Dependency.get(KeyguardStateController.class);

        mAnimParams.format = PixelFormat.TRANSLUCENT;
        mAnimParams.type = WindowManager.LayoutParams.TYPE_VOLUME_OVERLAY; // it must be behind Udfps icon
        mAnimParams.flags =  WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        mAnimParams.gravity = Gravity.TOP | Gravity.LEFT;
        // The place is counted from the edges of the display, not from below the status bar
        mAnimParams.setFitInsetsTypes(0);
        mAnimParams.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        mAnimParams.setTitle("UdfpsAnimation");
        // TYPE_VOLUME_OVERLAY is not trusted by type, and the input dispatcher drops every touch
        // that goes to an app below an untrusted window, even when that window is not touchable
        mAnimParams.setTrustedOverlay();

        mPlayer = new UdfpsFramePlayer(this);
        updatePosition();
    }

    private void addAnimation() {
        if (!mAnimationAdded) {
            IntentFilter filter = new IntentFilter(ACTION_USER_SWITCHED);
            mContext.registerReceiverAsUser(mIntentReceiver, UserHandle.ALL, filter, null, null);

            for (String key : new String[] {Settings.System.UDFPS_ANIM_STYLE,
                    Settings.System.UDFPS_ANIM_SIZE, Settings.System.UDFPS_ANIM_OFFSET}) {
                mContext.getContentResolver().registerContentObserver(
                        Settings.System.getUriFor(key), false, mAnimStyleObserver,
                        UserHandle.USER_ALL);
            }

            mKeyguardStateController.addCallback(keyguardStateCallback);
            mAnimationAdded = true;
            updateAnimationStyle();
        }
    }

    private void updateAnimationStyle() {
        final int load = ++mLoad;
        UdfpsFramePlayer.inBackground(() -> {
            final int style = Settings.System.getIntForUser(mContext.getContentResolver(),
                    Settings.System.UDFPS_ANIM_STYLE, 0, UserHandle.USER_CURRENT);
            final UdfpsFramePlayer.Frames frames = style > 0 ? readFrames(style) : null;
            mHandler.post(() -> {
                if (load != mLoad || !mAnimationAdded) return;
                final boolean requested = mRequested;
                hide();
                mPlayer.setFrames(frames);
                updatePosition();
                if (requested) show();
            });
        });
    }

    private UdfpsFramePlayer.Frames readFrames(int style) {
        try {
            final Resources resources = mContext.getPackageManager()
                    .getResourcesForApplication(UDFPS_ANIMATIONS_PACKAGE);
            final int list = resources.getIdentifier("udfps_animation_styles", "array",
                    UDFPS_ANIMATIONS_PACKAGE);
            final String[] names = list == 0 ? new String[0] : resources.getStringArray(list);
            if (style >= names.length) return null;
            final int id = resources.getIdentifier(names[style], "drawable",
                    UDFPS_ANIMATIONS_PACKAGE);
            return id == 0 ? null : UdfpsFramePlayer.Frames.read(resources, id);
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            Log.w(LOG_TAG, "Cannot read animation " + style, e);
            return null;
        }
    }

    public boolean isAnimationEnabled() {
        return mPlayer.hasFrames();
    }

    private float getDisplayFactor() {
        return DisplayUtils.getScaleFactor(mContext);
    }

    /** Puts the middle of the animation on the sensor. */
    public void updatePosition() {
        final Resources resources = mContext.getResources();
        final int size = setting(Settings.System.UDFPS_ANIM_SIZE, 100, 50, 150);
        final int lower = setting(Settings.System.UDFPS_ANIM_OFFSET, 0, -50, 50);
        mAnimationSize =
                resources.getDimensionPixelSize(R.dimen.udfps_animation_size) * size / 100;

        // The sensor is given in the pixels of the panel, whatever resolution is chosen
        final float scaleFactor = getDisplayFactor();
        final float x = mProps.getLocation().sensorLocationX * scaleFactor;
        final float y = mProps.getLocation().sensorLocationY * scaleFactor
                + resources.getDimensionPixelSize(R.dimen.udfps_animation_offset) * scaleFactor
                + lower * resources.getDisplayMetrics().density;
        mAnimParams.width = mAnimationSize;
        mAnimParams.height = mAnimationSize;
        mAnimParams.x = Math.round(x - mAnimationSize / 2f);
        mAnimParams.y = Math.round(y - mAnimationSize / 2f);
        if (DEBUG) Log.d(LOG_TAG, "updatePosition: " + mAnimParams);

        if (isWindowAdded()) {
            try {
                mWindowManager.updateViewLayout(this, mAnimParams);
            } catch (RuntimeException e) {
                Log.e(LOG_TAG, "Error moving animation window", e);
            }
        }
    }

    private int setting(String key, int normal, int min, int max) {
        return MathUtils.constrain(Settings.System.getIntForUser(mContext.getContentResolver(),
                key, normal, UserHandle.USER_CURRENT), min, max);
    }

    /**
     * Whether the window was added. The parent is set by addView() itself, while
     * isAttachedToWindow() only turns true on the first frame: a finger that is lifted before that
     * would leave the window on the screen.
     */
    private boolean isWindowAdded() {
        return getParent() != null;
    }

    public void show() {
        if (!mIsKeyguard) return;
        mRequested = true;
        if (!mPlayer.hasFrames() || isWindowAdded()) return;

        try {
            mWindowManager.addView(this, mAnimParams);
            mPlayer.start();
        } catch (RuntimeException e) {
            Log.e(LOG_TAG, "Error adding animation window", e);
        }
    }

    public void hide() {
        mRequested = false;
        mPlayer.stop();

        if (!isWindowAdded()) {
            return;
        }
        try {
            mWindowManager.removeViewImmediate(this);
        } catch (RuntimeException e) {
            Log.e(LOG_TAG, "Error removing animation window", e);
        }
    }

    public void removeAnimation() {
        hide();
        if (mAnimationAdded) {
            mContext.getContentResolver().unregisterContentObserver(mAnimStyleObserver);
            mContext.unregisterReceiver(mIntentReceiver);
            mKeyguardStateController.removeCallback(keyguardStateCallback);
            mAnimationAdded = false;
            // Nothing of it stays in the memory while the phone is in use
            mLoad++;
            mPlayer.setFrames(null);
        }
    }

    public void setIsKeyguard(boolean isKeyguard) {
        mIsKeyguard = isKeyguard;
        if (mIsKeyguard) {
            addAnimation();
        } else {
            removeAnimation();
        }
    }
}
