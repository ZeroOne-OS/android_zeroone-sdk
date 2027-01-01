/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.internal.powermenu;

import static com.android.internal.powermenu.MenuGraphics.WHITE;

import android.animation.ValueAnimator;
import android.annotation.NonNull;
import android.annotation.Nullable;
import android.content.Context;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.IntArray;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.Button;

import com.android.internal.R;
import com.android.internal.widget.ExploreByTouchHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * The power menu in one of the styles of {@link PowerMenuLook}. SystemUI puts it into the dialog of
 * the power key, and ZeroOne Hub shows the same view as a preview and for trying a style.
 */
public class PowerMenuView extends View {
    /** Below this height, as in landscape, the styles have no room. */
    private static final float MIN_HEIGHT = 640;
    private static final float MIN_WIDTH = 320;
    private static final float ROW = 60;

    /** What happens to the menu. */
    public interface Listener {
        /** The user wants this. The menu does not go away by itself. */
        void onChosen(@NonNull PowerMenuItem item);

        /** A long press on an item that has one. */
        default void onLongPressed(@NonNull PowerMenuItem item) {}

        /** The user wants to leave the menu. */
        void onClosed();
    }

    /** The words that do not belong to an item. */
    static final class Texts {
        final String hold;
        final String holdFinger;
        final String turn;
        final String go;
        final String sure;
        final String advanced;
        final String more;
        final String back;

        Texts(Resources r) {
            hold = r.getString(R.string.zeroone_power_menu_hold);
            holdFinger = r.getString(R.string.zeroone_power_menu_hold_finger);
            turn = r.getString(R.string.zeroone_power_menu_turn);
            go = r.getString(R.string.zeroone_power_menu_go);
            sure = r.getString(R.string.zeroone_power_menu_sure);
            advanced = r.getString(R.string.zeroone_power_menu_advanced);
            more = r.getString(R.string.zeroone_power_menu_more);
            back = r.getString(R.string.zeroone_power_menu_back);
        }
    }

    private final Texts mTexts;
    private final MenuGraphics mGraphics;
    private final TouchHelper mTouchHelper;
    private final Runnable mLongPress = this::onLongPress;

    private PowerMenuLook mLook = new PowerMenuLook(PowerMenuLook.STYLE_SLIDER, 0, 0, false);
    private List<PowerMenuItem> mItems = new ArrayList<>();
    private int mAccent = 0xFF8FC2FF;
    private Listener mListener;
    private PowerMenuStyle mStyle;

    /** Pixels of a dp of the style, which is a little more than a dp on a large screen. */
    private float mScale = 1;
    private int mBottomInset;
    private int mKeyY = -1;
    private boolean mIsPreview;
    private boolean mIsBlurred;

    private boolean mIsOpen;
    /** When the first picture of the open menu was drawn, or -1 before that. */
    private long mOpenedAt = -1;
    private float mClosing;
    /** One choice is enough. */
    private boolean mIsDone;

    /** The items that a style had no place for, while they are on the screen. */
    private List<PowerMenuItem> mMore = List.of();
    private boolean mIsMoreShown;
    private int mMorePressed = -1;
    private boolean mIsOutside;
    /** A second finger has come, so nothing counts until all of them are gone. */
    private boolean mIsIgnoring;

    public PowerMenuView(@NonNull Context context) {
        super(context);
        mTexts = new Texts(context.getResources());
        mGraphics = new MenuGraphics(Typeface.create(
                context.getResources().getString(R.string.config_headlineFontFamily),
                Typeface.NORMAL));
        mTouchHelper = new TouchHelper();
        setAccessibilityDelegate(mTouchHelper);
        setFocusable(true);
    }

    /** What to show, in which order. */
    public void setItems(@NonNull List<PowerMenuItem> items) {
        mItems = new ArrayList<>(items);
        rebuild();
    }

