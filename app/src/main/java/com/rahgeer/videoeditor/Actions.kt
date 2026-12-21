@file:OptIn(UnstableApi::class)

package com.rahgeer.videoeditor

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun EditorCtx.deleteSelected() {
    if (selected !in clips.indices) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    val start = startOf(selected)
    clips.removeAt(selected)
    rebuild(start)
}

internal fun EditorCtx.duplicateSelected() {
    if (selected !in clips.indices) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    clips.add(selected + 1, clips[selected])
    rebuild(startOf(selected + 1))
}

internal fun EditorCtx.moveSelected(delta: Int) {
    val target = selected + delta
    if (selected !in clips.indices || target !in clips.indices) {
        toast("کلپ مزید اس طرف نہیں جا سکتا")
        return
    }
    val c = clips.removeAt(selected)
    clips.add(target, c)
    rebuild(startOf(target))
}

internal fun EditorCtx.splitAtPlayhead() {
    if (clips.isEmpty()) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    val (i, local) = locate(playheadMs)
    val c = clips[i]
    val split = splitClipAtLocalPosition(c, local)
    if (split == null) {
        toast("تقسیم کے لیے دونوں طرف کم از کم 200 ملی سیکنڈ جگہ رکھیں")
        return
    }
    clips[i] = split.first
    clips.add(i + 1, split.second)
    rebuild(playheadMs)
    toast("کلپ دو حصوں میں تقسیم ہو گیا")
}

internal fun EditorCtx.trimAtPlayhead(left: Boolean) {
    if (clips.isEmpty()) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    val (i, local) = locate(playheadMs)
    val c = clips[i]
    if (local < 200L || local > c.trimmedMs - 200L) {
        toast("سفید لکیر کو کلپ کے اندر لائیں (کناروں سے ذرا ہٹ کر)")
        return
    }
    val frac = c.startFrac + local.toFloat() / c.durationMs
    if (left) {
        clips[i] = c.copy(startFrac = frac)
        rebuild(startOf(i))
    } else {
        clips[i] = c.copy(endFrac = frac)
        rebuild(startOf(i) + clips[i].trimmedMs - 1L)
    }
}

internal fun EditorCtx.trimEdge(index: Int, dragPx: Float, isStart: Boolean) {
    if (index !in clips.indices) return
    val c = clips[index]
    val df = (dragPx / pxPerMs()) / c.durationMs
    val minF = 300f / c.durationMs
    clips[index] = if (isStart) {
        val upper = (c.endFrac - minF).coerceAtLeast(0f)
        c.copy(startFrac = (c.startFrac + df).coerceIn(0f, upper))
    } else {
        val lower = (c.startFrac + minF).coerceAtMost(1f)
        c.copy(endFrac = (c.endFrac + df).coerceIn(lower, 1f))
    }
}

internal fun EditorCtx.zoom(factor: Float) {
    dpPerSec = (dpPerSec * factor).coerceIn(15f, 240f)
    syncScroll()
}

internal fun EditorCtx.downloadFonts() {
    if (downloadingFonts) return
    downloadingFonts = true
    scope.launch {
        var ok = 0
        fontDefs.forEachIndexed { i, d ->
            fontMsg = "ڈاؤن لوڈ ${i + 1}/${fontDefs.size}: ${d.name}"
            val done = withContext(Dispatchers.IO) {
                getTypeface(context, i + 1) != null || downloadFont(context, d)
            }
            if (done) ok++
            fontsVersion++
        }
        fontMsg = if (ok == fontDefs.size) {
            "✅ تمام فونٹس تیار ہیں"
        } else {
            "$ok/${fontDefs.size} فونٹس ملے، انٹرنیٹ چیک کریں"
        }
        downloadingFonts = false
    }
}

