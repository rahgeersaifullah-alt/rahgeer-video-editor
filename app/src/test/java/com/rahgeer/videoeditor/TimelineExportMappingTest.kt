package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineExportMappingTest {
    private fun clip(durationMs: Long, speed: Float): Clip = Clip(
        uri = android.net.Uri.parse("content://test/video"),
        durationMs = durationMs,
        width = 1920,
        height = 1080,
        thumbs = emptyList(),
        speed = speed
    )

    @Test
    fun mapsPositionAcrossClipsWithDifferentSpeeds() {
        val clips = listOf(clip(10_000L, 2f), clip(8_000L, 0.5f))
        assertEquals(5_000L, mapTimelinePositionToOutputTime(clips, 10_000L))
        assertEquals(9_000L, mapTimelinePositionToOutputTime(clips, 12_000L))
    }

    @Test
    fun clampsNegativeAndPastEndPositions() {
        val clips = listOf(clip(10_000L, 2f))
        assertEquals(0L, mapTimelinePositionToOutputTime(clips, -500L))
        assertEquals(5_000L, mapTimelinePositionToOutputTime(clips, 20_000L))
    }

    @Test
    fun treatsInvalidPlaybackSpeedAsNormalSpeed() {
        val clips = listOf(clip(2_000L, 0f), clip(2_000L, Float.NaN))
        assertEquals(4_000L, mapTimelinePositionToOutputTime(clips, 4_000L))
    }

    @Test
    fun handlesEmptyTimeline() {
        assertEquals(0L, mapTimelinePositionToOutputTime(emptyList(), 500L))
    }
}
