/*
 * SPDX-FileCopyrightText: 2027 bezke
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.wallpapers

import android.app.WallpaperManager.FLAG_LOCK
import android.app.WallpaperManager.FLAG_SYSTEM
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Rect
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.util.Log

/**
 * Effects on an image wallpaper. They are drawn by the GPU into the one frame that the wallpaper
 * has, so there is no second image in memory and nothing to pay for once that frame is there. The
 * colors of the system still come from the image itself.
 */
class WallpaperEffects(private val context: Context, private val redraw: Runnable) {
    private val handler = Handler(Looper.getMainLooper())
    private val notify = Runnable { redraw.run() }
    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                // "Reset" changes more than one key
                handler.removeCallbacks(notify)
                handler.postDelayed(notify, 150)
            }
        }

    init {
        for (key in KEYS) {
            context.contentResolver.registerContentObserver(
                Settings.System.getUriFor(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        }
    }

    fun close() {
        context.contentResolver.unregisterContentObserver(observer)
        handler.removeCallbacks(notify)
    }

    private fun read(key: String, default: Int, range: IntRange): Int =
        Settings.System.getIntForUser(
                context.contentResolver,
                key,
                default,
                UserHandle.USER_CURRENT,
            )
            .coerceIn(range)

    private fun appliesTo(flags: Int): Boolean =
        when (read(Settings.System.WALLPAPER_EFFECTS, 0, 0..3)) {
            BOTH -> true
            HOME_ONLY -> flags == FLAG_SYSTEM
            LOCK_ONLY -> flags == FLAG_LOCK
            else -> false
        }

    /**
     * Draws the image with its effects.
     *
     * @param flags which screens the wallpaper is for
     * @return false if there are none, so that the image has to be drawn as it is
     */
    fun draw(canvas: Canvas, bitmap: Bitmap, dest: Rect, flags: Int): Boolean {
        if (!canvas.isHardwareAccelerated || dest.isEmpty || !appliesTo(flags)) return false
        return try {
            val effect = build(dest.width().toFloat(), dest.height().toFloat()) ?: return false
            val node = RenderNode("WallpaperEffects")
            node.setPosition(0, 0, dest.width(), dest.height())
            val content = node.beginRecording()
            try {
                content.drawBitmap(bitmap, null, Rect(0, 0, dest.width(), dest.height()), null)
            } finally {
                node.endRecording()
            }
            node.setRenderEffect(effect)
            canvas.drawRenderNode(node)
            true
        } catch (e: RuntimeException) {
            Log.w(TAG, "Cannot draw the effects", e)
            false
        }
    }

    private fun build(width: Float, height: Float): RenderEffect? {
        var effect: RenderEffect? = null

        val style = read(Settings.System.WALLPAPER_STYLE, 0, 0..STYLE_SHARP)
        val strength = read(Settings.System.WALLPAPER_STYLE_STRENGTH, 50, 1..100) / 100f
        if (style >= STYLE_FRINGES) {
            val shader = RuntimeShader(STYLE_SHADER)
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("style", (style - STYLE_FRINGES).toFloat())
            shader.setFloatUniform("amount", strength)
            effect = RenderEffect.createRuntimeShaderEffect(shader, "content")
        }

        val blur = read(Settings.System.WALLPAPER_BLUR, 0, 0..100)
        if (blur > 0) {
            // In parts of the width, so that it looks the same on every display
            val radius = width * 0.08f * blur / 100f
            effect =
                effect?.let {
                    RenderEffect.createBlurEffect(radius, radius, it, Shader.TileMode.CLAMP)
                } ?: RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        }

        colors(style, strength)?.let { matrix ->
            val filter = ColorMatrixColorFilter(matrix)
            effect =
                effect?.let { RenderEffect.createColorFilterEffect(filter, it) }
                    ?: RenderEffect.createColorFilterEffect(filter)
        }

        val vignette = read(Settings.System.WALLPAPER_VIGNETTE, 0, 0..100) / 100f
        val grain = read(Settings.System.WALLPAPER_GRAIN, 0, 0..100) / 100f
        if (vignette > 0f || grain > 0f) {
            val shader = RuntimeShader(FINISH_SHADER)
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("vignette", vignette)
            shader.setFloatUniform("grain", grain)
            val finish = RenderEffect.createRuntimeShaderEffect(shader, "content")
            effect = effect?.let { RenderEffect.createChainEffect(finish, it) } ?: finish
        }
        return effect
    }

    /** Everything that only changes colors, as one matrix; null if nothing does. */
    private fun colors(style: Int, strength: Float): ColorMatrix? {
        val saturation = read(Settings.System.WALLPAPER_SATURATION, 100, 0..200) / 100f
        val contrast = read(Settings.System.WALLPAPER_CONTRAST, 100, 50..150) / 100f
        val warmth = read(Settings.System.WALLPAPER_WARMTH, 0, -50..50) / 100f
        val light = 1f - read(Settings.System.WALLPAPER_DIM, 0, 0..90) / 100f
        val tinted = style in STYLE_MONO..STYLE_NEGATIVE
        if (saturation == 1f && contrast == 1f && warmth == 0f && light == 1f && !tinted) {
            return null
        }
        val all = ColorMatrix()
        all.setSaturation(saturation)
        when (style) {
            STYLE_MONO -> all.postConcat(ColorMatrix().apply { setSaturation(1f - strength) })
            STYLE_SEPIA -> all.postConcat(mixed(SEPIA, strength))
            STYLE_NEGATIVE -> all.postConcat(mixed(NEGATIVE, strength))
        }
        if (contrast != 1f) {
            val offset = 127.5f * (1f - contrast)
            all.postConcat(
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, offset,
                        0f, contrast, 0f, 0f, offset,
                        0f, 0f, contrast, 0f, offset,
                        0f, 0f, 0f, 1f, 0f,
                    )
                )
            )
        }
        val scale = ColorMatrix()
        scale.setScale(light * (1f + warmth * 0.3f), light, light * (1f - warmth * 0.5f), 1f)
        all.postConcat(scale)
        return all
    }

    /** That much of the matrix, and the rest of the image as it is. */
    private fun mixed(matrix: FloatArray, share: Float): ColorMatrix {
        val plain = ColorMatrix().array
        return ColorMatrix(FloatArray(20) { plain[it] + (matrix[it] - plain[it]) * share })
    }

    private companion object {
        const val TAG = "WallpaperEffects"

        const val BOTH = 1
        const val HOME_ONLY = 2
        const val LOCK_ONLY = 3

        const val STYLE_MONO = 1
        const val STYLE_SEPIA = 2
        const val STYLE_NEGATIVE = 3
        // From here on they are in STYLE_SHADER
        const val STYLE_FRINGES = 4
        const val STYLE_SHARP = 7

        val SEPIA =
            floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        val NEGATIVE =
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            )

        const val STYLE_SHADER =
            """
            uniform shader content;
            uniform float2 size;
            uniform float style;
            uniform float amount;

            float3 at(float2 p) {
                return float3(content.eval(clamp(p, float2(0.5), size - float2(0.5))).rgb);
            }

            half4 main(float2 p) {
                float3 c = at(p);
                if (style < 0.5) {
                    // Color fringes that grow towards the edges, like those of a cheap lens
                    float2 d = (p / size - float2(0.5)) * amount * size.x * 0.05;
                    c = float3(at(p + d).r, c.g, at(p - d).b);
                } else if (style < 1.5) {
                    float cell = size.x * (0.006 + 0.05 * amount);
                    c = at((floor(p / cell) + float2(0.5)) * cell);
                } else if (style < 2.5) {
                    float levels = floor(mix(12.0, 2.0, amount) + 0.5);
                    c = floor(c * levels + float3(0.5)) / levels;
                } else {
                    float3 around = at(p + float2(1.5, 0.0)) + at(p - float2(1.5, 0.0))
                            + at(p + float2(0.0, 1.5)) + at(p - float2(0.0, 1.5));
                    c = clamp(c + (c - around * 0.25) * amount * 4.0, float3(0.0), float3(1.0));
                }
                return half4(half3(c), 1.0);
            }
            """

        const val FINISH_SHADER =
            """
            uniform shader content;
            uniform float2 size;
            uniform float vignette;
            uniform float grain;

            half4 main(float2 p) {
                float3 c = float3(content.eval(p).rgb);
                float edge = length(p / size - float2(0.5)) * 1.4142;
                c *= 1.0 - vignette * smoothstep(0.35, 1.0, edge);
                float2 q = mod(floor(p), float2(512.0));
                float noise = fract(sin(dot(q, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
                c = clamp(c + float3(noise * grain * 0.35), float3(0.0), float3(1.0));
                return half4(half3(c), 1.0);
            }
            """

        val KEYS =
            listOf(
                Settings.System.WALLPAPER_EFFECTS,
                Settings.System.WALLPAPER_STYLE,
                Settings.System.WALLPAPER_STYLE_STRENGTH,
                Settings.System.WALLPAPER_BLUR,
                Settings.System.WALLPAPER_DIM,
                Settings.System.WALLPAPER_SATURATION,
                Settings.System.WALLPAPER_CONTRAST,
                Settings.System.WALLPAPER_WARMTH,
                Settings.System.WALLPAPER_VIGNETTE,
                Settings.System.WALLPAPER_GRAIN,
            )
    }
}
