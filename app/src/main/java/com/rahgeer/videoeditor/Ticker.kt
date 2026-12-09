@file:OptIn(ExperimentalMaterial3Api::class, UnstableApi::class)

package com.rahgeer.videoeditor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextureOverlay
import com.google.common.collect.ImmutableList

// خبروں والی پٹی (نیوز ٹکر) کی ترتیبات، پوری ویڈیو کے لیے
internal object TickerSettings {
    var shown by mutableStateOf(false)
    var enabled by mutableStateOf(true)
    var text by mutableStateOf("")
    var label by mutableStateOf("تازہ خبر")
    var colorIdx by mutableIntStateOf(0)
    var speedIdx by mutableIntStateOf(1)
    var urduStyle by mutableStateOf(true)
    var fontIdx by mutableIntStateOf(0)
}

private val tickerColorNames = listOf("سرخ", "نیلا", "کالا", "سبز", "سنہری")
private val tickerBarColors = listOf(
    0xFFC62828.toInt(),
    0xFF1565C0.toInt(),
    0xFF212121.toInt(),
    0xFF2E7D32.toInt(),
    0xFFF9A825.toInt()
)
private val tickerLabelColors = listOf(
    0xFF7F0000.toInt(),
    0xFF0D2F6B.toInt(),
    0xFFC62828.toInt(),
    0xFF1B5E20.toInt(),
    0xFF212121.toInt()
)
private val tickerTextColors = listOf(
    0xFFFFFFFF.toInt(),
    0xFFFFFFFF.toInt(),
    0xFFFFFFFF.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF000000.toInt()
)
private val tickerSpeedNames = listOf("آہستہ", "درمیانہ", "تیز")
private val tickerSpeeds = listOf(0.10f, 0.18f, 0.30f)

private fun solidBitmap(w: Int, h: Int, color: Int): Bitmap {
    val b = Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    b.eraseColor(color)
    return b
}

private fun renderTickerText(text: String, size: Float, color: Int, tf: Typeface?, barH: Int): Bitmap {
    val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    paint.color = color
    paint.typeface = tf ?: Typeface.DEFAULT_BOLD
    paint.textSize = size
    var w = Layout.getDesiredWidth(text, paint).toInt() + 8
    if (w > 4000) {
        paint.textSize = size * 3900f / w
        w = Layout.getDesiredWidth(text, paint).toInt() + 8
    }
    val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .build()
    val bmp = Bitmap.createBitmap(w.coerceAtLeast(1), barH, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(bmp)
    cv.translate(0f, (barH - layout.height) / 2f)
    layout.draw(cv)
    return bmp
}

private fun labelBitmap(
    text: String,
    size: Float,
    textColor: Int,
    bgColor: Int,
    tf: Typeface?,
    barH: Int
): Bitmap {
    val t = renderTickerText(text, size, textColor, tf, barH)
    val pad = (barH * 0.5f).toInt()
    val bmp = solidBitmap(t.width + 2 * pad, barH, bgColor)
    android.graphics.Canvas(bmp).drawBitmap(t, pad.toFloat(), 0f, null)
    return bmp
}

private fun staticOverlay(bmp: Bitmap, sideX: Float): TextureOverlay {
    val settings = OverlaySettings.Builder()
        .setOverlayFrameAnchor(sideX, -1f)
        .setBackgroundFrameAnchor(sideX, -1f)
        .build()
    return BitmapOverlay.createStaticBitmapOverlay(bmp, settings)
}

// ایکسپورٹ کے وقت ویڈیو کے نیچے خبروں کی پٹی
internal fun tickerEffects(context: Context, c: Clip): List<Effect> {
    val s = TickerSettings
    if (!s.enabled) return emptyList()
    val items = s.text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.take(10)
    if (items.isEmpty()) return emptyList()
    val (ew, eh) = effectiveSize(c)
    if (ew <= 0 || eh <= 0) return emptyList()

    val barH = (eh * 0.09f).toInt().coerceAtLeast(48)
    val size = barH * 0.5f
    val tf = getTypeface(context, s.fontIdx)
    val idx = s.colorIdx.coerceIn(0, tickerBarColors.size - 1)
    val textColor = tickerTextColors[idx]
    val urdu = s.urduStyle

    val overlays = ArrayList<TextureOverlay>()
    overlays.add(staticOverlay(solidBitmap(ew, barH, tickerBarColors[idx]), -1f))

    val bitmaps = items.map { renderTickerText(it, size, textColor, tf, barH) }
    val gap = (ew * 0.12f).toInt()
    val offsets = ArrayList<Int>()
    var acc = 0
    for (b in bitmaps) {
        offsets.add(acc)
        acc += b.width + gap
    }
    val path = (ew + acc).toFloat()
    val speed = ew * tickerSpeeds[s.speedIdx.coerceIn(0, tickerSpeeds.size - 1)]
    val ref = TimeRef()

    bitmaps.forEachIndexed { i, bmp ->
        val off = offsets[i].toFloat()
        overlays.add(object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap = bmp

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                val t = ref.local(presentationTimeUs) / 1_000_000f
                val d = (((speed * t - off) % path) + path) % path
                val left = if (urdu) d - bmp.width else ew - d
                val x = -1f + 2f * left / ew
                return OverlaySettings.Builder()
                    .setOverlayFrameAnchor(-1f, -1f)
                    .setBackgroundFrameAnchor(x, -1f)
                    .build()
            }
        })
    }

    val label = s.label.trim()
    if (label.isNotEmpty()) {
        val lb = labelBitmap(label, size, 0xFFFFFFFF.toInt(), tickerLabelColors[idx], tf, barH)
        overlays.add(staticOverlay(lb, if (urdu) 1f else -1f))
    }
    return listOf(OverlayEffect(ImmutableList.copyOf(overlays)))
}

