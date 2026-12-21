package com.rahgeer.videoeditor

import kotlin.math.roundToLong

/** Result of splitting one edited clip into two adjacent clips. */
internal data class ClipSplitResult(val first: Clip, val second: Clip)

/** Returns the source fractions for a safe split, or null for an invalid cut. */
internal fun splitClipFractions(
    durationMs: Long,
    startFrac: Float,
    endFrac: Float,
    localPositionMs: Long,
    minimumSideMs: Long = 200L
): Pair<Float, Float>? {
    if (durationMs <= 0L || !startFrac.isFinite() || !endFrac.isFinite()) return null
    if (startFrac < 0f || endFrac > 1f || endFrac <= startFrac) return null
    val trimmedDuration = ((endFrac.toDouble() - startFrac.toDouble()) * durationMs.toDouble()).roundToLong()
    val minSide = minimumSideMs.coerceAtLeast(1L)
    if (trimmedDuration < minSide * 2L) return null
    if (localPositionMs < minSide || localPositionMs > trimmedDuration - minSide) return null
    val splitFraction = (startFrac.toDouble() + localPositionMs.toDouble() / durationMs.toDouble()).toFloat()
    if (!splitFraction.isFinite() || splitFraction <= startFrac || splitFraction >= endFrac) return null
    return startFrac to splitFraction
}

/** Splits a trimmed clip at a source-timeline position without losing its edit settings. */
internal fun splitClipAtLocalPosition(clip: Clip, localPositionMs: Long, minimumSideMs: Long = 200L): ClipSplitResult? {
    val fractions = splitClipFractions(clip.durationMs, clip.startFrac, clip.endFrac, localPositionMs, minimumSideMs) ?: return null
    return ClipSplitResult(
        first = clip.copy(endFrac = fractions.second),
        second = clip.copy(startFrac = fractions.second)
    )
}

