package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineOutputMappingTest {
    @Test
    fun mapsNormalSpeedOneToOne() {
        assertEquals(750L, timelinePositionToOutputTime(750L, listOf(2_000L to 1f)))
    }

    @Test
    fun speedsUpTimelinePositionForFastClips() {
        assertEquals(500L, timelinePositionToOutputTime(1_000L, listOf(2_000L to 2f)))
    }

    @Test
    fun slowsDownTimelinePositionForSlowClips() {
        assertEquals(2_000L, timelinePositionToOutputTime(1_000L, listOf(2_000L to 0.5f)))
    }

    @Test
    fun mapsAcrossClipBoundaryUsingEachClipSpeed() {
        val segments = listOf(1_000L to 2f, 1_000L to 0.5f)

        assertEquals(500L, timelinePositionToOutputTime(1_000L, segments))
        assertEquals(1_500L, timelinePositionToOutputTime(1_500L, segments))
        assertEquals(2_500L, timelinePositionToOutputTime(2_000L, segments))
    }

    @Test
    fun clampsPositionsBeforeAndAfterTimeline() {
        val segments = listOf(1_000L to 1f, 1_000L to 2f)

        assertEquals(0L, timelinePositionToOutputTime(-100L, segments))
        assertEquals(1_500L, timelinePositionToOutputTime(9_000L, segments))
    }

    @Test
    fun treatsInvalidSpeedAsNormalSpeedAndIgnoresNegativeDuration() {
        val segments = listOf(-500L to 2f, 1_000L to 0f)

        assertEquals(1_000L, timelinePositionToOutputTime(1_000L, segments))
    }
}