@Composable
private fun TickerMiniPreview() {
    val s = TickerSettings
    val idx = s.colorIdx.coerceIn(0, tickerBarColors.size - 1)
    val transition = rememberInfiniteTransition(label = "ticker")
    val f by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(durationMillis = 9000 - s.speedIdx * 3000, easing = LinearEasing)
        ),
        label = "tickerPos"
    )
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color(tickerBarColors[idx]))
    ) {
        val w = maxWidth
        val first = s.text.split('\n').firstOrNull { it.isNotBlank() } ?: "یہاں آپ کی خبر چلے گی"
        val tw = (first.length.coerceAtLeast(8) * 9).dp
        val x = if (s.urduStyle) -tw + (w + tw) * f else w - (w + tw) * f
        Text(
            first,
            color = Color(tickerTextColors[idx]),
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .wrapContentWidth(unbounded = true)
                .offset { IntOffset(x.roundToPx(), 0) }
        )
        val lb = s.label.trim()
        if (lb.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(if (s.urduStyle) Alignment.CenterEnd else Alignment.CenterStart)
                    .fillMaxHeight()
                    .background(Color(tickerLabelColors[idx]))
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(lb, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
internal fun ColumnScope.TickerPanel(ed: EditorCtx) {
    val s = TickerSettings
    if (!s.shown) return
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = Gold,
        unfocusedBorderColor = TextDim,
        cursorColor = Gold,
        focusedTextColor = TextMain,
        unfocusedTextColor = TextMain
    )
    val fontLabels = listOf("ڈیفالٹ") + fontDefs.mapIndexed { i, d ->
        d.name + if (getTypeface(ed.context, i + 1) != null) "" else " ⬇"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 300.dp)
            .background(Panel)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📰 نیوز ٹکر (خبروں کی پٹی)", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(
                "✖",
                color = TextMain,
                fontSize = 18.sp,
                modifier = Modifier.clickable { s.shown = false }.padding(4.dp)
            )
        }

        TickerMiniPreview()

        ChipRow(listOf("بند", "آن"), if (s.enabled) 1 else 0) { s.enabled = it == 1 }

        OutlinedTextField(
            value = s.text,
            onValueChange = { s.text = it },
            label = { Text("خبریں لکھیں (ہر خبر نئی لائن میں)", color = TextDim) },
            minLines = 2,
            maxLines = 5,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors
        )
        OutlinedTextField(
            value = s.label,
            onValueChange = { s.label = it },
            label = { Text("ٹائٹل (مثلاً تازہ خبر، بریکنگ نیوز)", color = TextDim) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors
        )

        Text("رنگ", color = TextDim, fontSize = 12.sp)
        ChipRow(tickerColorNames, s.colorIdx) { s.colorIdx = it }
        Text("رفتار", color = TextDim, fontSize = 12.sp)
        ChipRow(tickerSpeedNames, s.speedIdx) { s.speedIdx = it }
        Text("انداز", color = TextDim, fontSize = 12.sp)
        ChipRow(
            listOf("اردو: بائیں سے دائیں، ٹائٹل دائیں", "انگریزی: دائیں سے بائیں، ٹائٹل بائیں"),
            if (s.urduStyle) 0 else 1
        ) { s.urduStyle = it == 0 }
        Text("فونٹ", color = TextDim, fontSize = 12.sp)
        ChipRow(fontLabels, s.fontIdx) { idx ->
            if (idx == 0 || getTypeface(ed.context, idx) != null) {
                s.fontIdx = idx
            } else {
                ed.toast("پہلے ٹیکسٹ ← اردو فونٹس سے فونٹس ڈاؤن لوڈ کریں")
            }
        }
        Text(
            "پٹی ایکسپورٹ شدہ ویڈیو کے نیچے سب ویڈیوز پر لگے گی۔ اوپر کی پٹی صرف نمونہ ہے۔",
            color = TextDim,
            fontSize = 11.sp
        )
    }
}
