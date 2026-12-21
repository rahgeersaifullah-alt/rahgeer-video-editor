package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun videoLayoutQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

internal fun videoLayoutCommand(
    basePath: String,
    overlayPath: String,
    outputPath: String,
    width: Int,
    height: Int,
    durationMs: Long,
    mode: String
): String {
    val w = (width.coerceIn(320, 3840) / 2) * 2
    val h = (height.coerceIn(240, 2160) / 2) * 2
    val duration = String.format(java.util.Locale.US, "%.3f", durationMs.coerceAtLeast(1L) / 1000.0)
    val graph = if (mode == "اسپلٹ اسکرین") {
        val half = (w / 2 / 2) * 2
        "[0:v]scale=$half:$h:force_original_aspect_ratio=increase,crop=$half:$h,setsar=1[left];" +
            "[1:v]scale=$half:$h:force_original_aspect_ratio=increase,crop=$half:$h,setsar=1[right];" +
            "[left][right]hstack=inputs=2,format=yuv420p[v]"
    } else {
        val pipW = (w * 0.32f).toInt().coerceAtLeast(160)
        "[1:v]scale=$pipW:-2:force_original_aspect_ratio=decrease,setsar=1[pip];" +
            "[0:v][pip]overlay=W-w-32:H-h-32:shortest=1,format=yuv420p[v]"
    }
    return "-y -i ${videoLayoutQuote(basePath)} -stream_loop -1 -i ${videoLayoutQuote(overlayPath)} " +
        "-filter_complex ${videoLayoutQuote(graph)} -map '[v]' -map '0:a?' " +
        "-t $duration -c:v mpeg4 -q:v 2 -pix_fmt yuv420p -c:a aac -b:a 160k " +
        "-movflags +faststart ${videoLayoutQuote(outputPath)}"
}

internal fun applyVideoLayout(
    context: Context,
    clip: Clip,
    overlayUri: Uri,
    mode: String
): Clip? {
    val base = File(context.cacheDir, "rahgeer_layout_base_${System.nanoTime()}.mp4")
    val overlay = File(context.cacheDir, "rahgeer_layout_overlay_${System.nanoTime()}.mp4")
    val dir = File(context.filesDir, "video_layouts").apply { mkdirs() }
    val output = File(dir, "rahgeer_${if (mode == "اسپلٹ اسکرین") "split" else "pip"}_${System.currentTimeMillis()}.mp4")
    fun copy(uri: Uri, target: File): Boolean {
        if (uri.scheme == "file") {
            val f = uri.path?.let(::File) ?: return false
            if (!f.isFile) return false
            f.inputStream().use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { input.copyTo(it) }
            } ?: return false
        }
        return target.isFile && target.length() > 0L
    }
    try {
        if (!copy(clip.uri, base) || !copy(overlayUri, overlay)) return null
        val duration = clip.trimmedMs.coerceAtLeast(1L)
        val startMs = (clip.startFrac.coerceIn(0f, 1f) * clip.durationMs).toLong()
        val trimmedBase = File(context.cacheDir, "rahgeer_layout_trim_${System.nanoTime()}.mp4")
        try {
            val trimCommand = "-y -ss ${String.format(java.util.Locale.US, "%.3f", startMs / 1000.0)} " +
                "-i ${videoLayoutQuote(base.absolutePath)} -t ${String.format(java.util.Locale.US, "%.3f", duration / 1000.0)} " +
                "-c copy ${videoLayoutQuote(trimmedBase.absolutePath)}"
            val trimSession = FFmpegKit.execute(trimCommand)
            if (!ReturnCode.isSuccess(trimSession.returnCode) || !trimmedBase.isFile || trimmedBase.length() == 0L) return null
            val session = FFmpegKit.execute(
                videoLayoutCommand(
                    trimmedBase.absolutePath,
                    overlay.absolutePath,
                    output.absolutePath,
                    clip.width.takeIf { it > 0 } ?: 1280,
                    clip.height.takeIf { it > 0 } ?: 720,
                    duration,
                    mode
                )
            )
            if (!ReturnCode.isSuccess(session.returnCode) || !output.isFile || output.length() == 0L) {
                output.delete()
                return null
            }
            return clip.copy(
                uri = Uri.fromFile(output),
                durationMs = duration,
                startFrac = 0f,
                endFrac = 1f,
                reversePreviewUri = null
            )
        } finally {
            trimmedBase.delete()
        }
    } catch (_: Exception) {
        output.delete()
        return null
    } finally {
        base.delete()
        overlay.delete()
    }
}

internal fun EditorCtx.onVideoOverlayPicked(uri: Uri?) {
    if (uri == null) return
    if (selected !in clips.indices) {
        toast("پہلے مرکزی ویڈیو منتخب کریں")
        return
    }
    persistUris(context, listOf(uri))
    val clip = clips[selected]
    val mode = activeTool
    if (mode != "اسپلٹ اسکرین" && mode != "پکچر اِن پکچر") return
    loading = true
    toast(if (mode == "اسپلٹ اسکرین") "اسپلٹ اسکرین ویڈیو تیار ہو رہی ہے..." else "PIP ویڈیو تیار ہو رہی ہے...")
    scope.launch {
        val result = withContext(Dispatchers.IO) {
            applyVideoLayout(context, clip, uri, mode)
        }
        loading = false
        if (result != null) {
            updateClip(result)
            toast(if (mode == "اسپلٹ اسکرین") "اسپلٹ اسکرین کلپ تیار ہے" else "Picture-in-Picture کلپ تیار ہے")
        } else {
            toast("ویڈیو ترتیب نہیں بن سکی؛ دونوں ویڈیوز اور اسٹوریج چیک کریں")
        }
    }
}
