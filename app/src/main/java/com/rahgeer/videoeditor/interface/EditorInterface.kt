@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, UnstableApi::class)

package com.rahgeer.videoeditor

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val NeonBrush = Brush.horizontalGradient(listOf(Color(0xFF8E44FF), Color(0xFF3D5AFE)))
private val GlowBorder = Brush.horizontalGradient(listOf(Color(0xFFB388FF), Color(0xFF40C4FF)))
private val SoftBg = Brush.verticalGradient(listOf(Color(0xFF16114A), Color(0xFF0B0920)))
private val CardBrush = Brush.verticalGradient(listOf(Color(0xFF1E1850), Color(0xFF151036)))
private val ClearBrush = Brush.horizontalGradient(listOf(Color(0x00000000), Color(0x00000000)))

private fun EditorCtx.togglePlay() {
    if (clips.isEmpty()) return
    if (isPlaying) {
        exoPlayer.pause()
    } else {
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            seekGlobal(0L)
            syncScroll()
        }
        exoPlayer.play()
    }
}

private fun EditorCtx.autoEnhance() {
    val c = clips.getOrNull(selected)
    if (c == null) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    updateClip(
        c.copy(
            brightness = (c.brightness + 0.04f).coerceAtMost(0.5f),
            contrast = (c.contrast + 0.12f).coerceAtMost(0.5f),
            saturation = (c.saturation + 18f).coerceAtMost(100f)
        )
    )
    toast("آٹو اینہانس لگ گیا (روشنی، کنٹراسٹ، رنگ)")
}

