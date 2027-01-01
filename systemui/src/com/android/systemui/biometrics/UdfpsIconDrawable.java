/*
 * Copyright (C) 2021 The Android Open Source Project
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

import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.ColorFilter;
import android.graphics.ImageDecoder;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.IOException;

/**
 * Abstract base class for drawable displayed when the finger is not touching the
 * sensor area.
 */
public abstract class UdfpsIconDrawable extends Drawable {
    private static final String TAG = "UdfpsIconDrawable";
    private static final String ICONS_PACKAGE = "org.derpfest.udfps.icons";

    /** {@link Settings.System#UDFPS_ICON} for the picture of the user */
    private static final int OWN_PICTURE = -1;

    @NonNull private final Context mContext;
    private Drawable mUdfpsDrawable;
    /** What {@link #mUdfpsDrawable} was made from */
    private String mLoaded;

    public UdfpsIconDrawable(@NonNull Context context) {
        mContext = context;
        load();
    }

    /**
     * Gets the icon that is chosen now.
     *
     * @return false if there is none to show, and the icon of Android has to stay
     */
    public boolean load() {
        final int icon = Settings.System.getIntForUser(mContext.getContentResolver(),
                Settings.System.UDFPS_ICON, 0, UserHandle.USER_CURRENT);
        final String picture = icon != OWN_PICTURE ? null : Settings.System.getStringForUser(
                mContext.getContentResolver(), Settings.System.UDFPS_ICON_PICTURE,
                UserHandle.USER_CURRENT);
        final String wanted = picture != null ? picture : String.valueOf(icon);
        if (mUdfpsDrawable == null || !wanted.equals(mLoaded)) {
            mLoaded = wanted;
            mUdfpsDrawable = picture != null ? readPicture(picture) : icon > 0 ? readIcon(icon) : null;
            if (mUdfpsDrawable != null) mUdfpsDrawable.setBounds(getBounds());
            invalidateSelf();
        }
        return mUdfpsDrawable != null;
    }

    @Nullable
    private Drawable readIcon(int icon) {
        try {
            final Resources resources =
                    mContext.getPackageManager().getResourcesForApplication(ICONS_PACKAGE);
            final int list = resources.getIdentifier("udfps_icons", "array", ICONS_PACKAGE);
            final String[] names = list == 0 ? new String[0] : resources.getStringArray(list);
            // A backup can come from a version with more icons
            if (icon >= names.length) return null;
            final int id = resources.getIdentifier(names[icon], "drawable", ICONS_PACKAGE);
            return id == 0 ? null : resources.getDrawable(id, null);
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException e) {
            Log.w(TAG, "Cannot read icon " + icon, e);
            return null;
        }
    }

    @Nullable
    private static Drawable readPicture(String path) {
        try {
            return ImageDecoder.decodeDrawable(ImageDecoder.createSource(new File(path)));
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Cannot read the picture", e);
            return null;
        }
    }

    Drawable getUdfpsDrawable() {
        return mUdfpsDrawable;
    }

    @Override
    public void setAlpha(int alpha) {
        if (mUdfpsDrawable != null) {
            mUdfpsDrawable.setAlpha(alpha);
        }
        invalidateSelf();
    }

    @Override
    protected void onBoundsChange(@NonNull Rect bounds) {
        if (mUdfpsDrawable != null) {
            mUdfpsDrawable.setBounds(bounds);
        }
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        // Do not set color filter
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
