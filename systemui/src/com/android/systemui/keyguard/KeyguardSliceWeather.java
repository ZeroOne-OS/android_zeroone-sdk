/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.keyguard;

import android.app.smartspace.SmartspaceAction;
import android.app.smartspace.SmartspaceConfig;
import android.app.smartspace.SmartspaceManager;
import android.app.smartspace.SmartspaceSession;
import android.app.smartspace.SmartspaceTarget;
import android.app.smartspace.uitemplatedata.BaseTemplateData;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import androidx.core.graphics.drawable.IconCompat;
import androidx.slice.builders.ListBuilder.RowBuilder;
import androidx.slice.builders.ListBuilder;

import com.android.systemui.plugins.BcSmartspaceDataPlugin;
import com.android.systemui.plugins.keyguard.data.model.WeatherData;
import com.android.systemui.settings.UserTracker;

import java.util.List;

/** The weather below the clock of the lock screen, from the smartspace of the system. */
final class KeyguardSliceWeather {
    private static final String TAG = "KgdSliceWeather";

    // Also the lock of the weather: the rows are built with it held
    private final KeyguardSliceProvider mProvider;
    private final Handler mHandler;

    private final Uri mWeatherUri = Uri.parse(KeyguardSliceProvider.KEYGUARD_WEATHER_URI);

    private static final int MAX_WEATHER_ICON_SIZE_PX = 96;

    private volatile boolean mWeatherEnabled;
    private CharSequence mWeatherText;

    private IconCompat mWeatherIcon;
    private long mWeatherCreationTimeMillis = -1L;

    private SmartspaceSession mSmartspaceSession;
    private boolean mWeatherObserverRegistered;

    KeyguardSliceWeather(KeyguardSliceProvider provider, Handler handler) {
        mProvider = provider;
        mHandler = handler;
    }

