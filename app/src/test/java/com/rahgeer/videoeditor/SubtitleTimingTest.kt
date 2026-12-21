package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleTimingTest {
    private val cue = SubtitleCue(startMs = 1_000L, endMs = 3_000L, text = "Test")

    @Test
    fun shiftsCueForwardWithoutChangingDurationOrText() {
        val shifted = shiftSubtitleCue(cue, 500L, 10_000L)
        assertEquals(1_500L, shifted?.startMs)
        assertEquals(3_500L, shifted?.endMs)
        assertEquals("Test", shifted?.text)
    }

    @Test
    fun clampsCueAtTimelineStart() {
        val shifted = shiftSubtitleCue(cue, -5_000L, 10_000L)
        assertEquals(0L, shifted?.startMs)
        assertEquals(2_000L, shifted?.endMs)
    }

    @Test
    fun clampsCueAtTimelineEnd() {
        val shifted = shiftSubtitleCue(cue, 9_000L, 5_000L)
        assertEquals(3_000L, shifted?.startMs)
        assertEquals(5_000L, shifted?.endMs)
    }

    @Test
    fun rejectsCueLongerThanTimeline() {
        assertNull(shiftSubtitleCue(cue, 0L, 1_000L))
    }

    @Test
    fun rejectsInvalidCueDuration() {
        assertNull(shiftSubtitleCue(cue.copy(endMs = cue.startMs), 0L, 10_000L))
    }
}