    /** @param themeColor used unless the user has chosen another color */
    public void setLook(@NonNull PowerMenuLook look, int themeColor) {
        mLook = look;
        mAccent = look.color != 0 ? look.color : themeColor | 0xFF000000;
        rebuild();
    }

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    /** A still picture of the open menu, in any size, without a background of its own. */
    public void setPreview(boolean preview) {
        mIsPreview = preview;
        setImportantForAccessibility(preview ? IMPORTANT_FOR_ACCESSIBILITY_NO
                : IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        rebuild();
    }

    /** Whether the window blurs what is behind the menu, which then needs to be less dark. */
    public void setBlurred(boolean blurred) {
        mIsBlurred = blurred;
        invalidate();
    }

    /** How far down the power key is, in pixels of the screen, or -1. */
    public void setKeyY(int y) {
        mKeyY = y;
        layoutStyle();
    }

    /** Whether the styles have enough room in a view of this size. */
    public static boolean fits(@NonNull Context context, int width, int height) {
        final float density = context.getResources().getDisplayMetrics().density;
        return width >= MIN_WIDTH * density && height >= MIN_HEIGHT * density;
    }

    /** Lets the menu come in. */
    public void open() {
        mIsOpen = true;
        mOpenedAt = -1;
        mClosing = 0;
        mIsDone = false;
        mIsMoreShown = false;
        invalidate();
    }

    /** The last choice did not end the menu, so there may be another one. */
    public void resume() {
        mIsDone = false;
    }

    /** Lets the menu go, as far as the window is: 0 is there, 1 is gone. */
    public void setClosing(float closing) {
        mClosing = closing;
        invalidate();
    }

    private void rebuild() {
        if (mLook.style == PowerMenuLook.STYLE_ANDROID) {
            mStyle = null;
            return;
        }
        mMore = List.of();
        mIsMoreShown = false;
        mStyle = switch (mLook.style) {
            case PowerMenuLook.STYLE_DIAL -> new DialMenu();
            case PowerMenuLook.STYLE_SIDE -> new SideMenu();
            case PowerMenuLook.STYLE_HOLD -> new HoldMenu();
            case PowerMenuLook.STYLE_SHEET -> new SheetMenu();
            case PowerMenuLook.STYLE_LETTERS -> new LettersMenu();
            case PowerMenuLook.STYLE_CONSOLE -> new ConsoleMenu();
            default -> new SliderMenu();
        };
        mStyle.attach(this, mGraphics, mItems);
        layoutStyle();
    }

    private void layoutStyle() {
        if (mStyle == null || getWidth() == 0 || getHeight() == 0) return;
        final float density = getResources().getDisplayMetrics().density;
        mScale = Math.min(getWidth() / PowerMenuStyle.PAGE_WIDTH,
                getHeight() / (mIsPreview ? PowerMenuStyle.PAGE_HEIGHT : 800));
        // Large screens get room around the menu instead of a large menu
        if (!mIsPreview) mScale = Math.min(mScale, density * 1.15f);
        mStyle.setSize(getWidth() / mScale, getHeight() / mScale, mBottomInset / mScale);
        onTargetsChanged();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        layoutStyle();
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        final int bottom = mIsPreview ? 0
                : insets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        if (bottom != mBottomInset) {
            mBottomInset = bottom;
            layoutStyle();
        }
        return super.onApplyWindowInsets(insets);
    }

    // --- For the styles ------------------------------------------------------------------------

    Texts getTexts() {
        return mTexts;
    }

    PowerMenuLook getLook() {
        return mLook;
    }

    int getAccent() {
        return mAccent;
    }

    /** The height of the power key in dp of the style, or -1. */
    float getKeyY() {
        return mKeyY < 0 || mIsPreview ? -1 : mKeyY / mScale;
    }

    boolean isCalm() {
        return !ValueAnimator.areAnimatorsEnabled();
    }

    MenuGraphics createMonoGraphics() {
        return new MenuGraphics(Typeface.MONOSPACE);
    }

    void tick() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
    }

    void choose(@NonNull PowerMenuItem item) {
        if (item.kind == PowerMenuItem.MORE) {
            mMore = item.others;
            mIsMoreShown = true;
            onTargetsChanged();
            invalidate();
            return;
        }
        if (mIsDone || mListener == null) return;
        mIsDone = true;
        // A style that waits for a finger notices the end while it draws, which is no time to act
        final Listener listener = mListener;
        post(() -> listener.onChosen(item));
    }

    void close() {
        if (mIsDone || mListener == null) return;
        mIsDone = true;
        mListener.onClosed();
    }

    /** An item that opens a list with these. */
    PowerMenuItem more(@NonNull List<PowerMenuItem> items) {
        return new PowerMenuItem(mTexts.more, items);
    }

    PowerMenuItem back() {
        return new PowerMenuItem(PowerMenuItem.BACK, mTexts.back, null, false, false);
    }

    /** Something else can be tapped now. */
    void onTargetsChanged() {
        mTouchHelper.invalidateRoot();
    }

