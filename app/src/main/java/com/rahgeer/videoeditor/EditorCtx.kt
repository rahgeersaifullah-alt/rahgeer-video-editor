@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, UnstableApi::class)
package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import android.media.MediaRecorder
import java.io.File
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class EditorCtx(val context: Context, val scope: CoroutineScope) {
    var density: Float = 1f

    val clips = mutableStateListOf<Clip>()
    private val reversePreviewRequests = mutableSetOf<String>()
    var selected by mutableIntStateOf(-1)
    var loading by mutableStateOf(false)
    var isPlaying by mutableStateOf(false)
    var playheadMs by mutableLongStateOf(0L)
    var dpPerSec by mutableFloatStateOf(60f)
    var lastProgrammatic by mutableIntStateOf(0)
    val scrollState = ScrollState(0)

    // Interface-only preference: stored separately from project JSON and feature state.
    var interfaceCompact by mutableStateOf(
        context.getSharedPreferences("rahgeer_interface", Context.MODE_PRIVATE)
            .getBoolean("compact_layout", false)
    )
    fun updateInterfaceCompact(enabled: Boolean) {
        interfaceCompact = enabled
        context.getSharedPreferences("rahgeer_interface", Context.MODE_PRIVATE)
            .edit().putBoolean("compact_layout", enabled).apply()
    }

    var activeTool by mutableStateOf("")
    var resolution by mutableStateOf("1080p")
    var fps by mutableStateOf("30")
    var quality by mutableStateOf("اعلیٰ")
    var aspectIdx by mutableIntStateOf(0)
    var transitionIdx by mutableIntStateOf(0)
    var muteAll by mutableStateOf(false)
    var watermark by mutableStateOf(false)
    var musicUri by mutableStateOf<Uri?>(null)
    var musicVolume by mutableFloatStateOf(0.8f)
    var musicOffsetMs by mutableLongStateOf(0L)
    var musicFadeInMs by mutableIntStateOf(0)
    var musicFadeOutMs by mutableIntStateOf(0)
    var voiceoverUri by mutableStateOf<Uri?>(null)
    var voiceoverVolume by mutableFloatStateOf(1f)
    var voiceoverOffsetMs by mutableLongStateOf(0L)
    var voiceoverFadeInMs by mutableIntStateOf(0)
    var voiceoverFadeOutMs by mutableIntStateOf(0)
    var soundEffectUri by mutableStateOf<Uri?>(null)
    var soundEffectVolume by mutableFloatStateOf(1f)
    var soundEffectOffsetMs by mutableLongStateOf(0L)
    var soundEffectFadeInMs by mutableIntStateOf(0)
    var soundEffectFadeOutMs by mutableIntStateOf(0)
    var lastExportUri by mutableStateOf<Uri?>(null)
    var lastExportIsAudio by mutableStateOf(false)

    var exportState by mutableIntStateOf(0)
    var exportProgress by mutableFloatStateOf(0f)
    var exportMessage by mutableStateOf("")
    var transformer by mutableStateOf<Transformer?>(null)
    var exportFile by mutableStateOf<File?>(null)
    var exportCancelled by mutableStateOf(false)

    var fontsVersion by mutableIntStateOf(0)
    var fontMsg by mutableStateOf("")
    var downloadingFonts by mutableStateOf(false)

    var drawing by mutableStateOf(false)
    val strokes = mutableStateListOf<DrawStroke>()
    var strokePoints by mutableStateOf<List<Offset>>(emptyList())
    var drawColorIdx by mutableIntStateOf(2)
    var drawWidthIdx by mutableIntStateOf(1)
    var boxSize by mutableStateOf(IntSize.Zero)

    val undoStack = mutableStateListOf<List<Clip>>()
    val redoStack = mutableStateListOf<List<Clip>>()
    var lastSnapshot by mutableStateOf<List<Clip>>(emptyList())
    var restoring by mutableStateOf(false)

    lateinit var picker: ActivityResultLauncher<PickVisualMediaRequest>
    lateinit var imagePicker: ActivityResultLauncher<PickVisualMediaRequest>
    lateinit var videoOverlayPicker: ActivityResultLauncher<String>
    lateinit var musicPicker: ActivityResultLauncher<Array<String>>
    lateinit var voiceoverPicker: ActivityResultLauncher<Array<String>>
    lateinit var subtitlePicker: ActivityResultLauncher<String>
    lateinit var recordAudioPermission: ActivityResultLauncher<String>
    var isRecordingVoiceover by mutableStateOf(false)
    private var voiceRecorder: MediaRecorder? = null
    private var voiceRecordingFile: File? = null

    val exoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()

    fun startVoiceoverRecording() {
        if (isRecordingVoiceover) return
        try {
            val voiceDir = File(context.filesDir, "voiceovers").apply { mkdirs() }
            val file = File(voiceDir, "rahgeer_voice_${System.currentTimeMillis()}.m4a")
            val recorder = MediaRecorder()
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            recorder.setAudioEncodingBitRate(128000)
            recorder.setAudioSamplingRate(44100)
            recorder.setOutputFile(file.absolutePath)
            recorder.prepare()
            recorder.start()
            voiceRecorder = recorder
            voiceRecordingFile = file
            isRecordingVoiceover = true
            toast("وائس اوور ریکارڈنگ شروع ہو گئی")
        } catch (e: Exception) {
            try { voiceRecorder?.release() } catch (_: Exception) {}
            voiceRecorder = null
            isRecordingVoiceover = false
            toast("ریکارڈنگ شروع نہیں ہو سکی، مائیک کی اجازت چیک کریں")
        }
    }

    fun stopVoiceoverRecording() {
        val recorder = voiceRecorder ?: return
        try {
            recorder.stop()
            val file = voiceRecordingFile
            if (file != null && file.exists() && file.length() > 1024L) {
                voiceoverUri = Uri.fromFile(file)
                toast("وائس اوور ریکارڈ ہو کر ٹریک میں شامل ہو گیا")
            } else {
                toast("ریکارڈنگ بہت مختصر تھی")
                file?.delete()
            }
        } catch (e: Exception) {
            voiceRecordingFile?.delete()
            toast("ریکارڈنگ محفوظ نہیں ہو سکی")
        } finally {
            try { recorder.reset() } catch (_: Exception) {}
            recorder.release()
            voiceRecorder = null
            voiceRecordingFile = null
            isRecordingVoiceover = false
        }
    }

    fun releaseVoiceRecorder() {
        if (isRecordingVoiceover) {
            try { voiceRecorder?.stop() } catch (_: Exception) {}
            try { voiceRecorder?.release() } catch (_: Exception) {}
            voiceRecordingFile?.delete()
            voiceRecorder = null
            voiceRecordingFile = null
            isRecordingVoiceover = false
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    fun pxPerMs(): Float = dpPerSec * density / 1000f

    fun startOf(index: Int): Long {
        var acc = 0L
        for (i in 0 until minOf(index, clips.size)) acc += clips[i].trimmedMs
        return acc
    }

    fun totalTrimmed(): Long {
        var acc = 0L
        for (c in clips) acc += c.trimmedMs
        return acc
    }

    // Convert the editor's source-time timeline position to the exported
    // timeline, accounting for each clip's playback speed.
    fun outputTimeAtTimelinePosition(positionMs: Long): Long =
        mapTimelinePositionToOutputTime(clips, positionMs)

    fun locate(g: Long): Pair<Int, Long> {
        var acc = 0L
        for (i in clips.indices) {
            val d = clips[i].trimmedMs
            if (g < acc + d || i == clips.lastIndex) {
                return Pair(i, (g - acc).coerceIn(0L, d))
            }
            acc += d
        }
        return Pair(0, 0L)
    }

    fun applyPreview(c: Clip?) {
        try {
            val effects = mutableListOf<Effect>()
            if (c != null) {
                effects.addAll(geometryEffects(c))
                if (c.motionIdx != 0) effects.add(motionEffect(c.motionIdx, c.trimmedMs))
                if (c.keyframeEnabled) effects.add(keyframeEffect(c))
                effects.addAll(colorEffects(c))
                effects.addAll(overlayEffects(context, c, watermark))
                effects.addAll(freezeFrameEffects(context, c))

                val transition = transitionEnvelope(
                    transitionIdx = transitionIdx,
                    fadeInMs = fadeMs[c.fadeInIdx],
                    fadeOutMs = fadeMs[c.fadeOutIdx],
                    fadeWhite = c.fadeWhite,
                    opacity = c.opacity
                )
                if (transition.fadeInMs > 0 || transition.fadeOutMs > 0 || transition.opacity < 1f) {
                    effects.add(
                        fadeMatrixEffect(
                            transition.fadeInMs,
                            transition.fadeOutMs,
                            transition.white,
                            transition.opacity,
                            c.trimmedMs
                        )
                    )
                }
            }
            exoPlayer.setVideoEffects(effects)
            exoPlayer.volume = if (muteAll) 0f else (c?.volume ?: 1f).coerceIn(0f, 1f)
        } catch (e: Exception) {
            // اگر پریویو کا کوئی اثر دستیاب نہ ہو تو ایڈیٹنگ اور ایکسپورٹ جاری رہیں۔
        }
    }

    fun syncScroll() {
        scope.launch {
            withFrameNanos { }
            val px = (playheadMs * pxPerMs()).toInt()
            lastProgrammatic = px
            scrollState.scrollTo(px)
        }
    }

    fun seekGlobal(g: Long) {
        if (clips.isEmpty()) return
        val gg = g.coerceIn(0L, totalTrimmed())
        val (i, local) = locate(gg)
        exoPlayer.seekTo(i, local)
        playheadMs = gg
        if (i != selected) {
            selected = i
            applyPreview(clips[i])
            exoPlayer.setPlaybackSpeed(clips[i].speed)
            prepareReversePreview(i)
        }
    }

    fun rebuild(globalMs: Long) {
        if (clips.isEmpty()) {
            exoPlayer.clearMediaItems()
            selected = -1
            playheadMs = 0L
            syncScroll()
            return
        }
        val g = globalMs.coerceIn(0L, totalTrimmed())
        val (i, local) = locate(g)
        exoPlayer.setMediaItems(clips.map { mediaItemFor(it) }, i, local)
        exoPlayer.prepare()
        selected = i
        applyPreview(clips[i])
        exoPlayer.setPlaybackSpeed(clips[i].speed)
        playheadMs = g
        prepareReversePreview(i)
        syncScroll()
    }

    fun setReverseSelected(enabled: Boolean) {
        val index = selected
        val current = clips.getOrNull(index)
        if (current == null) {
            toast("پہلے ویڈیو چنیں")
            return
        }
        if (enabled && current.trimmedMs > MAX_REVERSE_CLIP_MS) {
            toast("ریورس کے لیے پہلے کلپ کو 30 سیکنڈ یا اس سے کم کاٹیں")
            return
        }
        clips[index] = current.copy(reverse = enabled, reversePreviewUri = null)
        rebuild(playheadMs)
        toast(if (enabled) "ریورس پریویو تیار ہو رہا ہے" else "ریورس بند کر دیا گیا")
    }

    fun prepareReversePreview(index: Int) {
        val source = clips.getOrNull(index) ?: return
        if (!source.reverse || source.reversePreviewUri != null || exportState != 0) return
        if (source.trimmedMs > MAX_REVERSE_CLIP_MS) return
        val requestKey = "${source.uri}|${source.startFrac}|${source.endFrac}"
        if (!reversePreviewRequests.add(requestKey)) return
        scope.launch {
            val reversed = withContext(Dispatchers.IO) {
                reverseClipForExport(context, source)
            }
            reversePreviewRequests.remove(requestKey)
            val current = clips.getOrNull(index)
            if (current == null || current.uri != source.uri || !current.reverse) return@launch
            if (reversed == null) {
                toast("ریورس پریویو تیار نہیں ہو سکا؛ اصل ویڈیو اور اسٹوریج چیک کریں")
                return@launch
            }
            clips[index] = current.copy(reversePreviewUri = reversed.reversePreviewUri ?: reversed.uri)
            if (selected == index) rebuild(playheadMs)
        }
    }

    fun updateClip(c: Clip) {
        if (selected in clips.indices) {
            clips[selected] = c
            applyPreview(c)
        }
    }

    fun undo() {
        if (undoStack.isEmpty()) {
            toast("واپس کرنے کے لیے کچھ نہیں")
            return
        }
        val prev = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(lastSnapshot)
        restoring = true
        lastSnapshot = prev
        clips.clear()
        clips.addAll(prev)
        rebuild(playheadMs)
    }

    fun redo() {
        if (redoStack.isEmpty()) {
            toast("آگے کرنے کے لیے کچھ نہیں")
            return
        }
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(lastSnapshot)
        restoring = true
        lastSnapshot = next
        clips.clear()
        clips.addAll(next)
        rebuild(playheadMs)
    }

    fun pickVideos() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
    }
}
