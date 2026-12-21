package com.rahgeer.videoeditor

import android.content.Context
import android.net.Uri
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import java.io.File
import java.util.Locale

internal const val MAX_REVERSE_CLIP_MS = 30_000L

internal data class ReverseSegment(val offsetMs: Long, val durationMs: Long)

internal fun reverseSegments(durationMs: Long, chunkMs: Long): List<ReverseSegment> {
    if (durationMs <= 0L || chunkMs <= 0L) return emptyList()
    val result = ArrayList<ReverseSegment>()
    var offset = 0L
    while (offset < durationMs) {
        val length = minOf(chunkMs, durationMs - offset)
        result.add(ReverseSegment(offset, length))
        offset += length
    }
    return result
}

internal fun reverseChunkCommand(
    inputPath: String,
    outputPath: String,
    seekMs: Long,
    durationMs: Long
): String {
    val seek = String.format(Locale.US, "%.3f", seekMs.coerceAtLeast(0L) / 1000.0)
    val duration = String.format(Locale.US, "%.3f", durationMs.coerceAtLeast(1L) / 1000.0)
    return "-y -ss $seek -i ${shellQuote(inputPath)} -t $duration " +
        "-map 0:v:0 -vf \"reverse,setpts=PTS-STARTPTS\" -an " +
        "-c:v mpeg4 -q:v 2 -pix_fmt yuv420p -movflags +faststart ${shellQuote(outputPath)}"
}

internal fun reverseConcatCommand(listPath: String, outputPath: String): String =
    "-y -f concat -safe 0 -i ${shellQuote(listPath)} -map 0:v:0 -an -c copy " +
        "-movflags +faststart ${shellQuote(outputPath)}"

private fun shellQuote(value: String): String =
    "'" + value.replace("'", "'\\''") + "'"

/**
 * Builds a reversed, video-only temporary copy of the selected clip range.
 * Audio from the source clip is intentionally omitted; music and voice-over
 * tracks remain independent and are mixed by the normal export pipeline.
 */
internal fun reverseClipForExport(context: Context, clip: Clip): Clip? {
    val durationMs = clip.trimmedMs
    if (durationMs <= 0L || durationMs > MAX_REVERSE_CLIP_MS) return null

    val cache = File(context.cacheDir, "rahgeer_reverse").apply { mkdirs() }
    val key = (clip.uri.toString() + "|" + clip.startFrac + "|" + clip.endFrac).hashCode().toUInt().toString(16)
    val output = File(cache, "reverse_$key.mp4")
    if (!output.isFile || output.length() <= 0L) {
        val input = if (clip.uri.scheme == "file") {
            clip.uri.path?.let(::File)
        } else {
            null
        } ?: File(cache, "source_$key.tmp").also { target ->
            val stream = context.contentResolver.openInputStream(clip.uri) ?: return null
            stream.use { source -> target.outputStream().use { sink -> source.copyTo(sink) } }
        }
        if (!input.isFile || input.length() <= 0L) return null

        val chunkMs = if (clip.width.toLong() * clip.height.toLong() >= 7_000_000L) 1_000L else 2_000L
        val segments = reverseSegments(durationMs, chunkMs)
        val reversedChunks = ArrayList<File>()
        try {
            segments.forEachIndexed { index, segment ->
                val chunk = File(cache, "chunk_${key}_$index.mp4")
                chunk.delete()
                val seekMs = (clip.startFrac * clip.durationMs).toLong() + segment.offsetMs
                val session = FFmpegKit.execute(
                    reverseChunkCommand(input.absolutePath, chunk.absolutePath, seekMs, segment.durationMs)
                )
                if (!ReturnCode.isSuccess(session.returnCode) || !chunk.isFile || chunk.length() <= 0L) {
                    chunk.delete()
                    return null
                }
                reversedChunks.add(chunk)
            }
            val list = File(cache, "concat_$key.txt")
            list.writeText(reversedChunks.asReversed().joinToString("\n") { file ->
                "file '${file.absolutePath.replace("'", "'\\''")}'"
            })
            val session = FFmpegKit.execute(reverseConcatCommand(list.absolutePath, output.absolutePath))
            if (!ReturnCode.isSuccess(session.returnCode) || !output.isFile || output.length() <= 0L) {
                output.delete()
                return null
            }
        } finally {
            reversedChunks.forEach { it.delete() }
            File(cache, "concat_$key.txt").delete()
            if (input.name.startsWith("source_")) input.delete()
        }
    }

    val trimmed = durationMs.coerceAtLeast(1L)
    val reverseSubtitles = clip.subtitles.map { cue ->
        SubtitleCue(
            startMs = (trimmed - cue.endMs).coerceAtLeast(0L),
            endMs = (trimmed - cue.startMs).coerceAtMost(trimmed),
            text = cue.text
        )
    }.filter { it.endMs > it.startMs }.sortedBy { it.startMs }

    return clip.copy(
        uri = Uri.fromFile(output),
        reversePreviewUri = Uri.fromFile(output),
        durationMs = trimmed,
        startFrac = 0f,
        endFrac = 1f,
        reverse = true,
        fadeInIdx = clip.fadeOutIdx,
        fadeOutIdx = clip.fadeInIdx,
        keyframeStartScale = clip.keyframeEndScale,
        keyframeEndScale = clip.keyframeStartScale,
        keyframeStartX = clip.keyframeEndX,
        keyframeEndX = clip.keyframeStartX,
        freezeFrameAtMs = (trimmed - clip.freezeFrameAtMs).coerceIn(0L, trimmed - 1L),
        subtitles = reverseSubtitles
    )
}
