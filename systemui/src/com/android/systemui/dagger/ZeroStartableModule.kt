/*
 * SPDX-FileCopyrightText: DerpFest AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.dagger

import com.axion.applocker.AxAppLockerHelper
import com.android.systemui.CoreStartable
import com.android.systemui.ambientpicture.AmbientPictureController
import com.android.systemui.statusbar.policy.NetworkSpeedController
import com.android.systemui.zeroone.CameraProgressRing
import com.android.systemui.zeroone.FingerprintApps
import com.android.systemui.zeroone.MotionCuesController
import com.android.systemui.zeroone.OnlineWallpaper
import com.android.systemui.zeroone.ZeroOneOverlaysController
import com.android.systemui.zeroone.charging.ZeroOneChargingController
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

/** DerpFest-specific [CoreStartable] bindings. */
@Module
abstract class ZeroStartableModule {
    @Binds
    @IntoMap
    @ClassKey(AxAppLockerHelper::class)
    abstract fun bindAxAppLockerHelper(impl: AxAppLockerHelper): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(NetworkSpeedController::class)
    abstract fun bindNetworkSpeedController(impl: NetworkSpeedController): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(ZeroOneOverlaysController::class)
    abstract fun bindZeroOneOverlaysController(impl: ZeroOneOverlaysController): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(CameraProgressRing::class)
    abstract fun bindCameraProgressRing(impl: CameraProgressRing): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(FingerprintApps::class)
    abstract fun bindFingerprintApps(impl: FingerprintApps): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(OnlineWallpaper::class)
    abstract fun bindOnlineWallpaper(impl: OnlineWallpaper): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(AmbientPictureController::class)
    abstract fun bindAmbientPictureController(impl: AmbientPictureController): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(ZeroOneChargingController::class)
    abstract fun bindZeroOneChargingController(impl: ZeroOneChargingController): CoreStartable

    @Binds
    @IntoMap
    @ClassKey(MotionCuesController::class)
    abstract fun bindMotionCuesController(impl: MotionCuesController): CoreStartable
}