@Composable
private fun NeonChip(
    text: String,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (filled) NeonBrush else CardBrush)
            .border(1.dp, GlowBorder, RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = TextMain, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun TrackBar(width: Dp, c1: Color, c2: Color, label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(width)
            .height(20.dp)
            .padding(horizontal = 1.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(Brush.horizontalGradient(listOf(c1, c2)))
            .clickable { onClick() }
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(label, color = TextMain, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

@Composable
private fun QuickChip(icon: String, label: String, ready: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.horizontalGradient(
                    if (ready) listOf(Color(0xFF3D2A9A), Color(0xFF5B3FD6))
                    else listOf(Color(0xFF3A3322), Color(0xFF2A2518))
                )
            )
            .border(1.dp, if (ready) Color(0xFFB388FF) else Color(0x55FFC107), RoundedCornerShape(14.dp))
            .clickable(enabled = ready) { onClick() }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(icon, fontSize = 16.sp, color = TextMain)
        Column {
            Text(label, fontSize = 12.sp, color = TextMain, fontWeight = FontWeight.Bold, maxLines = 1)
            if (!ready) {
                Text("زیرِ تیاری", fontSize = 8.sp, color = Gold, maxLines = 1)
            }
        }
    }
}

@Composable
private fun GlowTool(
    tool: Tool,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .height(72.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (active) Brush.verticalGradient(listOf(Color(0xFF783BFF), Color(0xFF4520A8)))
                else Brush.verticalGradient(listOf(Color(0xFF252A3A), Color(0xFF171C29)))
            )
            .border(1.dp, if (active) Color(0xFFB99BFF) else Color(0x223D5AFE), RoundedCornerShape(13.dp))
            .clickable(enabled = tool.ready) { onClick() }
            .padding(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(tool.icon, fontSize = 21.sp, color = if (tool.ready) TextMain else Color(0x66FFFFFF))
        Text(
            tool.label,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            color = if (tool.ready) TextMain else TextDim,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
internal fun ColumnScope.TopBar(ed: EditorCtx) {
    with(ed) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111723))
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                NeonChip("☰") {
                    ProjectState.projects = listProjects()
                    ProjectState.showOpen = true
                }
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(11.dp))
                        .background(NeonBrush).border(1.dp, Color(0xFFB99BFF), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) { Text("▶", color = TextMain, fontSize = 23.sp, fontWeight = FontWeight.Black) }
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text("Rahgeer", color = TextMain, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text("VIDEO EDITOR", color = Color(0xFFB99BFF), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                NeonChip("👑 Pro") { toast("Rahgeer Pro") }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                NeonChip("⚙") {
                    TickerSettings.shown = false
                    activeTool = "انٹرفیس سیٹنگ"
                }
                NeonChip("▣ Save Project") {
                    if (saveProject(ProjectState.name)) toast("پراجیکٹ محفوظ ہو گیا")
                    else toast("پراجیکٹ محفوظ نہیں ہو سکا")
                }
                NeonChip("⇧ Export", filled = true) {
                    if (exportState == 0) startExport()
                }
            }
        }
    }
}
@Composable
internal fun ColumnScope.PreviewArea(ed: EditorCtx) {
    with(ed) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 140.dp)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.5.dp, GlowBorder, RoundedCornerShape(18.dp))
                .background(Color.Black)
                .clickable(enabled = clips.isEmpty() && !loading) { pickVideos() },
            contentAlignment = Alignment.Center
        ) {
            if (clips.isEmpty()) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎬", fontSize = 52.sp, color = TextMain)
                    Spacer(Modifier.height(10.dp))
                    Text("اپنا ویڈیو پروجیکٹ شروع کریں", color = TextDim, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    NeonChip(if (loading) "ویڈیوز لوڈ ہو رہی ہیں…" else "＋ میڈیا شامل کریں", filled = true) {
                        pickVideos()
                    }
                }
            } else {
                // Keep the actual video frame centered and dominant instead of
                // stretching it across a tall/empty preview panel.
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val (previewClipIndex, previewLocalMs) = locate(playheadMs.coerceAtMost(totalTrimmed()))
                    val previewClip = clips.getOrNull(previewClipIndex)
                    val previewAspect = previewClip?.let {
                        previewAspectRatio(it.width, it.height, it.rotation, it.cropIdx)
                    } ?: (16f / 9f)
                    val frameWidth = minOf(
                        maxWidth - 12.dp,
                        (maxHeight - 12.dp) * previewAspect
                    ).coerceAtLeast(1.dp)
                    val frameHeight = (frameWidth / previewAspect).coerceAtLeast(1.dp)
                    Box(
                        modifier = Modifier
                            .width(frameWidth)
                            .height(frameHeight)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                            .border(1.dp, Color(0x664F72FF), RoundedCornerShape(10.dp))
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                                    player = exoPlayer
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                        val previewOverlayBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                            initialValue = null,
                            key1 = previewClip?.overlayUri
                        ) {
                            value = withContext(Dispatchers.IO) {
                                previewClip?.overlayUri?.let { uri ->
                                    loadBitmap(context, uri, 1200)?.asImageBitmap()
                                }
                            }
                        }
                        previewClip?.drawing?.let { drawingBitmap ->
                            Image(
                                bitmap = drawingBitmap.asImageBitmap(),
                                contentDescription = "ویڈیو پر ڈرائنگ",
                                contentScale = ContentScale.FillBounds,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        previewOverlayBitmap?.let { bitmap ->
                            val imageAlignment = when (previewClip?.imagePos) {
                                0 -> Alignment.TopEnd
                                1 -> Alignment.TopStart
                                2 -> Alignment.BottomEnd
                                3 -> Alignment.BottomStart
                                else -> Alignment.Center
                            }
                            Image(
                                bitmap = bitmap,
                                contentDescription = "ویڈیو تصویر اوورلے",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .align(imageAlignment)
                                    .width(frameWidth * (0.34f * (previewClip?.overlayScale ?: 1f).coerceIn(0.2f, 2.5f)))
                                    .alpha((previewClip?.overlayOpacity ?: 1f).coerceIn(0f, 1f))
                                    .aspectRatio(bitmap.width.toFloat() / bitmap.height.coerceAtLeast(1))
                                    .padding(10.dp)
                            )
                        }
                        val previewSubtitle = previewClip?.let { clip ->
                            val clipTimeMs = (previewLocalMs / clip.speed.coerceAtLeast(0.01f)).toLong()
                            clip.subtitles.firstOrNull { cue ->
                                clipTimeMs >= cue.startMs && clipTimeMs < cue.endMs
                            }?.text
                        }
                        if (!previewSubtitle.isNullOrBlank()) {
                            Text(
                                previewSubtitle,
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 18.dp, vertical = 12.dp)
                                    .background(Color(0xCC000000), RoundedCornerShape(10.dp))
                                    .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                        val previewText = previewClip?.text.orEmpty()
                        if (previewText.isNotBlank() && previewClip != null) {
                            val textAlignment = when (previewClip.textPos) {
                                0 -> Alignment.TopCenter
                                1 -> Alignment.Center
                                else -> Alignment.BottomCenter
                            }
                            Text(
                                previewText,
                                color = Color(colorValues.getOrElse(previewClip.textColorIdx) { 0xFFFFFFFF.toInt() }),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(textAlignment)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .background(Color(0x66000000), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        val previewSticker = previewClip?.sticker.orEmpty()
                        if (previewSticker.isNotBlank() && previewClip != null) {
                            val stickerAlignment = when (previewClip.stickerPos) {
                                0 -> Alignment.TopEnd
                                1 -> Alignment.TopStart
                                2 -> Alignment.BottomEnd
                                3 -> Alignment.BottomStart
                                else -> Alignment.Center
                            }
                            Text(
                                previewSticker,
                                fontSize = 30.sp,
                                modifier = Modifier.align(stickerAlignment).padding(12.dp)
                            )
                        }
                        val previewShape = previewClip?.shape.orEmpty()
                        if (previewShape.isNotBlank() && previewClip != null) {
                            val shapeAlignment = when (previewClip.shapePos) {
                                0 -> Alignment.TopEnd
                                1 -> Alignment.TopStart
                                2 -> Alignment.BottomEnd
                                3 -> Alignment.BottomStart
                                else -> Alignment.Center
                            }
                            Text(
                                previewShape,
                                color = Color(colorValues.getOrElse(previewClip.shapeColorIdx) { 0xFFFFFFFF.toInt() }),
                                fontSize = 32.sp,
                                modifier = Modifier.align(shapeAlignment).padding(12.dp)
                            )
                        }
                        val badge = when (resolution) {
                            "4K" -> "4K ULTRA HD"
                            "1080p" -> "1080p HD"
                            else -> "720p HD"
                        }
                        Text(
                            badge,
                            color = Color.Black,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .background(Gold, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                        if (!isPlaying) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(NeonBrush)
                                    .border(2.dp, GlowBorder, CircleShape)
                                    .clickable { togglePlay() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text("▶", fontSize = 28.sp, color = TextMain)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.EditorHubBar(ed: EditorCtx) {
    with(ed) {
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF111723))
                .padding(horizontal = 9.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf(
                Triple("▣", "میڈیا", { pickVideos() }),
                Triple("♫", "آڈیو", { activeTool = "موسیقی" }),
                Triple("✦", "ایفیکٹ", { activeTool = "ایفیکٹس" }),
                Triple("T", "لیئر / ٹیکسٹ", { activeTool = "ٹیکسٹ شامل کریں" })
            ).forEach { item ->
                Column(
                    modifier = Modifier.weight(1f).height(49.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFF293246), Color(0xFF1B2230))))
                        .border(1.dp, Color(0x334F72FF), RoundedCornerShape(12.dp))
                        .clickable { item.third() },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(item.first, color = Color(0xFFB99BFF), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(item.second, color = TextMain, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.TransportBar(ed: EditorCtx) {
    with(ed) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(horizontalAlignment = Alignment.Start) {
                Row {
                    Text(
                        "↩️",
                        fontSize = 20.sp,
                        color = if (undoStack.isNotEmpty()) TextMain else Color(0x55FFFFFF),
                        modifier = Modifier.clickable { undo() }.padding(6.dp)
                    )
                    Text(
                        "↪️",
                        fontSize = 20.sp,
                        color = if (redoStack.isNotEmpty()) TextMain else Color(0x55FFFFFF),
                        modifier = Modifier.clickable { redo() }.padding(6.dp)
                    )
                }
                Text(
                    "${formatTime(playheadMs)} / ${formatTime(totalTrimmed())}",
                    color = TextDim,
                    fontSize = 11.sp
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "⏮",
                    fontSize = 24.sp,
                    color = TextMain,
                    modifier = Modifier
                        .clickable {
                            if (selected in clips.indices) {
                                seekGlobal(startOf(selected))
                                syncScroll()
                            }
                        }
                        .padding(6.dp)
                )
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(NeonBrush)
                        .border(1.5.dp, GlowBorder, CircleShape)
                        .clickable { togglePlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (isPlaying) "⏸" else "▶", fontSize = 22.sp, color = TextMain)
                }
                Text(
                    "⏭",
                    fontSize = 24.sp,
                    color = TextMain,
                    modifier = Modifier
                        .clickable {
                            if (selected in clips.indices) {
                                seekGlobal(startOf(selected) + clips[selected].trimmedMs - 1L)
                                syncScroll()
                            }
                        }
                        .padding(6.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (muteAll) "🔇" else "🔊",
                    fontSize = 22.sp,
                    color = TextMain,
                    modifier = Modifier
                        .clickable {
                            muteAll = !muteAll
                            toast(if (muteAll) "ویڈیوز کی آواز بند" else "ویڈیوز کی آواز بحال")
                        }
                        .padding(6.dp)
                )
                NeonChip(aspectNames[aspectIdx]) {
                    aspectIdx = (aspectIdx + 1) % aspectNames.size
                    toast("ایکسپورٹ کا سائز: ${aspectNames[aspectIdx]}")
                }
            }
        }
    }
}

@Composable
internal fun ColumnScope.TimelineArea(ed: EditorCtx) {
    with(ed) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            val hasText = clips.any { it.text.isNotBlank() }
            val hasSticker = clips.any { it.sticker.isNotEmpty() || it.shape.isNotEmpty() }
            val hasMusic = musicUri != null
            val hasVoiceover = voiceoverUri != null
            val hasSubtitles = clips.any { it.subtitles.isNotEmpty() }
            val extra = (if (hasText) 1 else 0) +
                (if (hasSticker) 1 else 0) +
                (if (hasMusic) 1 else 0) +
                (if (hasVoiceover) 1 else 0) +
                (if (hasSubtitles) 1 else 0)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((176 + extra * 24).dp)
                    .background(Color(0xFF0E0B26))
            ) {
                val halfW = maxWidth / 2
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .horizontalScroll(scrollState)
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.height(25.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Spacer(Modifier.width(halfW))
                        val totalSeconds = (totalTrimmed() / 1000L).toInt().coerceAtLeast(30)
                        val tickCount = (totalSeconds / 5) + 1
                        repeat(tickCount) { tick ->
                            Column(
                                modifier = Modifier.width((5f * dpPerSec).dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    "00:%02d".format(tick * 5),
                                    color = Color(0xFFCDD3E0),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Box(Modifier.width(1.dp).height(5.dp).background(Color(0xFF657087)))
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Spacer(Modifier.width(halfW))
                        clips.forEachIndexed { index, item ->
                            ClipBlock(
                                item = item,
                                selected = index == selected,
                                widthDp = (item.trimmedMs / 1000f * dpPerSec).dp,
                                index = index,
                                onClick = {
                                    seekGlobal(startOf(index))
                                    syncScroll()
                                },
                                onTrimStart = { trimEdge(index, it, true) },
                                onTrimEnd = { trimEdge(index, it, false) },
                                onTrimDone = { rebuild(playheadMs) }
                            )
                        }
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp)
                                .width(52.dp)
                                .height(64.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardBrush)
                                .border(1.dp, GlowBorder, RoundedCornerShape(8.dp))
                                .clickable { pickVideos() },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("➕", fontSize = 20.sp, color = TextMain)
                        }
                        Spacer(Modifier.width(halfW))
                    }

                    if (hasText) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(halfW))
                            clips.forEachIndexed { index, item ->
                                val w = (item.trimmedMs / 1000f * dpPerSec).dp
                                if (item.text.isNotBlank()) {
                                    TrackBar(w, Color(0xFF7C4DFF), Color(0xFF5B3FD6), "T  ${item.text}") {
                                        seekGlobal(startOf(index))
                                        syncScroll()
                                        activeTool = "ٹیکسٹ شامل کریں"
                                    }
                                } else {
                                    Spacer(Modifier.width(w).height(20.dp))
                                }
                            }
                        }
                    }

                    if (hasSticker) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(halfW))
                            clips.forEachIndexed { index, item ->
                                val w = (item.trimmedMs / 1000f * dpPerSec).dp
                                if (item.sticker.isNotEmpty() || item.shape.isNotEmpty()) {
                                    TrackBar(w, Color(0xFFE040FB), Color(0xFF7C4DFF), item.sticker + " " + item.shape) {
                                        seekGlobal(startOf(index))
                                        syncScroll()
                                        activeTool = "اسٹیکرز"
                                    }
                                } else {
                                    Spacer(Modifier.width(w).height(20.dp))
                                }
                            }
                        }
                    }

                    if (hasMusic) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val musicStart = musicOffsetMs.coerceAtMost(totalTrimmed())
                            val musicWidth = (totalTrimmed() - musicStart).coerceAtLeast(0L)
                            Spacer(Modifier.width(halfW + (musicStart / 1000f * dpPerSec).dp))
                            if (musicWidth > 0L) {
                                TrackBar(
                                    (musicWidth / 1000f * dpPerSec).dp,
                                    Color(0xFF00BFA5),
                                    Color(0xFF00897B),
                                    "♫  موسیقی"
                                ) {
                                    activeTool = "موسیقی"
                                }
                            }
                        }
                    }

                    if (hasVoiceover) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val offsetWidth = (voiceoverOffsetMs.coerceAtMost(totalTrimmed()) / 1000f * dpPerSec).dp
                            val remainingWidth = ((totalTrimmed() - voiceoverOffsetMs).coerceAtLeast(0L) / 1000f * dpPerSec).dp
                            Spacer(Modifier.width(halfW + offsetWidth))
                            if (remainingWidth > 0.dp) {
                                TrackBar(
                                    remainingWidth,
                                    Color(0xFFFF8A65),
                                    Color(0xFFE64A19),
                                    "🎙  وائس اوور"
                                ) {
                                    activeTool = "وائس اوور"
                                }
                            }
                        }
                    }

                    if (hasSubtitles) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(halfW))
                            clips.forEachIndexed { index, item ->
                                val w = (item.trimmedMs / 1000f * dpPerSec).dp
                                if (item.subtitles.isNotEmpty()) {
                                    TrackBar(
                                        w,
                                        Color(0xFFFFCA28),
                                        Color(0xFFF57F17),
                                        "CC  ${item.subtitles.size} سب ٹائٹل"
                                    ) {
                                        selected = index
                                        seekGlobal(startOf(index))
                                        syncScroll()
                                        activeTool = "سب ٹائٹل فائل"
                                    }
                                } else {
                                    Spacer(Modifier.width(w).height(20.dp))
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(Color(0xFFFF365E))
                )
            }
        }
    }
}

