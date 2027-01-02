/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.graphics;

import android.annotation.NonNull;
import android.annotation.Nullable;
import android.annotation.WorkerThread;
import android.app.ActivityManager;
import android.app.WallpaperManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.ParcelFileDescriptor;
import android.os.UserHandle;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;

/**
 * The photo that an {@link AmbientPicture} is made of, and the cutout of its subject. SystemUI and
 * the preview in ZeroOne Hub read them the same way.
 */
public final class AmbientPhoto {
    private static final String TAG = "AmbientPhoto";
    /** More is not to be seen on a dim screen, and would only take memory. */
    private static final int MAX_WIDTH = 1080;

    // Lock Studio makes the same kind of cutout for its depth effect
    private static final String LOCK_STUDIO_CONFIG = "zeroone_lock_studio_config";
    private static final String LOCK_STUDIO_SUBJECT = "depth_subject.png";

    private AmbientPhoto() {}

    /** How wide a picture for a screen has to be. Its height follows from that. */
    public static int getWidth(int screenWidth) {
        return Math.min(screenWidth, MAX_WIDTH);
    }

    /**
     * What tells one photo from another: the id of the wallpaper, or
     * {@link AmbientLook#SUBJECT_OF_OWN} for the picture that the user has picked.
     */
    public static int getId(@NonNull Context context, int source) {
        if (source == AmbientLook.SOURCE_OWN) return AmbientLook.SUBJECT_OF_OWN;
        final WallpaperManager manager = context.getSystemService(WallpaperManager.class);
        if (manager == null) return AmbientLook.NO_SUBJECT;
        final int user = ActivityManager.getCurrentUser();
        final int id = manager.getWallpaperIdForUser(getLockWallpaper(manager, user), user);
        // The one that came with the system may have none
        return id > 0 ? id : AmbientLook.NO_SUBJECT;
    }

    /** Without a wallpaper of its own the lock screen has the one of the home screen. */
    private static int getLockWallpaper(WallpaperManager manager, int user) {
        return manager.getWallpaperIdForUser(WallpaperManager.FLAG_LOCK, user) > 0
                ? WallpaperManager.FLAG_LOCK : WallpaperManager.FLAG_SYSTEM;
    }

    /**
     * Reads the photo, not much larger than it has to be to fill the given size.
     *
     * @return null when there is none, as with a live wallpaper
     */
    @WorkerThread
    @Nullable
    public static Bitmap read(@NonNull Context context, int source, int width, int height) {
        if (source == AmbientLook.SOURCE_OWN) {
            return read(new File(AmbientLook.DIRECTORY, AmbientLook.OWN_FILE), width, height);
        }
        final WallpaperManager manager = context.getSystemService(WallpaperManager.class);
        if (manager == null) return null;
        final int user = ActivityManager.getCurrentUser();
        final int which = getLockWallpaper(manager, user);
        // The file of the wallpaper before a live one can still be there
        if (manager.getWallpaperInfo(which, user) != null) return null;
        try (ParcelFileDescriptor file = manager.getWallpaperFile(which, user)) {
            if (file != null) {
                return read(options -> BitmapFactory.decodeFileDescriptor(
                        file.getFileDescriptor(), null, options), width, height);
            }
            // Nobody has changed it yet
            return read(options -> {
                try (InputStream stream = WallpaperManager.openDefaultWallpaper(context, which)) {
                    return stream == null ? null
                            : BitmapFactory.decodeStream(stream, null, options);
                }
            }, width, height);
        } catch (IOException e) {
            Log.w(TAG, "Cannot read the wallpaper", e);
            return null;
        }
    }

    /**
     * Reads the cutout of the subject, which is as large as the photo and transparent around it.
     *
     * @return null when there is none, or only that of another photo
     */
    @WorkerThread
    @Nullable
    public static Bitmap readSubject(@NonNull Context context, @NonNull AmbientLook look,
            int width, int height) {
        final File file = findSubject(context, look);
        return file == null ? null : read(file, width, height);
    }

    /** What changes when there is another cutout of the same photo, or none any more. */
    @WorkerThread
    public static long getSubjectVersion(@NonNull Context context, @NonNull AmbientLook look) {
        final File file = findSubject(context, look);
        return file == null ? 0 : file.lastModified();
    }

    /** Ours goes first, then the one that Lock Studio has made of the same wallpaper. */
    @Nullable
    private static File findSubject(Context context, AmbientLook look) {
        final int id = getId(context, look.source);
        if (id == AmbientLook.NO_SUBJECT) return null;
        if (look.subject == id) {
            final File file = new File(AmbientLook.DIRECTORY, AmbientLook.SUBJECT_FILE);
            if (file.isFile()) return file;
        }
        if (id != getLockStudioWallpaper(context)) return null;
        final File file = new File(AmbientLook.DIRECTORY, LOCK_STUDIO_SUBJECT);
        return file.isFile() ? file : null;
    }

    private static int getLockStudioWallpaper(Context context) {
        final String config = Settings.Secure.getStringForUser(
                context.getContentResolver(), LOCK_STUDIO_CONFIG, UserHandle.USER_CURRENT);
        if (TextUtils.isEmpty(config)) return AmbientLook.NO_SUBJECT;
        try {
            final int id = new JSONObject(config).optInt("depthWallpaperId");
            return id > 0 ? id : AmbientLook.NO_SUBJECT;
        } catch (JSONException e) {
            return AmbientLook.NO_SUBJECT;
        }
    }

    private static Bitmap read(File file, int width, int height) {
        if (!file.isFile()) return null;
        try {
            return read(options -> BitmapFactory.decodeFile(file.getPath(), options),
                    width, height);
        } catch (IOException e) {
            return null;
        }
    }

    private interface Decoder {
        Bitmap decode(BitmapFactory.Options options) throws IOException;
    }

    private static Bitmap read(Decoder decoder, int width, int height) throws IOException {
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        decoder.decode(options);
        if (options.outWidth <= 0 || options.outHeight <= 0) return null;
        int sample = 1;
        while (options.outWidth / (sample * 2) >= width
                && options.outHeight / (sample * 2) >= height) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        // Not in the memory of the GPU, since every pixel gets read
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        return decoder.decode(options);
    }
}
