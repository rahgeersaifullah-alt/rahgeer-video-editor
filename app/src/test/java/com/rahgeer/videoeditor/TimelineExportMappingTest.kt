package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineExportMappingTest {
    private fun segment(durationMs: Long, speed: Float) =
        TimelineSegment(sourceDurationMs = durationMs, speed = speed)

    @Test
    fun mapsPositionAcrossClipsWithDifferentSpeeds() {
        val clips = listOf(segment(10_000L, 2f), segment(8_000L, 0.5f))
        assertEquals(5_000L, mapTimelineSegmentsToOutputTime(clips, 10_000L))
        assertEquals(9_000L, mapTimelineSegmentsToOutputTime(clips, 12_000L))
    }

    @Test
    fun clampsNegativeAndPastEndPositions() {
        val clips = listOf(segment(10_000L, 2f))
        assertEquals(0L, mapTimelineSegmentsToOutputTime(clips, -500L))
        assertEquals(5_000L, mapTimelineSegmentsToOutputTime(clips, 20_000L))
    }

    @Test
    fun treatsInvalidPlaybackSpeedAsNormalSpeed() {
        val clips = listOf(segment(2_000L, 0f), segment(2_000L, Float.NaN))
        assertEquals(4_000L, mapTimelineSegmentsToOutputTime(clips, 4_000L))
    }

    @Test
    fun handlesEmptyTimeline() {
        assertEquals(0L, mapTimelineSegmentsToOutputTime(emptyList<TimelineSegment>(), 500L))
    }

    @Test
    fun handlesNegativeDurationsAndNonFiniteOrNegativeSpeedsSafely() {
        val clips = listOf(
            segment(-500L, 1f),
            segment(1_000L, Float.NEGATIVE_INFINITY),
            segment(1_000L, -2f),
            segment(1_000L, Float.POSITIVE_INFINITY)
        )
        assertEquals(3_000L, mapTimelineSegmentsToOutputTime(clips, 3_000L))
    }

    @Test
    fun mapsExactClipBoundaryToTheNextClipStart() {
        val clips = listOf(segment(2_000L, 2f), segment(4_000L, 1f))
        assertEquals(1_000L, mapTimelineSegmentsToOutputTime(clips, 2_000L))
        assertEquals(1_001L, mapTimelineSegmentsToOutputTime(clips, 2_001L))
    }
}