internal fun EditorCtx.freezeFrameAtPlayhead() {
    val c = clips.getOrNull(selected)
    if (c == null) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    // playheadMs and startOf() use the editor's source-timeline units.
    // Do not multiply by playback speed here; doing so selects the wrong frame
    // whenever the clip is sped up or slowed down.
    val localMs = (playheadMs - startOf(selected)).coerceIn(0L, c.trimmedMs.coerceAtLeast(1L) - 1L)
    val sourceMs = freezeFrameSourceTime(c.startFrac, c.endFrac, c.durationMs, localMs)
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, c.uri)
        val frame = retriever.getFrameAtTime(sourceMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
            ?: throw IllegalStateException("فریم حاصل نہیں ہو سکا")
        val file = File(context.cacheDir, "rahgeer_freeze_${System.nanoTime()}.png")
        file.outputStream().use { out ->
            if (!frame.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                throw java.io.IOException("فریم محفوظ نہیں ہو سکا")
            }
        }
        val oldPath = c.freezeFrameUri?.takeIf { it.scheme == "file" }?.path
        clips[selected] = c.copy(
            freezeFrameUri = Uri.fromFile(file),
            freezeFrameAtMs = localMs,
            freezeFrameDurationMs = freezeFrameDurationWithinClip(c.trimmedMs, localMs, 1000L)
        )
        oldPath?.let { File(it).takeIf { f -> f.name.startsWith("rahgeer_freeze_") }?.delete() }
        applyPreview(clips[selected])
        toast("فریز فریم شامل ہو گیا، اب مدت منتخب کریں")
    } catch (e: Exception) {
        toast("فریز فریم نہیں بن سکا: ${e.message ?: "نامعلوم خرابی"}")
    } finally {
        retriever.release()
    }
}

