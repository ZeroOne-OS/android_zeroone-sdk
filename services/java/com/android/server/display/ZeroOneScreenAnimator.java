/*
 * SPDX-FileCopyrightText: 2026 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.server.display;

import android.content.Context;
import android.util.Slog;

import java.io.PrintWriter;

/**
 * Draws the screen on and off animations with the class that knows the chosen style: the styles of
 * {@link ColorFade} are one shader, the ones of {@link ElectronBeam} have shaders and meshes of
 * their own.
 *
 * Settings.System.SCREEN_OFF_ANIMATION 0 to 11 is a style of ColorFade, the values from
 * {@link #FIRST_ELECTRON_BEAM_STYLE} on are effects of ElectronBeam. The screen-on animations are
 * all drawn by ColorFade.
 */
final class ZeroOneScreenAnimator implements ScreenStateAnimator {
    private static final String TAG = "ZeroOneScreenAnimator";

    static final int FIRST_ELECTRON_BEAM_STYLE = 12;

    private static final int[] ELECTRON_BEAM_MODES = {
            MODE_DESATURATE, // 12
            MODE_BLACKHOLE,  // 13
            MODE_BURN,       // 14
            MODE_PARTICLE,   // 15
            MODE_SHATTER,    // 16
            MODE_NEON,       // 17
            MODE_HALFTONE,   // 18
            MODE_FLASH,      // 19
            MODE_THERMAL,    // 20
            MODE_PEEL,       // 21
            MODE_RIPPLE,     // 22
    };

    private final int mDisplayId;
    private final ColorFade mColorFade;
    // Only there once one of its effects has been used.
    private ElectronBeam mElectronBeam;
    // The one that has the surface, or had it last.
    private ScreenStateAnimator mActive;
    private int mScreenOffStyle;

    ZeroOneScreenAnimator(int displayId, Context context) {
        mDisplayId = displayId;
        mColorFade = new ColorFade(displayId, context);
        mActive = mColorFade;
    }

    private static boolean isElectronBeamStyle(int style) {
        return style >= FIRST_ELECTRON_BEAM_STYLE
                && style < FIRST_ELECTRON_BEAM_STYLE + ELECTRON_BEAM_MODES.length;
    }

    /** A change is used by the next animation, it does not touch the one that runs. */
    @Override
    public void setAnimationStyles(int screenOffStyle, int screenOnStyle) {
        mScreenOffStyle = screenOffStyle;
        // ColorFade draws the plain fade if an effect of ElectronBeam cannot be drawn.
        mColorFade.setAnimationStyles(
                screenOffStyle < FIRST_ELECTRON_BEAM_STYLE ? screenOffStyle : 0, screenOnStyle);
    }

    @Override
    public boolean prepare(Context context, int mode) {
        if (mode == MODE_FADE) {
            // Keeps the screen black. The surface that already does that stays, without a gap.
            return mActive.prepare(context, mode);
        }
        if (mode == MODE_COOL_DOWN && isElectronBeamStyle(mScreenOffStyle)) {
            if (mElectronBeam == null) {
                mElectronBeam = new ElectronBeam(mDisplayId);
            }
            if (prepareAndActivate(mElectronBeam, context,
                    ELECTRON_BEAM_MODES[mScreenOffStyle - FIRST_ELECTRON_BEAM_STYLE])) {
                return true;
            }
            Slog.w(TAG, "Cannot draw style " + mScreenOffStyle + ", using the plain fade");
        }
        return prepareAndActivate(mColorFade, context, mode);
    }

    private boolean prepareAndActivate(ScreenStateAnimator next, Context context, int mode) {
        final ScreenStateAnimator previous = mActive;
        final boolean prepared = next.prepare(context, mode);
        mActive = next;
        if (previous != next) {
            // Only now: its surface may be what hides the screen.
            previous.dismiss();
        }
        return prepared;
    }

    @Override
    public void dismissResources() {
        mActive.dismissResources();
    }

    @Override
    public void dismiss() {
        mActive.dismiss();
    }

    @Override
    public void destroy() {
        mColorFade.destroy();
        if (mElectronBeam != null) {
            mElectronBeam.destroy();
        }
    }

    @Override
    public boolean draw(float level) {
        return mActive.draw(level);
    }

    @Override
    public void dump(PrintWriter pw) {
        mColorFade.dump(pw);
        if (mElectronBeam != null) {
            mElectronBeam.dump(pw);
        }
    }
}
