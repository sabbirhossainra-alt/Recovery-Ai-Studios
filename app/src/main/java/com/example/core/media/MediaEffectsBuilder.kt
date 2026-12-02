package com.example.core.media

import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.Crop
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import com.example.core.model.FilterPreset
import com.example.core.model.TimelineClip

@UnstableApi
object MediaEffectsBuilder {

    fun buildVideoEffectsForClip(clip: TimelineClip): List<Effect> {
        val effects = mutableListOf<Effect>()

        // 1. Crop (normalized 0..1 to Media3 NDC -1..1)
        if (!clip.crop.isDefault) {
            val left = (clip.crop.left * 2f - 1f).coerceIn(-1f, 0.8f)
            val right = (clip.crop.right * 2f - 1f).coerceIn(left + 0.1f, 1f)
            val top = (1f - clip.crop.top * 2f).coerceIn(-0.8f, 1f)
            val bottom = (1f - clip.crop.bottom * 2f).coerceIn(-1f, top - 0.1f)
            effects.add(Crop(left, right, bottom, top))
        }

        // 2. Rotate & Flip
        val scaleX = if (clip.flipHorizontal) -1f else 1f
        val scaleY = if (clip.flipVertical) -1f else 1f
        if (clip.rotationDegrees != 0f || scaleX != 1f || scaleY != 1f) {
            effects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(-clip.rotationDegrees)
                    .setScale(scaleX, scaleY)
                    .build()
            )
        }

        // 3. Color Adjustments & Filter Presets
        val fx = clip.effects
        if (fx.brightness != 0f) {
            effects.add(Brightness(fx.brightness.coerceIn(-0.9f, 0.9f)))
        }
        if (fx.contrast != 1f) {
            effects.add(Contrast((fx.contrast - 1f).coerceIn(-0.8f, 0.9f)))
        }
        if (fx.saturation != 1f) {
            val satDelta = ((fx.saturation - 1f) * 100f).coerceIn(-100f, 100f)
            effects.add(HslAdjustment.Builder().adjustSaturation(satDelta).build())
        }
        if (fx.temperature != 0f) {
            val warm = fx.temperature.coerceIn(-0.5f, 0.5f)
            effects.add(
                RgbAdjustment.Builder()
                    .setRedScale(1f + warm * 0.45f)
                    .setBlueScale(1f - warm * 0.45f)
                    .build()
            )
        }

        when (fx.filterPreset) {
            FilterPreset.NONE -> Unit
            FilterPreset.NOIR_BW -> effects.add(RgbFilter.createGrayscaleFilter())
            FilterPreset.CINEMA_TEAL -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(0.92f)
                        .setGreenScale(1.02f)
                        .setBlueScale(1.12f)
                        .build()
                )
            }
            FilterPreset.WARM_GOLD -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.14f)
                        .setGreenScale(1.04f)
                        .setBlueScale(0.84f)
                        .build()
                )
            }
            FilterPreset.VIVID_POP -> {
                effects.add(HslAdjustment.Builder().adjustSaturation(38f).build())
                effects.add(Contrast(0.14f))
            }
            FilterPreset.COOL_SLATE -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(0.88f)
                        .setGreenScale(0.98f)
                        .setBlueScale(1.15f)
                        .build()
                )
            }
        }

        return effects
    }
}