internal fun EditorCtx.commitDrawing() {
    val c = clips.getOrNull(selected)
    if (c != null && strokes.isNotEmpty() && boxSize.width > 0 && boxSize.height > 0) {
        val (ew, eh) = effectiveSize(c)
        if (ew > 0 && eh > 0 && ew.toLong() * eh <= 4096L * 2304L) {
            val bmp = Bitmap.createBitmap(ew, eh, Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(bmp)
            val sx = ew.toFloat() / boxSize.width
            val sy = eh.toFloat() / boxSize.height
            val paint = android.graphics.Paint()
            paint.isAntiAlias = true
            paint.strokeCap = android.graphics.Paint.Cap.ROUND
            strokes.forEach { s ->
                paint.color = s.color
                paint.strokeWidth = s.width * sx
                if (s.points.size == 1) {
                    cv.drawPoint(s.points[0].x * sx, s.points[0].y * sy, paint)
                }
                for (i in 1 until s.points.size) {
                    cv.drawLine(
                        s.points[i - 1].x * sx,
                        s.points[i - 1].y * sy,
                        s.points[i].x * sx,
                        s.points[i].y * sy,
                        paint
                    )
                }
            }
            updateClip(c.copy(drawing = bmp))
            toast("ڈرائنگ محفوظ ہو گئی، پریویو اور ایکسپورٹ دونوں میں نظر آئے گی")
        }
    }
    drawing = false
}

internal fun EditorCtx.shareTo(pkg: String?) {
    val uri = lastExportUri
    if (uri == null) {
        toast("پہلے ویڈیو ایکسپورٹ کریں")
        return
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = if (lastExportIsAudio) "audio/mp4" else "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (pkg != null) setPackage(pkg)
    }
    try {
        if (pkg == null) {
            context.startActivity(Intent.createChooser(intent, "شیئر کریں"))
        } else {
            context.startActivity(intent)
        }
    } catch (e: Exception) {
        toast("یہ ایپ فون میں نہیں ملی")
    }
}

internal fun EditorCtx.startExport(audioOnly: Boolean = false) {
    if (exportState != 0) {
        toast("ایک ایکسپورٹ پہلے سے جاری ہے، مکمل ہونے کا انتظار کریں")
        return
    }
    if (clips.isEmpty()) {
        toast("پہلے ویڈیو چنیں")
        return
    }
    if (clips.any { it.trimmedMs <= 0L || it.outDur <= 0L }) {
        toast("ایک یا زیادہ کلپس کی مدت درست نہیں، پہلے ٹائم لائن درست کریں")
        return
    }
    cleanupExportSilenceFiles(context)
    val snapshot = clips.toList()
    if (!audioOnly && snapshot.any { it.reverse }) {
        if (snapshot.any { it.reverse && it.trimmedMs > MAX_REVERSE_CLIP_MS }) {
            toast("ریورس کے لیے پہلے کلپ کو 30 سیکنڈ یا اس سے کم کاٹیں")
            return
        }
        exoPlayer.pause()
        exportCancelled = false
        exportProgress = 0f
        exportMessage = "ریورس ویڈیو تیار ہو رہی ہے..."
        exportState = 1
        scope.launch {
            val prepared = withContext(Dispatchers.IO) {
                snapshot.map { clip -> if (clip.reverse) reverseClipForExport(context, clip) else clip }
            }
            if (exportCancelled) {
                exportState = 0
                exportMessage = "ایکسپورٹ منسوخ کر دیا گیا"
                return@launch
            }
            if (prepared.any { it == null }) {
                exportState = 3
                exportMessage = "ریورس ویڈیو تیار نہیں ہو سکی۔ اصل ویڈیو، خالی اسٹوریج اور کلپ کی مدت چیک کریں۔"
                return@launch
            }
            exportState = 0
            startExportPrepared(audioOnly, prepared.filterNotNull())
        }
        return
    }
    startExportPrepared(audioOnly, snapshot)
}

private fun EditorCtx.startExportPrepared(audioOnly: Boolean, exportClips: List<Clip>) {
    if (exportClips.any { it.trimmedMs <= 0L || it.outDur <= 0L }) {
        exportState = 3
        exportMessage = "ایک یا زیادہ کلپس کی مدت درست نہیں"
        return
    }
    if (exportClips.isEmpty()) {
        exportState = 3
        exportMessage = "ایکسپورٹ کے لیے ویڈیو موجود نہیں"
        return
    }
    cleanupExportSilenceFiles(context)
    exoPlayer.pause()

    val (outW, outH) = outputSize(exportClips[0], resolution, aspectIdx)
    val presentation = Presentation.createForWidthAndHeight(
        outW,
        outH,
        Presentation.LAYOUT_SCALE_TO_FIT
    )

    val items = exportClips.map { c ->
        val builder = EditedMediaItem.Builder(mediaItemFor(c))
        if (audioOnly) {
            builder.setRemoveVideo(true)
            builder.setEffects(Effects(audioProcessors(c), emptyList()))
        } else {
            if (muteAll || c.reverse) builder.setRemoveAudio(true)
            val videoFx = exportVideoEffects(context, c, presentation, watermark, transitionIdx).toMutableList()
            val tickerFx = tickerEffects(context, c)
            if (tickerFx.isNotEmpty()) {
                videoFx.addAll(videoFx.size - 1, tickerFx)
            }
            builder.setEffects(Effects(audioProcessors(c), videoFx))
        }
        builder.build()
    }

    val sequences = mutableListOf(EditedMediaItemSequence(items))
    val music = musicUri
    if (!audioOnly && music != null) {
        val totalOut = exportClips.sumOf { it.outDur }
        val musicOffset = mapTimelinePositionToOutputTime(exportClips, musicOffsetMs).coerceIn(0L, totalOut)
        val remainingOut = totalOut - musicOffset
        val sourceMusicDur = audioDurationMs(context, music)
        val musicDur = if (sourceMusicDur > 0L) minOf(sourceMusicDur, remainingOut) else remainingOut
        if (musicDur > 0L) {
            val musicItem = MediaItem.Builder()
                .setUri(music)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0)
                        .setEndPositionMs(musicDur)
                        .build()
                )
                .build()
            val musicFadeIn = musicFadeInMs.coerceIn(0, musicDur.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val musicFadeOut = musicFadeOutMs.coerceIn(0, musicDur.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val musicAudioFx = if (musicVolume != 1f || musicFadeIn > 0 || musicFadeOut > 0) {
                listOf(AudioFxProcessor(musicVolume.coerceIn(0f, 1.5f), 0, 0, musicFadeIn, musicFadeOut, musicDur))
            } else {
                emptyList()
            }
            val musicEdited = EditedMediaItem.Builder(musicItem)
                .setRemoveVideo(true)
                .setEffects(Effects(musicAudioFx, emptyList()))
                .build()
            val musicSequenceItems = mutableListOf<EditedMediaItem>()
            if (musicOffset > 0L) {
                val silenceFile = File(context.cacheDir, "rahgeer_music_silence_${musicOffset}.wav")
                writeSilenceWav(silenceFile, musicOffset)
                musicSequenceItems.add(
                    EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile)))
                        .setRemoveVideo(true)
                        .build()
                )
            }
            musicSequenceItems.add(musicEdited)
            sequences.add(EditedMediaItemSequence(musicSequenceItems))
        }
    }
    val soundEffect = soundEffectUri
    if (!audioOnly && soundEffect != null) {
        val totalVideoDuration = exportClips.sumOf { it.outDur }
        val effectOffset = mapTimelinePositionToOutputTime(exportClips, soundEffectOffsetMs).coerceIn(0L, totalVideoDuration)
        val sourceEffectDuration = audioDurationMs(context, soundEffect)
        val effectDuration = if (sourceEffectDuration > 0L) {
            minOf(sourceEffectDuration, totalVideoDuration - effectOffset)
        } else {
            totalVideoDuration - effectOffset
        }
        if (effectDuration > 0L) {
            val effectItem = MediaItem.Builder()
                .setUri(soundEffect)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0)
                        .setEndPositionMs(effectDuration)
                        .build()
                )
                .build()
            val effectFadeIn = soundEffectFadeInMs.coerceIn(0, effectDuration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val effectFadeOut = soundEffectFadeOutMs.coerceIn(0, effectDuration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val effectFx = if (soundEffectVolume != 1f || effectFadeIn > 0 || effectFadeOut > 0) {
                listOf(AudioFxProcessor(soundEffectVolume.coerceIn(0f, 1.5f), 0, 0, effectFadeIn, effectFadeOut, effectDuration))
            } else emptyList()
            val effectEdited = EditedMediaItem.Builder(effectItem)
                .setRemoveVideo(true)
                .setEffects(Effects(effectFx, emptyList()))
                .build()
            val effectSequenceItems = mutableListOf<EditedMediaItem>()
            if (effectOffset > 0L) {
                val silenceFile = File(context.cacheDir, "rahgeer_sfx_silence_${effectOffset}.wav")
                writeSilenceWav(silenceFile, effectOffset)
                effectSequenceItems.add(
                    EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile)))
                        .setRemoveVideo(true)
                        .build()
                )
            }
            effectSequenceItems.add(effectEdited)
            sequences.add(EditedMediaItemSequence(effectSequenceItems))
        }
    }
    val voice = voiceoverUri
    if (!audioOnly && voice != null) {
        val totalVideoDuration = exportClips.sumOf { it.outDur }
        val voiceOffset = mapTimelinePositionToOutputTime(exportClips, voiceoverOffsetMs).coerceIn(0L, totalVideoDuration)
        val remainingVoiceDuration = totalVideoDuration - voiceOffset
        val sourceVoiceDuration = audioDurationMs(context, voice)
        val voiceDur = if (sourceVoiceDuration > 0L) {
            minOf(sourceVoiceDuration, remainingVoiceDuration)
        } else {
            remainingVoiceDuration
        }
        if (voiceDur > 0L) {
            val voiceItem = MediaItem.Builder()
                .setUri(voice)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0)
                        .setEndPositionMs(voiceDur)
                        .build()
                )
                .build()
            val fadeIn = voiceoverFadeInMs.coerceIn(0, voiceDur.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val fadeOut = voiceoverFadeOutMs.coerceIn(0, voiceDur.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val voiceFx = if (voiceoverVolume != 1f || fadeIn > 0 || fadeOut > 0) {
                listOf(AudioFxProcessor(voiceoverVolume.coerceIn(0f, 1.5f), 0, 0, fadeIn, fadeOut, voiceDur))
            } else emptyList()
            val voiceEdited = EditedMediaItem.Builder(voiceItem)
                .setRemoveVideo(true)
                .setEffects(Effects(voiceFx, emptyList()))
                .build()
            val voiceSequenceItems = mutableListOf<EditedMediaItem>()
            if (voiceOffset > 0L) {
                val silenceFile = File(context.cacheDir, "rahgeer_voice_silence_${voiceOffset}.wav")
                writeSilenceWav(silenceFile, voiceOffset)
                val silenceItem = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(silenceFile)))
                    .setRemoveVideo(true)
                    .build()
                voiceSequenceItems.add(silenceItem)
            }
            voiceSequenceItems.add(voiceEdited)
            sequences.add(EditedMediaItemSequence(voiceSequenceItems))
        }
    }
    val project = Composition.Builder(sequences).build()

    val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
    val ext = if (audioOnly) "m4a" else "mp4"
    val outFile = File(dir, "rahgeer_${System.currentTimeMillis()}.$ext")

    exportProgress = 0f
    exportMessage = ""
    exportCancelled = false
    exportFile = outFile
    lastExportIsAudio = audioOnly

    // Export profiles use practical H.264 target bitrates. Higher frame-rate
    // sources receive extra bitrate headroom to reduce motion artifacts.
    val resolutionBitrate = when (resolution) {
        "720p" -> 5_000_000
        "4K" -> 18_000_000
        else -> 10_000_000
    }
    val qualityFactor = when (quality) {
        "کم" -> 0.60f
        "درمیانہ" -> 1.0f
        else -> 1.60f
    }
    val frameRateFactor = when (fps) {
        "24" -> 0.85f
        "60" -> 1.50f
        else -> 1.0f
    }
    val bitrate = (resolutionBitrate * qualityFactor * frameRateFactor)
        .toInt()
        .coerceIn(1_500_000, 45_000_000)

    val tb = Transformer.Builder(context)
    if (audioOnly) {
        tb.setAudioMimeType(MimeTypes.AUDIO_AAC)
    } else {
        tb.setEncoderFactory(
            DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(bitrate).build()
                )
                .build()
        )
    }
    val t = tb
        .addListener(object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                cleanupExportSilenceFiles(context)
                if (exportCancelled) {
                    outFile.delete()
                    exportFile = null
                    transformer = null
                    exportState = 0
                    return
                }
                exportProgress = 100f
                exportState = 4
                scope.launch {
                    // Gallery insertion can fail independently after encoding succeeds
                    // (for example, MediaStore permission or storage-provider errors).
                    // Keep the encoded file and always leave the export UI in a finished state.
                    val saved = try {
                        withContext(Dispatchers.IO) {
                            saveToGallery(context, outFile, audioOnly)
                        }
                    } catch (_: Exception) {
                        null
                    }
                    lastExportUri = saved
                    exportMessage = if (saved != null) {
                        if (audioOnly) "آڈیو محفوظ ہو گئی (Music/Rahgeer)"
                        else "ویڈیو گیلری میں محفوظ ہو گئی (Movies/Rahgeer)"
                    } else {
                        "گیلری میں محفوظ نہیں ہو سکی۔ فائل یہاں موجود ہے:\n${outFile.absolutePath}"
                    }
                    exportFile = null
                    transformer = null
                    exportState = 2
                }
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                cleanupExportSilenceFiles(context)
                if (exportCancelled) {
                    outFile.delete()
                    exportFile = null
                    transformer = null
                    exportState = 0
                    return
                }
                exportFile = null
                transformer = null
                exportState = 3
                exportMessage = "ایکسپورٹ میں مسئلہ پیش آیا"
            }
        })
        .build()
    transformer = t
    exportState = 1
    try {
        t.start(project, outFile.absolutePath)
    } catch (e: Exception) {
        // Some devices reject an encoder/output configuration synchronously,
        // before Transformer can report an asynchronous onError callback.
        try { outFile.delete() } catch (_: Exception) {}
        transformer = null
        exportFile = null
        exportState = 3
        exportMessage = "ایکسپورٹ شروع نہیں ہو سکا: ${e.localizedMessage ?: "ڈیوائس کی انکوڈنگ سیٹنگ دستیاب نہیں"}"
    }
}

