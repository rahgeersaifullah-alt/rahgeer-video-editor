package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.util.Locale

private fun chromaShellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

private fun safeChromaColor(value: String, fallback: String): String =
    value.takeIf { Regex("^0x[0-9A-Fa-f]{6}$").matches(it) } ?: fallback

/** Builds a chroma-key composite over a solid background, preserving source audio. */
internal fun chromaKeyCommand(
    inputPath: String,
    outputPath: String,
    width: Int,
    height: Int,
    keyColor: String,
    backgroundColor: String,
    similarity: Float,
    blend: Float = 0.08f,
    startMs: Long = 0L,
    durationMs: Long = 1L
): String {
    val w = (width.coerceIn(2, 4096) / 2) * 2
    val h = (height.coerceIn(2, 4096) / 2) * 2
    val key = safeChromaColor(keyColor, "0x00FF00")
    val background = safeChromaColor(backgroundColor, "0x101020")
    val sim = String.format(Locale.US, "%.3f", similarity.coerceIn(0.08f, 0.55f))
    val mix = String.format(Locale.US, "%.3f", blend.coerceIn(0f, 0.30f))
    val seek = String.format(Locale.US, "%.3f", startMs.coerceAtLeast(0L) / 1000.0)
    val duration = String.format(Locale.US, "%.3f", durationMs.coerceAtLeast(1L) / 1000.0)
    val graph = "color=c=$background:s=${w}x${h}:r=30[bg];" +
        "[0:v]chromakey=$key:$sim:$mix[fg];" +
        "[bg][fg]overlay=shortest=1:format=auto,format=yuv420p[v]"
    return "-y -ss $seek -t $duration -i ${chromaShellQuote(inputPath)} " +
        "-filter_complex ${chromaShellQuote(graph)} -map '[v]' -map '0:a?' " +
        "-c:v mpeg4 -q:v 2 -pix_fmt yuv420p -c:a aac -b:a 160k " +
        "-movflags +faststart ${chromaShellQuote(outputPath)}"
}

/** Replaces the selected clip with a processed copy; the original source is untouched. */
internal fun applyChromaKey(
    context: Context,
    clip: Clip,
    keyColor: String,
    backgroundColor: String,
    similarity: Float
): Clip? {
    val input = File(context.cacheDir, "rahgeer_chroma_source_${System.nanoTime()}.mp4")
    val directory = File(context.filesDir, "chroma").apply { mkdirs() }
    val output = File(directory, "rahgeer_chroma_${System.currentTimeMillis()}.mp4")
    try {
        if (clip.uri.scheme == "file") {
            val source = clip.uri.path?.let(::File) ?: return null
            if (!source.isFile) return null
            source.inputStream().use { from -> input.outputStream().use { to -> from.copyTo(to) } }
        } else {
            context.contentResolver.openInputStream(clip.uri)?.use { from ->
                input.outputStream().use { to -> from.copyTo(to) }
            } ?: return null
        }
        if (!input.isFile || input.length() <= 0L) return null
        val width = clip.width.takeIf { it > 0 } ?: 1280
        val height = clip.height.takeIf { it > 0 } ?: 720
        val startMs = (clip.startFrac.coerceIn(0f, 1f) * clip.durationMs).toLong()
        val durationMs = clip.trimmedMs.coerceAtLeast(1L)
        val session = FFmpegKit.execute(
            chromaKeyCommand(
                input.absolutePath,
                output.absolutePath,
                width,
                height,
                keyColor,
                backgroundColor,
                similarity,
                startMs = startMs,
                durationMs = durationMs
            )
        )
        if (!ReturnCode.isSuccess(session.returnCode) || !output.isFile || output.length() <= 0L) {
            output.delete()
            return null
        }
        return clip.copy(
            uri = Uri.fromFile(output),
            durationMs = durationMs,
            width = width,
            height = height,
            startFrac = 0f,
            endFrac = 1f,
            reversePreviewUri = null
        )
    } catch (_: Exception) {
        output.delete()
        return null
    } finally {
        input.delete()
    }
}
