/*
 * SPDX-FileCopyrightText: Lunaris AOSP
 * SPDX-FileCopyrightText: 2027 ZeroOne OS
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.biometrics;

import android.annotation.Nullable;
import android.content.res.Resources;
import android.content.res.XmlResourceParser;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Plays an animation-list as the background of a view. AnimationDrawable decodes every frame of it
 * before it starts, which is up to 200 MB for one animation and done on the main thread. Here one
 * frame is on the screen, one waits for its time and one is being decoded.
 *
 * <p>To be used on the main thread.
 */
final class UdfpsFramePlayer {
    private static final String TAG = "UdfpsFramePlayer";
    private static final String ANDROID_NS = "http://schemas.android.com/apk/res/android";

    /**
     * The lists ask for 6 ms per frame, which means one refresh of the display. They were made for
     * 60 Hz: without this they would be twice as fast at 120 Hz.
     */
    private static final int MIN_FRAME_MS = 16;

    private static final ExecutorService sDecoder = Executors.newSingleThreadExecutor(
            r -> new Thread(r, "UdfpsAnimDecoder"));

    private final View mView;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final FrameDrawable mDrawable = new FrameDrawable();
    private final Bitmap[] mBuffers = new Bitmap[3];

    @Nullable private Frames mFrames;
    /** Goes up with each start and stop, so that what was still on its way is dropped. */
    private long mGeneration;
    private long mStartTime;
    private int mQueued;
    private boolean mDecoding;
    private int mShownSlot = -1;
    private int mPendingSeq = -1;
    private int mPendingSlot = -1;
    private int mNextSeq = -1;
    private int mNextSlot = -1;

    UdfpsFramePlayer(View view) {
        mView = view;
        view.setBackground(mDrawable);
    }

    /** Runs something slow on the thread of the decoder. */
    static void inBackground(Runnable work) {
        sDecoder.execute(work);
    }

    /** The frames that will be played, null for none. */
    void setFrames(@Nullable Frames frames) {
        stop();
        Arrays.fill(mBuffers, null);
        mFrames = frames;
    }

    boolean hasFrames() {
        return mFrames != null;
    }

    void start() {
        stop();
        if (mFrames == null) return;
        mStartTime = SystemClock.uptimeMillis();
        mQueued = -1;
        decodeNext(mGeneration);
    }

    void stop() {
        mGeneration++;
        mHandler.removeCallbacksAndMessages(null);
        mDecoding = false;
        mShownSlot = -1;
        mPendingSeq = -1;
        mPendingSlot = -1;
        mNextSeq = -1;
        mNextSlot = -1;
        mDrawable.setBitmap(null);
    }

    private int freeSlot() {
        for (int i = 0; i < mBuffers.length; i++) {
            if (i != mShownSlot && i != mPendingSlot && i != mNextSlot) return i;
        }
        return -1;
    }

    private void decodeNext(long generation) {
        if (mDecoding || mFrames == null) return;
        final int slot = freeSlot();
        if (slot < 0) return;
        // A decoder that falls behind skips to the frame of now
        int seq = Math.max(mQueued + 1, mFrames.seqAt(SystemClock.uptimeMillis() - mStartTime));
        if (mFrames.oneShot && seq >= mFrames.count()) {
            if (mQueued >= mFrames.count() - 1) return;
            seq = mFrames.count() - 1;
        }
        mQueued = seq;
        mDecoding = true;
        final Frames frames = mFrames;
        final Bitmap reuse = mBuffers[slot];
        final int frameSeq = seq;
        sDecoder.execute(() -> {
            final Bitmap bitmap = frames.decode(frameSeq, reuse);
            mHandler.post(() -> onDecoded(frameSeq, slot, bitmap, generation));
        });
    }

    private void onDecoded(int seq, int slot, @Nullable Bitmap bitmap, long generation) {
        if (generation != mGeneration) return;
        mDecoding = false;
        if (bitmap == null) return;
        mBuffers[slot] = bitmap;
        if (mPendingSeq < 0) {
            mPendingSeq = seq;
            mPendingSlot = slot;
            scheduleShow(seq, generation);
        } else {
            mNextSeq = seq;
            mNextSlot = slot;
        }
        decodeNext(generation);
    }

