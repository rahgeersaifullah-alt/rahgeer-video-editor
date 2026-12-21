package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File

/**
 * Applies FFmpeg's motion-vector deshake filter to the selected trimmed clip.
 * The stabilized media is kept in app-private persistent storage so project
 * references remain valid after the cache is cleared or the app is restarted.
 */
internal fun stabilizeClip(context: Context, clip: Clip): Clip? {
    val input = File(context.cacheDir, "rahgeer_stabilize_source_${System.nanoTime()}.mp4")
    val directory = File(context.filesDir, "stabilized").apply { mkdirs() }
    val output = File(directory, "rahgeer_stabilized_${System.currentTimeMillis()}.mp4")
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
        val startMs = (clip.startFrac.coerceIn(0f, 1f) * clip.durationMs).toLong()
        val durationMs = clip.trimmedMs.coerceAtLeast(1L)
        val start = "%.3f".format(java.util.Locale.US, startMs / 1000.0)
        val duration = "%.3f".format(java.util.Locale.US, durationMs / 1000.0)
        val command = "-y -ss $start -t $duration -i '${input.absolutePath}' " +
            "-map 0:v:0 -map 0:a? -vf 'deshake=rx=32:ry=32:edge=mirror' " +
            "-c:v mpeg4 -q:v 2 -pix_fmt yuv420p -c:a aac -b:a 160k " +
            "-movflags +faststart '${output.absolutePath}'"
        val session = FFmpegKit.execute(command)
        if (!ReturnCode.isSuccess(session.returnCode) || !output.isFile || output.length() <= 0L) {
            output.delete()
            return null
        }
        return clip.copy(
            uri = Uri.fromFile(output),
            durationMs = durationMs,
            startFrac = 0f,
            endFrac = 1f,
            reverse = false,
            reversePreviewUri = null
        )
    } catch (_: Exception) {
        output.delete()
        return null
    } finally {
        input.delete()
    }
}
