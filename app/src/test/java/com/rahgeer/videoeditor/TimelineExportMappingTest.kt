package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineExportMappingTest {
    private fun segment(durationMs: Long, speed: Float) =
        TimelineSegment(sourceDurationMs = durationMs, speed = speed)

    @Test
    fun mapsPositionAcrossClipsWithDifferentSpeeds() {
        val clips = listOf(segment(10_000L, 2f), segment(8_000L, 0.5f))
        assertEquals(5_000L, mapTimelinePositionToOutputTime(clips, 10_000L))
        assertEquals(9_000L, mapTimelinePositionToOutputTime(clips, 12_000L))
    }

    @Test
    fun clampsNegativeAndPastEndPositions() {
        val clips = listOf(segment(10_000L, 2f))
        assertEquals(0L, mapTimelinePositionToOutputTime(clips, -500L))
        assertEquals(5_000L, mapTimelinePositionToOutputTime(clips, 20_000L))
    }

    @Test
    fun treatsInvalidPlaybackSpeedAsNormalSpeed() {
        val clips = listOf(segment(2_000L, 0f), segment(2_000L, Float.NaN))
        assertEquals(4_000L, mapTimelinePositionToOutputTime(clips, 4_000L))
    }

    @Test
    fun handlesEmptyTimeline() {
        assertEquals(0L, mapTimelinePositionToOutputTime(emptyList<TimelineSegment>(), 500L))
    }
}