internal fun EditorCtx.cancelExport() {
    if (exportState != 1) return
    exportCancelled = true
    try {
        transformer?.cancel()
    } catch (_: Exception) {
    }
    exportFile?.let { file ->
        try { file.delete() } catch (_: Exception) {}
    }
    cleanupExportSilenceFiles(context)
    transformer = null
    exportFile = null
    exportState = 0
    exportProgress = 0f
    exportMessage = "ایکسپورٹ منسوخ کر دیا گیا"
}

internal fun EditorCtx.onToolClick(tool: Tool) {
    val needsClip = selected in clips.indices
    // The visible KineMaster-style toolbar uses short English labels. Convert
    // them to the editor's canonical Urdu action IDs before dispatching so the
    // buttons open the same real tools as the full tool catalogue.
    val action = when (tool.label) {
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
    if (action != "نیوز ٹکر") TickerSettings.shown = false
    when (action) {
        "نیوز ٹکر" -> {
            activeTool = ""
            TickerSettings.shown = true
        }
        "کاٹیں" -> {
            if (needsClip) activeTool = action else toast("پہلے ویڈیو چنیں")
        }
        "تقسیم" -> splitAtPlayhead()
        "بائیں حذف" -> trimAtPlayhead(true)
        "دائیں حذف" -> trimAtPlayhead(false)
        "حذف" -> deleteSelected()
        "نقل بنائیں" -> duplicateSelected()
        "پہلے لائیں" -> moveSelected(-1)
        "بعد لے جائیں" -> moveSelected(1)
        "کراپ", "گھمائیں", "رفتار", "فلٹرز", "ایفیکٹس", "رنگ درست کریں",
        "روشنی / کنٹراسٹ", "فریمز اور بارڈر", "سب ٹائٹل فائل", "ٹیکسٹ شامل کریں", "ٹیکسٹ رنگ",
        "اردو فونٹس", "ٹیکسٹ ٹیمپلیٹس", "ٹیکسٹ اینیمیشن", "اسٹیکرز", "ایموجی",
        "شکلیں", "تصویر اوورلے", "وائس چینجر", "آواز کی سطح", "ایکولائزر",
        "شور ہٹائیں", "فیڈ اِن / آؤٹ", "موشن ایفیکٹ", "فلم گرین",
        "بلر", "شفافیت / بلینڈ", "کی فریم", "فریز فریم", "الٹا چلائیں", "GIF", "اسٹیبلائزر", "گرین اسکرین", "بیک گراؤنڈ تبدیلی", "اسپلٹ اسکرین", "پکچر اِن پکچر", "ترجمہ" -> {
            if (needsClip) activeTool = action else toast("پہلے ویڈیو چنیں")
        }
        "ڈرائنگ" -> {
            if (needsClip) {
                strokes.clear()
                strokePoints = emptyList()
                drawing = true
            } else {
                toast("پہلے ویڈیو چنیں")
            }
        }
        "سائز / ریشو", "موسیقی", "وائس اوور", "ساؤنڈ ایفیکٹس", "ٹرانزیشنز", "ایکسپورٹ سیٹنگ" -> activeTool = action
        "واٹر مارک" -> {
            watermark = !watermark
            toast(if (watermark) "واٹر مارک آن" else "واٹر مارک بند")
        }
        "خاموش کریں" -> {
            muteAll = !muteAll
            toast(if (muteAll) "ویڈیوز کی آواز بند" else "ویڈیوز کی آواز بحال")
        }
        "پراجیکٹ محفوظ کریں" -> {
            if (saveProject(ProjectState.name)) toast("محفوظ ہو گیا: ${ProjectState.name}")
            else toast("محفوظ نہیں ہو سکا")
        }
        "آڈیو الگ کریں" -> if (exportState == 0) startExport(true)
        "واٹس ایپ" -> shareTo("com.whatsapp")
        "یوٹیوب" -> shareTo("com.google.android.youtube")
        "ٹک ٹاک" -> shareTo("com.zhiliaoapp.musically")
        "فیس بک" -> shareTo("com.facebook.katana")
        "انسٹاگرام" -> shareTo("com.instagram.android")
        "مزید شیئر" -> shareTo(null)
        else -> toast("${tool.label}: یہ سہولت جلد شامل ہو گی")
    }
}

internal fun EditorCtx.isActive(tool: Tool): Boolean {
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
    return when (canonical) {
        "واٹر مارک" -> watermark
        "خاموش کریں" -> muteAll
        else -> activeTool == canonical
    }
}

internal fun EditorCtx.onVideosPicked(uris: List<Uri>) {
    if (uris.isEmpty()) return
    if (loading) {
        toast("ویڈیوز پہلے سے لوڈ ہو رہی ہیں؛ مکمل ہونے کے بعد دوبارہ کوشش کریں")
        return
    }
    persistUris(context, uris)
    scope.launch {
        loading = true
        try {
            val loaded = withContext(Dispatchers.IO) {
                uris.mapNotNull { loadClip(context, it) }
            }
            if (loaded.isNotEmpty()) {
                clips.addAll(loaded)
                rebuild(playheadMs)
            } else {
                toast("منتخب فائلوں میں قابلِ استعمال ویڈیو نہیں ملی")
            }
            if (loaded.size < uris.size) toast("کچھ ویڈیوز لوڈ نہیں ہو سکیں")
        } catch (e: Exception) {
            toast("ویڈیوز لوڈ نہیں ہو سکیں؛ فائل کی رسائی اور دستیاب میموری چیک کریں")
        } finally {
            loading = false
        }
    }
}

internal fun EditorCtx.onImagePicked(uri: Uri?) {
    if (uri != null) persistUris(context, listOf(uri))
    if (uri != null && selected in clips.indices) {
        if (activeTool == "بیک گراؤنڈ تبدیلی") {
            val selectedClip = clips[selected]
            toast("پس منظر تبدیل کیا جا رہا ہے...")
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    applyImageBackgroundReplacement(context, selectedClip, uri)
                }
                if (result != null) {
                    updateClip(result)
                    toast("پس منظر کی تصویر ویڈیو میں شامل ہو گئی")
                } else {
                    toast("پس منظر تبدیل نہیں ہو سکا؛ سبز پردہ، تصویر اور اسٹوریج چیک کریں")
                }
            }
        } else {
            updateClip(clips[selected].copy(overlayUri = uri))
            activeTool = "تصویر اوورلے"
        }
    }
}

internal fun EditorCtx.onVoiceoverPicked(uri: Uri?) {
    if (uri == null) return
    persistUris(context, listOf(uri))
    voiceoverUri = uri
    voiceoverOffsetMs = 0L
    toast("وائس اوور ٹریک شامل ہو گیا")
}

internal fun EditorCtx.onMusicPicked(uri: Uri?) {
    if (uri == null) return
    persistUris(context, listOf(uri))
    if (activeTool == "ساؤنڈ ایفیکٹس") {
        soundEffectUri = uri
        soundEffectOffsetMs = playheadMs.coerceAtLeast(0L)
        toast("ساؤنڈ ایفیکٹ ٹریک شامل ہو گیا")
    } else {
        musicUri = uri
        musicOffsetMs = 0L
        toast("موسیقی منتخب ہو گئی")
    }
}
