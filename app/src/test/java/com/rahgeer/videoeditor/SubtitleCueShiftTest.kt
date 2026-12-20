package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SubtitleCueShiftTest {
    private val cue = SubtitleCue(startMs = 1_000L, endMs = 2_500L, text = "سلام")

    @Test
    fun shiftsCueForwardWithoutChangingItsDuration() {
        val shifted = shiftSubtitleCue(cue, 500L, 5_000L)
        assertEquals(1_500L, shifted?.startMs)
        assertEquals(3_000L, shifted?.endMs)
        assertEquals("سلام", shifted?.text)
    }

    @Test
    fun clampsShiftAtBeginningAndEndOfClip() {
        val atStart = shiftSubtitleCue(cue, -5_000L, 5_000L)
        val atEnd = shiftSubtitleCue(cue, 5_000L, 5_000L)
        assertEquals(0L, atStart?.startMs)
        assertEquals(1_500L, atStart?.endMs)
        assertEquals(3_500L, atEnd?.startMs)
        assertEquals(5_000L, atEnd?.endMs)
    }

    @Test
    fun rejectsInvalidCueRanges() {
        assertNull(shiftSubtitleCue(cue.copy(startMs = -1L), 0L, 5_000L))
        assertNull(shiftSubtitleCue(cue.copy(endMs = cue.startMs), 0L, 5_000L))
        assertNull(shiftSubtitleCue(cue, 0L, 1_000L))
    }

    @Test
    fun clampsExtremeShiftValuesWithoutLongOverflow() {
        val forward = shiftSubtitleCue(cue, Long.MAX_VALUE, Long.MAX_VALUE)
        assertEquals(Long.MAX_VALUE - 1_500L, forward?.startMs)
        assertEquals(Long.MAX_VALUE, forward?.endMs)

        val backward = shiftSubtitleCue(cue, Long.MIN_VALUE, 5_000L)
        assertEquals(0L, backward?.startMs)
        assertEquals(1_500L, backward?.endMs)
    }

    @Test
    fun keepsCueInsideZeroLengthClipSafely() {
        assertNull(shiftSubtitleCue(cue, 0L, 0L))
    }
}
