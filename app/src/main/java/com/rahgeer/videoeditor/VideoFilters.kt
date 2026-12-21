package com.rahgeer.videoeditor

import androidx.media3.common.Effect
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.GaussianBlur
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter

/** Builds the clip's selected look, color filter, and manual color adjustments. */
internal fun colorEffects(c: Clip): List<Effect> {
    val list = mutableListOf<Effect>()
    when (c.filterIdx) {
        1 -> list.add(RgbFilter.createGrayscaleFilter())
        2 -> list.add(RgbAdjustment.Builder().setRedScale(1.15f).setBlueScale(0.88f).build())
        3 -> list.add(RgbAdjustment.Builder().setBlueScale(1.15f).setRedScale(0.88f).build())
        4 -> {
            list.add(HslAdjustment.Builder().adjustSaturation(40f).build())
            list.add(Contrast(0.15f))
        }
        5 -> {
            list.add(Brightness(0.08f))
            list.add(Contrast(-0.2f))
            list.add(HslAdjustment.Builder().adjustSaturation(-25f).build())
        }
        6 -> list.add(RgbFilter.createInvertedFilter())
    }
    when (c.lookIdx) {
        1 -> {
            list.add(Contrast(0.2f))
            list.add(HslAdjustment.Builder().adjustSaturation(-15f).build())
            list.add(RgbAdjustment.Builder().setRedScale(1.05f).setBlueScale(1.08f).build())
        }
        2 -> {
            list.add(HslAdjustment.Builder().adjustSaturation(-45f).build())
            list.add(
                RgbAdjustment.Builder()
                    .setRedScale(1.12f)
                    .setGreenScale(1.02f)
                    .setBlueScale(0.85f)
                    .build()
            )
            list.add(Brightness(0.05f))
        }
        3 -> {
            list.add(Contrast(0.35f))
            list.add(HslAdjustment.Builder().adjustSaturation(30f).build())
        }
        4 -> {
            list.add(Brightness(0.12f))
            list.add(Contrast(-0.15f))
            list.add(HslAdjustment.Builder().adjustSaturation(15f).build())
        }
    }
    if (c.brightness != 0f) list.add(Brightness(c.brightness))
    if (c.contrast != 0f) list.add(Contrast(c.contrast))
    if (c.saturation != 0f) list.add(HslAdjustment.Builder().adjustSaturation(c.saturation).build())
    if (c.blurSigma > 0f) list.add(GaussianBlur(c.blurSigma.coerceIn(0.1f, 24f)))
    return list
}

