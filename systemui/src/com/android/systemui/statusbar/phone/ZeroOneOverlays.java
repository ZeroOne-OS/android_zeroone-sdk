/*
 * SPDX-FileCopyrightText: 2026 Fakhri Adi Saputra
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.statusbar.phone;

import static android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;

import com.android.systemui.res.R;
import com.android.systemui.scene.shared.flag.SceneContainerFlag;

/** The media art, the pulse and the edge light in the window of the shade. */
final class ZeroOneOverlays {
    private final CentralSurfacesImpl mSurfaces;

    ZeroOneOverlays(CentralSurfacesImpl surfaces) {
        mSurfaces = surfaces;
    }

    private boolean mCustomOverlayHierarchyListenerInstalled;

    private ViewGroup getOverlayRoot() {
        if (SceneContainerFlag.isEnabled()) {
            ViewGroup windowRoot = mSurfaces.mNotificationShadeWindowController.getWindowRootView();
            if (windowRoot != null) {
                return windowRoot;
            }
        }
        return mSurfaces.getNotificationShadeWindowView();
    }

    private FrameLayout ensureOverlayContainer(ViewGroup root, int id, boolean foreground) {
        FrameLayout container = root.findViewById(id);
        if (container != null && container.getParent() != root) {
            // Scene container hides the legacy shade; never keep overlays parented there.
            detachFromParent(container);
            container = null;
        }
        if (container == null) {
            container = new FrameLayout(mSurfaces.mContext);
            container.setId(id);
            container.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));
            container.setClickable(false);
            container.setFocusable(false);
            container.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            container.setClipChildren(false);
            container.setClipToPadding(false);

            if (foreground || !SceneContainerFlag.isEnabled()) {
                root.addView(container);
            } else {
                View scene = root.findViewById(R.id.scene_container_root_composable);
                int index = scene != null ? Math.max(root.indexOfChild(scene), 0) : 1;
                root.addView(container, index);
            }
        }

        if (foreground) {
            container.bringToFront();
        } else if (SceneContainerFlag.isEnabled()) {
            View scene = root.findViewById(R.id.scene_container_root_composable);
            if (scene != null) {
                int sceneIndex = root.indexOfChild(scene);
                int overlayIndex = root.indexOfChild(container);
                if (overlayIndex > sceneIndex) {
                    root.removeView(container);
                    root.addView(container, sceneIndex);
                }
            }
        }
        return container;
    }

    private void installOverlayZOrderListener(ViewGroup root) {
        if (mCustomOverlayHierarchyListenerInstalled) {
            return;
        }
        mCustomOverlayHierarchyListenerInstalled = true;
        root.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                int childId = child.getId();
                if (childId == R.id.custom_overlay_container
                        || childId == R.id.custom_overlay_foreground) {
                    return;
                }
                if (root.findViewById(R.id.custom_overlay_foreground) == null
                        || root.findViewById(R.id.custom_overlay_container) == null) {
                    attachCustomOverlays();
                    return;
                }
                View foreground = root.findViewById(R.id.custom_overlay_foreground);
                if (foreground != null) {
                    foreground.bringToFront();
                }
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {}
        });
    }

    private ViewGroup getScrimOverlayContainer() {
        ViewGroup root = (ViewGroup) mSurfaces.getNotificationShadeWindowView();
        FrameLayout container = root.findViewById(R.id.custom_overlay_container);
        if (container != null) {
            return container;
        }

        container = new FrameLayout(mSurfaces.mContext);
        container.setId(R.id.custom_overlay_container);
        container.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        View scrimInFront = root.findViewById(R.id.scrim_in_front);
        int scrimIndex = Math.max(root.indexOfChild(scrimInFront) - 3, 0);
        root.addView(container, scrimIndex);
        return container;
    }

    /** Puts the views into the shade window, again if it was made anew. */
    void attachCustomOverlays() {
        if (SceneContainerFlag.isEnabled()) {
            ViewGroup root = getOverlayRoot();
            if (root == null) {
                return;
            }

            FrameLayout background = ensureOverlayContainer(
                    root, R.id.custom_overlay_container, false /* foreground */);
            FrameLayout foreground = ensureOverlayContainer(
                    root, R.id.custom_overlay_foreground, true /* foreground */);
            installOverlayZOrderListener(root);

            detachFromParent(mSurfaces.mMediaViewController.getMediaArtScrim());
            detachFromParent(mSurfaces.mPulseViewController.getPulseView());
            detachFromParent(mSurfaces.mEdgeLightViewController.getEdgeLightView());

            // Media art and pulse sit behind the scene container so lockscreen clocks, shortcuts,
            // and the UDFPS/lock icon stay on top. Edge light stays in front as a screen-edge glow.
            background.addView(mSurfaces.mMediaViewController.getMediaArtScrim(),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            background.addView(mSurfaces.mPulseViewController.getPulseView(),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            foreground.addView(mSurfaces.mEdgeLightViewController.getEdgeLightView(),
                    new FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT));
            return;
        }

        ViewGroup overlay = getScrimOverlayContainer();

        detachFromParent(mSurfaces.mMediaViewController.getMediaArtScrim());
        detachFromParent(mSurfaces.mPulseViewController.getPulseView());
        detachFromParent(mSurfaces.mEdgeLightViewController.getEdgeLightView());

        overlay.addView(mSurfaces.mMediaViewController.getMediaArtScrim(),
                new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.addView(mSurfaces.mPulseViewController.getPulseView(),
                new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        overlay.addView(mSurfaces.mEdgeLightViewController.getEdgeLightView(),
                new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static void detachFromParent(View v) {
        if (v == null) return;
        final ViewParent p = v.getParent();
        if (p instanceof ViewGroup) {
            ((ViewGroup) p).removeView(v);
        }
    }
}