@Composable
internal fun ColumnScope.CutBar(ed: EditorCtx) {
    with(ed) {
        if (clips.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF111723))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("QUICK EDIT", color = Color(0xFFB99BFF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("ٹائم لائن کو سفید پلے ہیڈ پر لا کر کٹ لگائیں", color = TextDim, fontSize = 10.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        NeonChip("−") { zoom(0.7f) }
                        NeonChip("+") { zoom(1.4f) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    CutButton("✂", "Split", true, Modifier.weight(1.1f)) { splitAtPlayhead() }
                    CutButton("◀", "Trim L", false, Modifier.weight(1f)) { trimAtPlayhead(true) }
                    CutButton("▶", "Trim R", false, Modifier.weight(1f)) { trimAtPlayhead(false) }
                    CutButton("🗑", "Delete", false, Modifier.weight(1f)) { deleteSelected() }
                }
            }
        }
    }
}
@Composable
internal fun ColumnScope.ToolBar(ed: EditorCtx) {
    with(ed) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (interfaceCompact) 68.dp else 76.dp)
                .background(Color(0xFF171B27))
                .padding(horizontal = 5.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val featured = listOf(
                Tool("✂", "Cut", true), Tool("◀▶", "Split", true),
                Tool("◴", "Speed", true), Tool("▣", "Crop", true),
                Tool("↻", "Rotate", true), Tool("☷", "Adjust", true),
                Tool("◉", "Filter", true), Tool("✦", "Effect", true),
                Tool("▤", "Ratio", true), Tool("🗑", "Delete", true)
            )
            featured.forEach { tool ->
                val canonical = when (tool.label) {
                    "Cut" -> "کاٹیں"
                    "Split" -> "تقسیم"
                    "Speed" -> "رفتار"
                    "Crop" -> "کراپ"
                    "Rotate" -> "گھمائیں"
                    "Adjust" -> "رنگ درست کریں"
                    "Filter" -> "فلٹرز"
                    "Effect" -> "ایفیکٹس"
                    "Ratio" -> "سائز / ریشو"
                    "Delete" -> "حذف"
                    else -> tool.label
                }
                GlowTool(
                    tool = tool,
                    active = activeTool == canonical,
                    modifier = Modifier.weight(1f)
                ) { onToolClick(tool) }
            }
        }
    }
}

