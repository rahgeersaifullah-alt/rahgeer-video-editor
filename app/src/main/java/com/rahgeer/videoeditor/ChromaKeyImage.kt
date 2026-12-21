package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.util.Locale

private fun backgroundShellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

/** Composites a keyed foreground over a still image, keeping the original audio. */
internal fun chromaKeyImageCommand(
    videoPath: String,
    imagePath: String,
    outputPath: String,
    width: Int,
    height: Int,
    keyColor: String = "0x00FF00",
    similarity: Float = 0.25f,
    startMs: Long = 0L,
    durationMs: Long = 1L
): String {
    val w = (width.coerceIn(2, 4096) / 2) * 2
    val h = (height.coerceIn(2, 4096) / 2) * 2
    val key = keyColor.takeIf { Regex("^0x[0-9A-Fa-f]{6}$").matches(it) } ?: "0x00FF00"
    val sim = String.format(Locale.US, "%.3f", similarity.coerceIn(0.08f, 0.55f))
    val seek = String.format(Locale.US, "%.3f", startMs.coerceAtLeast(0L) / 1000.0)
    val duration = String.format(Locale.US, "%.3f", durationMs.coerceAtLeast(1L) / 1000.0)
    val graph = "[1:v]scale=$w:$h:force_original_aspect_ratio=increase,crop=$w:$h[bg];" +
        "[0:v]chromakey=$key:$sim:0.080[fg];" +
        "[bg][fg]overlay=shortest=1:format=auto,format=yuv420p[v]"
    return "-y -ss $seek -i ${backgroundShellQuote(videoPath)} " +
        "-loop 1 -i ${backgroundShellQuote(imagePath)} " +
        "-filter_complex ${backgroundShellQuote(graph)} -map '[v]' -map '0:a?' " +
        "-t $duration -c:v mpeg4 -q:v 2 -pix_fmt yuv420p -c:a aac -b:a 160k " +
        "-movflags +faststart ${backgroundShellQuote(outputPath)}"
}

internal fun applyImageBackgroundReplacement(context: Context, clip: Clip, imageUri: Uri): Clip? {
    val video = File(context.cacheDir, "rahgeer_bg_video_${System.nanoTime()}.mp4")
    val image = File(context.cacheDir, "rahgeer_bg_image_${System.nanoTime()}.img")
    val directory = File(context.filesDir, "backgrounds").apply { mkdirs() }
    val output = File(directory, "rahgeer_bg_replace_${System.currentTimeMillis()}.mp4")
    try {
        fun copyUri(uri: Uri, target: File): Boolean {
            if (uri.scheme == "file") {
                val source = uri.path?.let(::File) ?: return false
                if (!source.isFile) return false
                source.inputStream().use { from -> target.outputStream().use { to -> from.copyTo(to) } }
            } else {
                context.contentResolver.openInputStream(uri)?.use { from ->
                    target.outputStream().use { to -> from.copyTo(to) }
                } ?: return false
            }
            return target.isFile && target.length() > 0L
        }
        if (!copyUri(clip.uri, video) || !copyUri(imageUri, image)) return null
        val width = clip.width.takeIf { it > 0 } ?: 1280
        val height = clip.height.takeIf { it > 0 } ?: 720
        val startMs = (clip.startFrac.coerceIn(0f, 1f) * clip.durationMs).toLong()
        val durationMs = clip.trimmedMs.coerceAtLeast(1L)
        val session = FFmpegKit.execute(
            chromaKeyImageCommand(
                video.absolutePath,
                image.absolutePath,
                output.absolutePath,
                width,
                height,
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
            startFrac = 0f,
            endFrac = 1f,
            reversePreviewUri = null
        )
    } catch (_: Exception) {
        output.delete()
        return null
    } finally {
        video.delete()
        image.delete()
    }
}
