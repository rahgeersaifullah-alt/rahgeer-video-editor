package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class FreezeFrameMappingTest {
    @Test
    fun mapsPlayheadToSourceTimeInsideTrimmedRange() {
        assertEquals(3_500L, freezeFrameSourceTime(0.2f, 0.8f, 10_000L, 1_500L))
    }

    @Test
    fun clampsPlayheadBeforeTrimStartAndAfterTrimEnd() {
        assertEquals(2_000L, freezeFrameSourceTime(0.2f, 0.8f, 10_000L, -500L))
        assertEquals(7_999L, freezeFrameSourceTime(0.2f, 0.8f, 10_000L, 9_000L))
    }

    @Test
    fun limitsFreezeDurationToRemainingClipTime() {
        assertEquals(1_000L, freezeFrameDurationWithinClip(5_000L, 4_000L, 2_000L))
        assertEquals(500L, freezeFrameDurationWithinClip(5_000L, 4_500L, 2_000L))
    }

    @Test
    fun neverReturnsZeroDurationForInvalidInputs() {
        assertEquals(1L, freezeFrameDurationWithinClip(0L, 0L, 0L))
        assertEquals(1L, freezeFrameDurationWithinClip(5_000L, 8_000L, 0L))
    }
}
