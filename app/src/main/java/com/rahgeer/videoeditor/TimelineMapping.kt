package com.rahgeer.videoeditor

/** Pure source-timeline to exported-timeline mapping utilities. */
internal data class TimelineSegment(val sourceDurationMs: Long, val speed: Float)

internal fun mapTimelineSegmentsToOutputTime(
    segments: List<TimelineSegment>,
    positionMs: Long
): Long {
    val totalSourceDuration = segments.sumOf { it.sourceDurationMs.coerceAtLeast(0L) }
    var remaining = positionMs.coerceIn(0L, totalSourceDuration)
    var output = 0L
    for (segment in segments) {
        val sourceDuration = segment.sourceDurationMs.coerceAtLeast(0L)
        val speed = segment.speed.takeIf { it.isFinite() && it > 0f } ?: 1f
        val outputDuration = (sourceDuration.toDouble() / speed.toDouble())
            .toLong().coerceAtLeast(0L)
        if (remaining >= sourceDuration) {
            output += outputDuration
            remaining -= sourceDuration
        } else {
            output += (remaining.toDouble() / speed.toDouble()).toLong().coerceAtLeast(0L)
            break
        }
    }
    val totalOutputDuration = segments.sumOf { segment ->
        val duration = segment.sourceDurationMs.coerceAtLeast(0L)
        val speed = segment.speed.takeIf { it.isFinite() && it > 0f } ?: 1f
        (duration.toDouble() / speed.toDouble()).toLong().coerceAtLeast(0L)
    }
    return output.coerceIn(0L, totalOutputDuration)
}

internal fun mapTimelinePositionToOutputTime(clips: List<Clip>, positionMs: Long): Long =
    mapTimelineSegmentsToOutputTime(
        clips.map { TimelineSegment(it.trimmedMs, it.speed) },
        positionMs
    )

