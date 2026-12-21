package com.rahgeer.videoeditor

import android.graphics.Typeface
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextOverlay

/** Tracks relative presentation time for animated text overlays. */
internal class TimeRef {
    private var first = Long.MIN_VALUE

    fun local(t: Long): Long {
        if (first == Long.MIN_VALUE) first = t
        return t - first
    }
}



/** Text styling and placement primitives shared by subtitles and title overlays. */
internal fun makeSpan(text: String, colorInt: Int, sizePx: Int, tf: Typeface?): SpannableString {
    val s = SpannableString(text)
    s.setSpan(ForegroundColorSpan(colorInt), 0, s.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    s.setSpan(AbsoluteSizeSpan(sizePx), 0, s.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    if (tf != null) {
        s.setSpan(FontSpan(tf), 0, s.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    } else {
        s.setSpan(StyleSpan(Typeface.BOLD), 0, s.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return s
}

internal fun makeText(
    text: String,
    colorInt: Int,
    sizePx: Int,
    x: Float,
    y: Float,
    tf: Typeface?
): TextOverlay {
    val settings = OverlaySettings.Builder()
        .setBackgroundFrameAnchor(x, y)
        .setOverlayFrameAnchor(0f, 0f)
        .build()
    return TextOverlay.createStaticTextOverlay(makeSpan(text, colorInt, sizePx, tf), settings)
}

internal fun animatedText(
    text: String,
    colorInt: Int,
    sizePx: Int,
    baseY: Float,
    mode: Int,
    tf: Typeface?
): TextOverlay {
    val span = makeSpan(text, colorInt, sizePx, tf)
    val ref = TimeRef()
    return object : TextOverlay() {
        override fun getText(presentationTimeUs: Long): SpannableString = span

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val t = ref.local(presentationTimeUs) / 1_000_000f
            val p = t.coerceIn(0f, 1f)
            val b = OverlaySettings.Builder().setOverlayFrameAnchor(0f, 0f)
            when (mode) {
                1 -> b.setBackgroundFrameAnchor(0f, baseY).setAlphaScale(p)
                2 -> b.setBackgroundFrameAnchor(0f, baseY - 0.4f * (1f - p)).setAlphaScale(p)
                3 -> b.setBackgroundFrameAnchor(0f, baseY)
                    .setAlphaScale(if ((t * 2f).toInt() % 2 == 0) 1f else 0.25f)
                else -> {
                    val s = if (p < 0.6f) p / 0.6f * 1.2f else 1.2f - (p - 0.6f) / 0.4f * 0.2f
                    b.setBackgroundFrameAnchor(0f, baseY).setScale(s, s)
                }
            }
            return b.build()
        }
    }
}


