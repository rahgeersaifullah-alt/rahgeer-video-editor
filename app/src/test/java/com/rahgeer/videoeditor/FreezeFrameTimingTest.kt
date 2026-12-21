package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class FreezeFrameTimingTest {
    @Test
    fun mapsEditorTimelinePositionFromTrimStartWithoutApplyingPlaybackSpeedAgain() {
        assertEquals(
            3_500L,
            freezeFrameSourceTime(
                startFrac = 0.25f,
                endFrac = 0.75f,
                durationMs = 10_000L,
                localTimelineMs = 1_000L
            )
        )
    }

    @Test
    fun clampsCapturedFrameToTheLastFrameInsideTrimmedClip() {
        assertEquals(
            7_499L,
            freezeFrameSourceTime(
                startFrac = 0.25f,
                endFrac = 0.75f,
                durationMs = 10_000L,
                localTimelineMs = 9_000L
            )
        )
    }

    @Test
    fun limitsFreezeDurationToRemainingClipTime() {
        assertEquals(200L, freezeFrameDurationWithinClip(5_000L, 4_800L, 1_000L))
    }

    @Test
    fun keepsDurationPositiveForInvalidOrEmptyInputs() {
        assertEquals(1L, freezeFrameDurationWithinClip(0L, -10L, 0L))
    }
}