    private final ContentObserver mWeatherSettingsObserver =
            new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override
        public void onChange(boolean selfChange) {
            updateWeatherSettingAndSession();
        }
    };

    private final UserTracker.Callback mUserTrackerCallback = new UserTracker.Callback() {
        @Override
        public void onUserChanged(int newUser, Context userContext) {
            reconnectWeatherSession();
        }
    };

    private final SmartspaceSession.OnTargetsAvailableListener mSmartspaceListener =
            this::onSmartspaceTargetsAvailable;

    /** Adds the row of the weather. */
    void addWeatherLocked(ListBuilder builder) {
        if (!mWeatherEnabled || TextUtils.isEmpty(mWeatherText)) {
            return;
        }
        RowBuilder weatherRow = new RowBuilder(mWeatherUri)
                .setTitle(mWeatherText);
        if (mWeatherIcon != null) {
            weatherRow.addEndItem(mWeatherIcon, ListBuilder.ICON_IMAGE);
        }
        builder.addRow(weatherRow);
    }

    void registerWeatherUpdates() {
        if (mProvider.mContentResolver != null && !mWeatherObserverRegistered) {
            try {
                mProvider.mContentResolver.registerContentObserver(
                        Settings.Secure.getUriFor(Settings.Secure.LOCK_SCREEN_WEATHER_ENABLED),
                        false,
                        mWeatherSettingsObserver,
                        UserHandle.USER_ALL);
                mWeatherObserverRegistered = true;
            } catch (Exception e) {
                Log.w(TAG, "Failed to register lockscreen weather observer", e);
            }
        }
        if (mProvider.mUserTracker != null) {
            mProvider.mUserTracker.addCallback(mUserTrackerCallback, mHandler::post);
        }
        updateWeatherSettingAndSession();
    }

    void unregisterWeatherUpdates() {
        if (mWeatherObserverRegistered && mProvider.mContentResolver != null) {
            try {
                mProvider.mContentResolver.unregisterContentObserver(mWeatherSettingsObserver);
            } catch (Exception e) {
                Log.w(TAG, "Failed to unregister lockscreen weather observer", e);
            }
            mWeatherObserverRegistered = false;
        }
        if (mProvider.mUserTracker != null) {
            mProvider.mUserTracker.removeCallback(mUserTrackerCallback);
        }
        disconnectWeatherSession();
    }

    private Context getWeatherUserContext() {
        if (mProvider.mUserTracker != null && mProvider.mUserTracker.getUserContext() != null) {
            return mProvider.mUserTracker.getUserContext();
        }
        return mProvider.getContext();
    }

    private boolean isWeatherEnabledForCurrentUser() {
        if (mProvider.mContentResolver == null) {
            return false;
        }
        final int userId = mProvider.mUserTracker != null
                ? mProvider.mUserTracker.getUserId()
                : UserHandle.USER_CURRENT;
        return Settings.Secure.getIntForUser(
                mProvider.mContentResolver,
                Settings.Secure.LOCK_SCREEN_WEATHER_ENABLED,
                1,
                userId) == 1;
    }

    private void updateWeatherSettingAndSession() {
        final boolean enabled = isWeatherEnabledForCurrentUser();
        final boolean changed;
        synchronized (mProvider) {
            changed = mWeatherEnabled != enabled;
            mWeatherEnabled = enabled;
            if (!enabled) {
                mWeatherText = null;
                mWeatherIcon = null;
                mWeatherCreationTimeMillis = -1L;
            }
        }
        if (enabled) {
            ensureWeatherSessionConnected();
        } else {
            disconnectWeatherSession();
        }
        if (changed) {
            mProvider.notifyChange();
        }
    }

    void reconnectWeatherSession() {
        disconnectWeatherSession();
        updateWeatherSettingAndSession();
    }

    void ensureWeatherSessionConnected() {
        if (!mWeatherEnabled) {
            return;
        }
        synchronized (mProvider) {
            if (mSmartspaceSession != null) {
                if (TextUtils.isEmpty(mWeatherText)) {
                    try {
                        mSmartspaceSession.requestSmartspaceUpdate();
                    } catch (Exception e) {
                        Log.w(TAG, "Failed to request smartspace weather update", e);
                    }
                }
                return;
            }
        }
        final Context userContext = getWeatherUserContext();
        if (userContext == null) {
            return;
        }
        final SmartspaceManager smartspaceManager =
                userContext.getSystemService(SmartspaceManager.class);
        if (smartspaceManager == null) {
            return;
        }
        try {
            final SmartspaceSession session = smartspaceManager.createSmartspaceSession(
                    new SmartspaceConfig.Builder(
                            userContext,
                            BcSmartspaceDataPlugin.UI_SURFACE_LOCK_SCREEN_AOD)
                            .build());
            if (session == null) {
                return;
            }
            session.addOnTargetsAvailableListener(mHandler::post, mSmartspaceListener);
            synchronized (mProvider) {
                if (!mWeatherEnabled) {
                    session.removeOnTargetsAvailableListener(mSmartspaceListener);
                    session.close();
                    return;
                }
                if (mSmartspaceSession != null) {
                    session.removeOnTargetsAvailableListener(mSmartspaceListener);
                    session.close();
                    return;
                }
                mSmartspaceSession = session;
            }
            session.requestSmartspaceUpdate();
        } catch (Exception e) {
            Log.w(TAG, "Failed to connect lockscreen weather smartspace session", e);
        }
    }

    private void disconnectWeatherSession() {
        final SmartspaceSession session;
        synchronized (mProvider) {
            session = mSmartspaceSession;
            mSmartspaceSession = null;
        }
        if (session != null) {
            try {
                session.removeOnTargetsAvailableListener(mSmartspaceListener);
                session.close();
            } catch (Exception e) {
                Log.w(TAG, "Failed to close lockscreen weather smartspace session", e);
            }
        }
    }

    private void onSmartspaceTargetsAvailable(List<SmartspaceTarget> targets) {
        if (!mWeatherEnabled || targets == null) {
            return;
        }
        final long now = System.currentTimeMillis();
        SmartspaceTarget weatherTarget = null;
        for (int i = 0; i < targets.size(); i++) {
            final SmartspaceTarget target = targets.get(i);
            if (target != null && target.getFeatureType() == SmartspaceTarget.FEATURE_WEATHER) {
                final long expiry = target.getExpiryTimeMillis();
                if (expiry <= 0L || now < expiry) {
                    weatherTarget = target;
                    break;
                }
            }
        }

        CharSequence text = null;
        Icon rawIcon = null;

        if (weatherTarget != null) {
            final BaseTemplateData templateData = weatherTarget.getTemplateData();
            if (templateData != null) {
                final BaseTemplateData.SubItemInfo[] candidates = new BaseTemplateData.SubItemInfo[] {
                        templateData.getSubtitleItem(),
                        templateData.getPrimaryItem(),
                        templateData.getSubtitleSupplementalItem(),
                };
                for (BaseTemplateData.SubItemInfo item : candidates) {
                    if (item == null) {
                        continue;
                    }
                    if (TextUtils.isEmpty(text) && item.getText() != null
                            && !TextUtils.isEmpty(item.getText().getText())) {
                        text = item.getText().getText();
                    }
                    if (rawIcon == null && item.getIcon() != null) {
                        rawIcon = item.getIcon().getIcon();
                    }
                }
            }

            final SmartspaceAction headerAction = weatherTarget.getHeaderAction();
            final SmartspaceAction baseAction = weatherTarget.getBaseAction();
            if (headerAction != null) {
                if (TextUtils.isEmpty(text) && !TextUtils.isEmpty(headerAction.getTitle())) {
                    text = headerAction.getTitle();
                }
                if (TextUtils.isEmpty(text) && !TextUtils.isEmpty(headerAction.getSubtitle())) {
                    text = headerAction.getSubtitle();
                }
                if (rawIcon == null) {
                    rawIcon = headerAction.getIcon();
                }
            }
            if (baseAction != null) {
                if (rawIcon == null) {
                    rawIcon = baseAction.getIcon();
                }
                final Bundle extras = baseAction.getExtras();
                if (extras != null) {
                    final WeatherData weatherData = WeatherData.fromBundle(extras);
                    if (weatherData != null) {
                        if (mProvider.mKeyguardUpdateMonitor != null) {
                            mProvider.mKeyguardUpdateMonitor.sendWeatherData(weatherData);
                        }
                        if (TextUtils.isEmpty(text)) {
                            text = weatherData.getTemperature()
                                    + (weatherData.getUseCelsius() ? "\u00B0C" : "\u00B0F");
                        }
                    }
                }
            }
        }

        final long creationTime = weatherTarget != null
                ? weatherTarget.getCreationTimeMillis()
                : -1L;
        final IconCompat iconCompat = toWeatherIconCompat(rawIcon);
        final boolean changed;
        synchronized (mProvider) {
            final boolean textChanged = !TextUtils.equals(mWeatherText, text);
            final boolean iconPresenceChanged = (mWeatherIcon == null) != (iconCompat == null);
            final boolean targetUpdated = creationTime != mWeatherCreationTimeMillis;
            mWeatherText = text;
            mWeatherIcon = iconCompat;
            mWeatherCreationTimeMillis = creationTime;
            changed = textChanged || iconPresenceChanged || (text != null && targetUpdated);
        }
        if (changed) {
            mProvider.notifyChange();
        }
    }

    private IconCompat toWeatherIconCompat(Icon icon) {
        if (icon == null) {
            return null;
        }
        final Context userContext = getWeatherUserContext();
        if (userContext == null) {
            return null;
        }
        try {
            final Drawable drawable = icon.loadDrawable(userContext);
            if (drawable == null) {
                return null;
            }
            final int intrinsicW = drawable.getIntrinsicWidth();
            final int intrinsicH = drawable.getIntrinsicHeight();
            final int width = intrinsicW > 0
                    ? Math.min(intrinsicW, MAX_WEATHER_ICON_SIZE_PX)
                    : 48;
            final int height = intrinsicH > 0
                    ? Math.min(intrinsicH, MAX_WEATHER_ICON_SIZE_PX)
                    : 48;
            final Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            final Canvas canvas = new Canvas(bitmap);
            drawable.setBounds(0, 0, width, height);
            drawable.draw(canvas);
            return IconCompat.createWithBitmap(bitmap);
        } catch (Exception e) {
            Log.w(TAG, "Failed to load smartspace weather icon", e);
            return null;
        }
    }
}