@Composable
internal fun EditorSideRail(ed: EditorCtx, modifier: Modifier = Modifier) {
    with(ed) {
        Column(
            modifier = modifier
                .background(Color(0xFF111723))
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            listOf(
                Triple("▣", "Media", "media"),
                Triple("♫", "Audio", "audio"),
                Triple("T", "Text", "text"),
                Triple("☻", "Stickers", "stickers"),
                Triple("✦", "Effects", "effects"),
                Triple("◉", "Filters", "filters"),
                Triple("•••", "More", "more")
            ).forEach { item ->
                val selectedRail = when (item.third) {
                    "media" -> activeTool == "میڈیا"
                    "audio" -> activeTool == "موسیقی"
                    "text" -> activeTool == "ٹیکسٹ شامل کریں"
                    "stickers" -> activeTool == "اسٹیکرز"
                    "effects" -> activeTool == "ایفیکٹس"
                    "filters" -> activeTool == "فلٹرز"
                    else -> activeTool == "تمام ٹولز"
                }
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f)
                        .heightIn(min = 38.dp, max = 68.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .then(if (selectedRail) Modifier.background(NeonBrush) else Modifier.background(Color(0xFF202838)))
                        .clickable {
                            when (item.third) {
                                "media" -> pickVideos()
                                "audio" -> activeTool = "موسیقی"
                                "text" -> activeTool = "ٹیکسٹ شامل کریں"
                                "stickers" -> activeTool = "اسٹیکرز"
                                "effects" -> activeTool = "ایفیکٹس"
                                "filters" -> activeTool = "فلٹرز"
                                else -> activeTool = "تمام ٹولز"
                            }
                        }.padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(item.first, color = TextMain, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(item.second, color = TextMain, fontSize = 9.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
internal fun RadialToolMenu(ed: EditorCtx, modifier: Modifier = Modifier) {
    var showHelp by remember { mutableStateOf(false) }
    with(ed) {
        Box(
            modifier = modifier.background(Color(0xFF101622)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier.size(if (interfaceCompact) 224.dp else 260.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Color(0xFF34354B), Color(0xFF171C2A))))
                    .border(2.dp, Color(0xFF68738E), CircleShape)
            ) {
                // Four independently actionable quadrants around the central Layer hub.
                Column(
                    modifier = Modifier.align(Alignment.TopCenter).clickable { pickVideos() }.padding(top = 15.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("▣", color = TextMain, fontSize = 25.sp)
                    Text("Media", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(
                    modifier = Modifier.align(Alignment.CenterStart).clickable { activeTool = "ایفیکٹس" }.padding(start = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("▰", color = TextMain, fontSize = 23.sp)
                    Text("Effect", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(
                    modifier = Modifier.align(Alignment.CenterEnd).clickable { activeTool = "موسیقی" }.padding(end = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("♫", color = TextMain, fontSize = 25.sp)
                    Text("Audio", color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).clickable {
                        if (isRecordingVoiceover) stopVoiceoverRecording()
                        else recordAudioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                    }.padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🎙", color = TextMain, fontSize = 23.sp)
                    Text(if (isRecordingVoiceover) "STOP REC" else "REC", color = TextMain, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    modifier = Modifier.align(Alignment.Center).size(70.dp).clip(CircleShape)
                        .background(NeonBrush).border(2.dp, Color(0xFFB99BFF), CircleShape)
                        .clickable { activeTool = "لیئر" },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Layer", color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
            Column(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 3.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                listOf("↶", "↷", "?", if (isPlaying) "Ⅱ" else "▶").forEachIndexed { index, symbol ->
                    Box(
                        modifier = Modifier.size(39.dp).clip(CircleShape)
                            .background(Color(0xFF252D40))
                            .border(1.dp, Color(0xFF66728C), CircleShape)
                            .clickable {
                                when (index) {
                                    0 -> undo()
                                    1 -> redo()
                                    2 -> showHelp = true
                                    else -> togglePlay()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(symbol, color = TextMain, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(
                "RAHGEER EDITOR",
                color = Color(0xFF9EA9C0),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            )
        }
        if (showHelp) {
            AlertDialog(
                onDismissRequest = { showHelp = false },
                title = { Text("Rahgeer Video Editor — مدد", color = TextMain) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("1. Media سے ایک یا زیادہ ویڈیوز شامل کریں۔", color = TextMain)
                        Text("2. ٹائم لائن پر کلپ منتخب کریں اور پلے ہیڈ کو مطلوبہ جگہ رکھیں۔", color = TextMain)
                        Text("3. نیچے Cut، Split، Speed، Crop، Rotate، Adjust، Filter اور Effect استعمال کریں۔", color = TextMain)
                        Text("4. دائیں گول مینو سے Audio، Effect، Layer اور REC کھولیں۔", color = TextMain)
                        Text("5. Save Project سے کام محفوظ کریں اور Export سے ویڈیو بنائیں۔", color = TextMain)
                        Text("Undo، Redo اور Play کے بٹن گول مینو کے دائیں جانب ہیں۔", color = TextDim)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showHelp = false }) {
                        Text("سمجھ گیا", color = Color(0xFFB99BFF))
                    }
                },
                containerColor = Panel
            )
        }
    }
}

@Composable
internal fun RightInspectorPanel(ed: EditorCtx, modifier: Modifier = Modifier) {
    with(ed) {
        Column(
            modifier = modifier
                .background(Color(0xFF141A28))
                .border(1.dp, Color(0xFF343D55), RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
                .verticalScroll(rememberScrollState())
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("TOOLS  /  PROPERTIES", color = Color(0xFFB99BFF), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                if (selected in clips.indices) "منتخب کلپ: ${selected + 1}" else "پروجیکٹ کنٹرول",
                color = TextMain, fontSize = 14.sp, fontWeight = FontWeight.Bold
            )
            val actions = listOf(
                Triple("▣", "میڈیا", { pickVideos() }),
                Triple("♫", "موسیقی", { activeTool = "موسیقی" }),
                Triple("T", "ٹیکسٹ شامل کریں", { activeTool = "ٹیکسٹ شامل کریں" }),
                Triple("✦", "ایفیکٹس", { activeTool = "ایفیکٹس" }),
                Triple("◉", "فلٹرز", { activeTool = "فلٹرز" }),
                Triple("▤", "تمام ٹولز", { activeTool = "تمام ٹولز" })
            )
            actions.forEach { action ->
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0xFF222B3D))
                        .border(1.dp, Color(0x334F72FF), RoundedCornerShape(11.dp))
                        .clickable { action.third() }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(action.first, color = Color(0xFFB99BFF), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    Text(action.second, color = TextMain, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Divider(color = Color(0x334F72FF))
            ToolPanel(ed)
        }
    }
}
