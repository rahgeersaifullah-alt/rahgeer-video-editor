package com.rahgeer.videoeditor

import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

private fun parseSrtTime(value: String): Long? {
    val normalized = value.trim().replace(',', '.')
    val match = Regex("""^(\d{1,2}):(\d{2}):(\d{2})\.(\d{1,3})$""").matchEntire(normalized)
        ?: return null
    val h = match.groupValues[1].toLongOrNull() ?: return null
    val m = match.groupValues[2].toLongOrNull() ?: return null
    val sec = match.groupValues[3].toLongOrNull() ?: return null
    val millis = match.groupValues[4].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
    if (m > 59 || sec > 59) return null
    return try {
        val totalSeconds = Math.addExact(
            Math.addExact(Math.multiplyExact(h, 3600L), Math.multiplyExact(m, 60L)),
            sec
        )
        Math.addExact(Math.multiplyExact(totalSeconds, 1000L), millis)
    } catch (_: ArithmeticException) {
        null
    }
}

internal fun parseSrt(content: String): List<SubtitleCue> {
    val normalized = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val blocks = normalized.trim().split(Regex("\n[ \t]*\n+"))
    return blocks.mapNotNull { block ->
        val lines = block.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val timingIndex = lines.indexOfFirst { it.contains("-->") }
        if (timingIndex < 0) return@mapNotNull null
        val times = lines[timingIndex].split("-->")
        if (times.size != 2) return@mapNotNull null
        val start = parseSrtTime(times[0]) ?: return@mapNotNull null
        val endToken = times[1].trim().split(Regex("\\s+")).firstOrNull() ?: return@mapNotNull null
        val end = parseSrtTime(endToken) ?: return@mapNotNull null
        val text = lines.drop(timingIndex + 1).joinToString("\n").trim()
        if (end <= start || text.isEmpty()) return@mapNotNull null
        SubtitleCue(start, end, text)
    }.sortedBy { it.startMs }
}

internal fun EditorCtx.onSubtitlePicked(uri: Uri?) {
    if (uri == null) return
    val index = selected
    if (index !in clips.indices) {
        toast("پہلے ویڈیو کلپ منتخب کریں")
        return
    }
    val sourceUri = clips[index].uri
    scope.launch {
        val parsed = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { parseSrt(it.readText()) }
                    ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (index !in clips.indices || clips[index].uri != sourceUri) {
            toast("ویڈیو تبدیل ہو گئی؛ سب ٹائٹل دوبارہ درآمد کریں")
            return@launch
        }
        if (parsed.isEmpty()) {
            toast("درست SRT فائل نہیں ملی؛ فائل کا فارمیٹ چیک کریں")
            return@launch
        }
        // Subtitle cues are rendered on the exported timeline, which is shorter/longer
        // than source time when the clip playback speed is not 1x.
        val duration = clips[index].outDur
        val valid = parsed.filter { it.startMs < duration && it.endMs > 0L }
            .map { it.copy(startMs = it.startMs.coerceAtLeast(0L), endMs = it.endMs.coerceAtMost(duration)) }
            .filter { it.endMs > it.startMs }
        if (valid.isEmpty()) {
            toast("سب ٹائٹل کے اوقات منتخب کلپ کی مدت سے باہر ہیں")
            return@launch
        }
        clips[index] = clips[index].copy(subtitles = valid)
        toast("${valid.size} سب ٹائٹلز کلپ میں شامل ہو گئے")
    }
}
internal fun shiftSubtitleCue(cue: SubtitleCue, deltaMs: Long, maxDurationMs: Long): SubtitleCue? {
    val duration = maxDurationMs.coerceAtLeast(0L)
    if (cue.startMs < 0L || cue.endMs <= cue.startMs) return null
    val cueDuration = cue.endMs - cue.startMs
    if (cueDuration > duration) return null

    // Clamp the requested movement before adding it. This avoids Long overflow
    // when a malformed/imported subtitle or an extreme shift value is supplied.
    val latestStart = duration - cueDuration
    val minDelta = -cue.startMs
    val maxDelta = latestStart - cue.startMs
    val safeDelta = deltaMs.coerceIn(minDelta, maxDelta)
    val newStart = cue.startMs + safeDelta
    return cue.copy(startMs = newStart, endMs = newStart + cueDuration)
}