    // --- Drawing -------------------------------------------------------------------------------

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (mStyle == null) return;
        final long now = SystemClock.uptimeMillis();
        final float shown = getShown(now);
        if (!mIsPreview) {
            drawBackground(canvas, shown);
            mStyle.onFrame(now);
        }
        canvas.save();
        canvas.scale(mScale, mScale);
        mGraphics.start(canvas);
        mStyle.draw(now, shown);
        if (mIsMoreShown) drawMore(canvas);
        canvas.restore();
        if (mIsPreview) return;
        if (shown < 1 && mClosing == 0) {
            postInvalidateOnAnimation();
        } else if (mStyle.isMoving(now)) {
            final int pause = mStyle.getPause();
            if (pause > 0) {
                postInvalidateDelayed(pause);
            } else {
                postInvalidateOnAnimation();
            }
        }
    }

    private float getShown(long now) {
        if (mIsPreview) return 1;
        if (!mIsOpen) return 0;
        // The window takes a moment to appear, which is not for the animation to lose
        if (mOpenedAt < 0) mOpenedAt = now;
        final float in = isCalm() ? 1 : Tween.ease((now - mOpenedAt) / (float) mStyle.getEnterMs());
        return in * (1 - mClosing);
    }

    private void drawBackground(Canvas canvas, float shown) {
        if (!PowerMenuLook.hasBackground(mLook.style)) return;
        final float dark = switch (mLook.background) {
            case PowerMenuLook.BACKGROUND_BLACK -> 1;
            case PowerMenuLook.BACKGROUND_DARK -> 0.76f;
            // Without the blur the picture behind would be in the way
            default -> mIsBlurred ? 0.5f : 0.8f;
        };
        canvas.drawColor(MenuGraphics.withAlpha(0, dark * Math.min(1, shown * 1.4f)));
    }

    private RectF getMorePanel() {
        final float width = getWidth() / mScale;
        final float height = getHeight() / mScale;
        final float wide = Math.min(320, width - 48);
        final float high = mMore.size() * ROW + 24;
        return new RectF((width - wide) / 2, (height - high) / 2, (width + wide) / 2,
                (height + high) / 2);
    }

    private void drawMore(Canvas canvas) {
        mGraphics.setAlpha(1);
        canvas.drawColor(0x99000000);
        final RectF panel = getMorePanel();
        mGraphics.round(panel.left, panel.top, panel.right, panel.bottom, 28, 0xFF1B1F25);
        for (int i = 0; i < mMore.size(); i++) {
            final PowerMenuItem item = mMore.get(i);
            final float y = panel.top + 12 + ROW * (i + 0.5f);
            if (i == mMorePressed) {
                mGraphics.round(panel.left + 8, y - ROW / 2, panel.right - 8, y + ROW / 2, 20,
                        0x1FFFFFFF);
            }
            mGraphics.sign(item, panel.left + 38, y, 26, item.isOn ? mAccent : WHITE);
            mGraphics.left(item.label, panel.left + 70, y, 17, 500, WHITE, panel.width() - 94);
        }
    }

    private int getMoreAt(float x, float y) {
        final RectF panel = getMorePanel();
        if (!panel.contains(x, y)) return -1;
        final int row = (int) Math.floor((y - panel.top - 12) / ROW);
        return row >= 0 && row < mMore.size() ? row : -1;
    }

    // --- Fingers -------------------------------------------------------------------------------

    @Override
    public boolean onTouchEvent(@NonNull MotionEvent event) {
        if (mIsPreview || mStyle == null || mIsDone) return false;
        final long now = SystemClock.uptimeMillis();
        final float x = event.getX() / mScale;
        final float y = event.getY() / mScale;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) mIsIgnoring = false;
        if (mIsIgnoring) return true;
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            // When one of two fingers goes, the other one would count as the first
            mIsIgnoring = true;
            action = MotionEvent.ACTION_CANCEL;
        }
        switch (action) {
            case MotionEvent.ACTION_DOWN -> {
                if (mIsMoreShown) {
                    mMorePressed = getMoreAt(x, y);
                    mIsOutside = !getMorePanel().contains(x, y);
                } else {
                    mIsOutside = !mStyle.onDown(x, y, now);
                    if (mStyle.getLongPressItem() != null) {
                        postDelayed(mLongPress, ViewConfiguration.getLongPressTimeout());
                    }
                }
            }
            case MotionEvent.ACTION_MOVE -> {
                if (mIsMoreShown) {
                    if (getMoreAt(x, y) != mMorePressed) mMorePressed = -1;
                } else if (!mIsOutside) {
                    mStyle.onMove(x, y, now);
                    if (mStyle.getLongPressItem() == null) removeCallbacks(mLongPress);
                }
            }
            case MotionEvent.ACTION_UP -> {
                removeCallbacks(mLongPress);
                onFingerUp(x, y, now);
            }
            case MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(mLongPress);
                mMorePressed = -1;
                if (!mIsMoreShown && !mIsOutside) mStyle.onCancel(now);
                mIsOutside = false;
            }
            default -> {}
        }
        invalidate();
        return true;
    }

    private void onFingerUp(float x, float y, long now) {
        if (mIsMoreShown) {
            final int chosen = mMorePressed;
            mMorePressed = -1;
            if (chosen >= 0) {
                choose(mMore.get(chosen));
            } else if (mIsOutside) {
                mIsMoreShown = false;
                onTargetsChanged();
            }
        } else if (mIsOutside) {
            close();
        } else {
            mStyle.onUp(x, y, now);
        }
        mIsOutside = false;
    }

    private void onLongPress() {
        final PowerMenuItem item = mStyle == null ? null : mStyle.getLongPressItem();
        if (item == null || mIsDone || mListener == null) return;
        mIsDone = true;
        mStyle.onCancel(SystemClock.uptimeMillis());
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        mListener.onLongPressed(item);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(mLongPress);
    }

    // --- Screen readers ------------------------------------------------------------------------

    @Override
    protected boolean dispatchHoverEvent(MotionEvent event) {
        return mTouchHelper.dispatchHoverEvent(event) || super.dispatchHoverEvent(event);
    }

    /** What can be chosen now, with its place in dp of the style. */
    private List<PowerMenuStyle.Target> getTargets() {
        if (mStyle == null) return new ArrayList<>();
        if (!mIsMoreShown) return mStyle.mTargets;
        final List<PowerMenuStyle.Target> rows = new ArrayList<>();
        final RectF panel = getMorePanel();
        for (int i = 0; i < mMore.size(); i++) {
            final float top = panel.top + 12 + i * ROW;
            rows.add(new PowerMenuStyle.Target(mMore.get(i))
                    .at(panel.left, top, panel.right, top + ROW));
        }
        return rows;
    }

    /** A button for each item. They do not ask for a gesture, whatever the style does. */
    private final class TouchHelper extends ExploreByTouchHelper {
        TouchHelper() {
            super(PowerMenuView.this);
        }

        @Override
        protected int getVirtualViewAt(float x, float y) {
            final List<PowerMenuStyle.Target> targets = getTargets();
            for (int i = targets.size() - 1; i >= 0; i--) {
                if (targets.get(i).bounds.contains(x / mScale, y / mScale)) return i;
            }
            return INVALID_ID;
        }

        @Override
        protected void getVisibleVirtualViews(IntArray ids) {
            for (int i = 0; i < getTargets().size(); i++) ids.add(i);
        }

        @Override
        protected void onPopulateEventForVirtualView(int id, AccessibilityEvent event) {
            final List<PowerMenuStyle.Target> targets = getTargets();
            event.setContentDescription(id < targets.size() ? targets.get(id).item.label : "");
        }

        @Override
        protected void onPopulateNodeForVirtualView(int id, AccessibilityNodeInfo node) {
            final List<PowerMenuStyle.Target> targets = getTargets();
            final Rect bounds = new Rect(0, 0, 1, 1);
            if (id < targets.size()) {
                final RectF r = targets.get(id).bounds;
                bounds.set(Math.round(r.left * mScale), Math.round(r.top * mScale),
                        Math.round(r.right * mScale), Math.round(r.bottom * mScale));
                node.setContentDescription(targets.get(id).item.label);
                node.addAction(AccessibilityAction.ACTION_CLICK);
            } else {
                node.setContentDescription("");
            }
            node.setClassName(Button.class.getName());
            node.setBoundsInParent(bounds);
        }

        @Override
        protected boolean onPerformActionForVirtualView(int id, int action, Bundle arguments) {
            final List<PowerMenuStyle.Target> targets = getTargets();
            if (action != AccessibilityNodeInfo.ACTION_CLICK || id >= targets.size()) return false;
            final PowerMenuItem item = targets.get(id).item;
            if (mIsMoreShown) {
                choose(item);
            } else {
                mStyle.onSelect(item, SystemClock.uptimeMillis());
            }
            invalidate();
            return true;
        }
    }
}