    private void scheduleShow(int seq, long generation) {
        final long due = mStartTime + mFrames.startOf(seq);
        mView.postOnAnimationDelayed(() -> showPending(seq, generation),
                Math.max(0, due - SystemClock.uptimeMillis()));
    }

    private void showPending(int seq, long generation) {
        if (generation != mGeneration || seq != mPendingSeq) return;
        mShownSlot = mPendingSlot;
        mDrawable.setBitmap(mBuffers[mShownSlot]);
        mPendingSeq = mNextSeq;
        mPendingSlot = mNextSlot;
        mNextSeq = -1;
        mNextSlot = -1;
        if (mPendingSeq >= 0) scheduleShow(mPendingSeq, generation);
        decodeNext(generation);
    }

    /** What an animation-list says. Its frames are numbered on across the loops. */
    static final class Frames {
        final boolean oneShot;
        private final Resources mResources;
        private final int[] mIds;
        private final int[] mStarts;
        private final int mLength;

        private Frames(Resources resources, ArrayList<int[]> items, boolean oneShot) {
            this.oneShot = oneShot;
            mResources = resources;
            mIds = new int[items.size()];
            mStarts = new int[items.size()];
            int start = 0;
            for (int i = 0; i < mIds.length; i++) {
                mIds[i] = items.get(i)[0];
                mStarts[i] = start;
                start += Math.max(items.get(i)[1], MIN_FRAME_MS);
            }
            mLength = start;
        }

        /** Reads the list only, none of its frames. Null if it is not an animation-list. */
        @Nullable
        static Frames read(Resources resources, int id) {
            final ArrayList<int[]> items = new ArrayList<>();
            boolean oneShot = false;
            try (XmlResourceParser parser = resources.getXml(id)) {
                int type;
                while ((type = parser.next()) != XmlPullParser.END_DOCUMENT) {
                    if (type != XmlPullParser.START_TAG) continue;
                    if ("animation-list".equals(parser.getName())) {
                        oneShot = parser.getAttributeBooleanValue(ANDROID_NS, "oneshot", false);
                    } else if ("item".equals(parser.getName())) {
                        final int frame =
                                parser.getAttributeResourceValue(ANDROID_NS, "drawable", 0);
                        final int duration =
                                parser.getAttributeIntValue(ANDROID_NS, "duration", MIN_FRAME_MS);
                        if (frame != 0) items.add(new int[] {frame, duration});
                    }
                }
            } catch (XmlPullParserException | IOException | RuntimeException e) {
                Log.w(TAG, "Cannot read the animation", e);
                return null;
            }
            return items.isEmpty() ? null : new Frames(resources, items, oneShot);
        }

        int count() {
            return mIds.length;
        }

        int seqAt(long elapsed) {
            final long time = Math.max(0, elapsed);
            final int found = Arrays.binarySearch(mStarts, (int) (time % mLength));
            return (int) (time / mLength) * mIds.length + (found >= 0 ? found : -found - 2);
        }

        long startOf(int seq) {
            return (long) (seq / mIds.length) * mLength + mStarts[seq % mIds.length];
        }

        /** In its own size: the frames come without a density. */
        @Nullable
        Bitmap decode(int seq, @Nullable Bitmap reuse) {
            final BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            options.inMutable = true;
            options.inBitmap = reuse;
            final int id = mIds[seq % mIds.length];
            try {
                return BitmapFactory.decodeResource(mResources, id, options);
            } catch (IllegalArgumentException e) {
                // This frame does not fit into the old bitmap
                options.inBitmap = null;
                return BitmapFactory.decodeResource(mResources, id, options);
            }
        }
    }

    private static final class FrameDrawable extends Drawable {
        private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
        @Nullable private Bitmap mBitmap;

        void setBitmap(@Nullable Bitmap bitmap) {
            mBitmap = bitmap;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            if (mBitmap != null) canvas.drawBitmap(mBitmap, null, getBounds(), mPaint);
        }

        @Override
        public void setAlpha(int alpha) {
            mPaint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override
        public void setColorFilter(@Nullable ColorFilter colorFilter) {
            mPaint.setColorFilter(colorFilter);
            invalidateSelf();
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
