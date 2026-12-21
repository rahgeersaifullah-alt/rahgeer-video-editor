package com.rahgeer.videoeditor

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.util.Locale

/** Creates a looping GIF from the selected clip's trimmed source range. */
internal fun gifExportCommand(inputPath: String, outputPath: String, clip: Clip): String {
    val startMs = (clip.startFrac.coerceIn(0f, 1f) * clip.durationMs).toLong()
    val durationMs = clip.trimmedMs.coerceAtLeast(1L)
    val seek = String.format(Locale.US, "%.3f", startMs / 1000.0)
    val duration = String.format(Locale.US, "%.3f", durationMs / 1000.0)
    val speed = clip.speed.takeIf { it.isFinite() && it > 0f } ?: 1f
    val speedText = String.format(Locale.US, "%.3f", speed)
    val speedFilter = if (speed == 1f) "" else "setpts=PTS/$speedText,"
    val reverseFilter = if (clip.reverse) "reverse," else ""
    val filter = speedFilter + reverseFilter +
        "fps=12,scale=480:-1:flags=lanczos,split[s0][s1];" +
        "[s0]palettegen=stats_mode=diff[p];[s1][p]paletteuse=dither=bayer"
    return "-y -ss $seek -t $duration -i ${shellQuote(inputPath)} " +
        "-filter_complex ${shellQuote(filter)} -an -loop 0 ${shellQuote(outputPath)}"
}

private fun shellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

/** Returns the published GIF URI, or null when conversion/publication fails. */
internal fun exportClipAsGif(context: Context, clip: Clip): Uri? {
    val input = File(context.cacheDir, "rahgeer_gif_source_${System.nanoTime()}.mp4")
    val output = File(context.cacheDir, "rahgeer_gif_${System.nanoTime()}.gif")
    try {
        val source = clip.uri
        if (source.scheme == "file") {
            val sourceFile = source.path?.let(::File) ?: return null
            if (!sourceFile.isFile) return null
            sourceFile.inputStream().use { from -> input.outputStream().use { to -> from.copyTo(to) } }
        } else {
            context.contentResolver.openInputStream(source)?.use { from ->
                input.outputStream().use { to -> from.copyTo(to) }
            } ?: return null
        }
        if (!input.isFile || input.length() <= 0L) return null
        val session = FFmpegKit.execute(gifExportCommand(input.absolutePath, output.absolutePath, clip))
        if (!ReturnCode.isSuccess(session.returnCode) || !output.isFile || output.length() <= 0L) return null

        if (Build.VERSION.SDK_INT >= 29) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "Rahgeer_GIF_${System.currentTimeMillis()}.gif")
                put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/RAHGEER")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    output.inputStream().use { it.copyTo(out) }
                } ?: throw java.io.IOException("GIF محفوظ نہیں ہو سکی")
                val ready = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                context.contentResolver.update(uri, ready, null, null)
                return uri
            } catch (e: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw e
            }
        }

        val base = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        val directory = File(base, "RAHGEER")
        if (!directory.exists() && !directory.mkdirs()) return null
        val destination = File(directory, "Rahgeer_GIF_${System.currentTimeMillis()}.gif")
        output.inputStream().use { from -> destination.outputStream().use { to -> from.copyTo(to) } }
        return Uri.fromFile(destination)
    } catch (_: Exception) {
        return null
    } finally {
        input.delete()
        output.delete()
    }
}
