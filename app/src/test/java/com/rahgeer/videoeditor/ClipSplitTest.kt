package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipSplitTest {
    @Test fun splitsTrimmedClipAtRequestedSourcePosition() {
        val result = splitClipFractions(10_000L, 0.1f, 0.9f, 4_000L)!!
        assertEquals(0.1f, result.first, 0.0001f)
        assertEquals(0.5f, result.second, 0.0001f)
    }

    @Test fun rejectsCutsTooCloseToEitherEdge() {
        assertNull(splitClipFractions(10_000L, 0.1f, 0.9f, 199L))
        assertNull(splitClipFractions(10_000L, 0.1f, 0.9f, 7_801L))
    }

    @Test fun rejectsInvalidOrTooShortClips() {
        assertNull(splitClipFractions(0L, 0.1f, 0.9f, 1_000L))
        assertNull(splitClipFractions(10_000L, 0.1f, 0.12f, 100L))
        assertNull(splitClipFractions(10_000L, Float.NaN, 0.9f, 1_000L))
        assertNull(splitClipFractions(10_000L, 0.9f, 0.1f, 1_000L))
    }

    @Test fun clampsMinimumSideAndAcceptsValidCut() {
        val result = splitClipFractions(10_000L, 0f, 1f, 500L, 0L)!!
        assertEquals(0.05f, result.second, 0.0001f)
    }

    @Test fun acceptsExactMinimumDistanceFromBothTrimmedEdges() {
        val first = splitClipFractions(10_000L, 0.1f, 0.9f, 200L)!!
        val last = splitClipFractions(10_000L, 0.1f, 0.9f, 7_800L)!!
        assertEquals(0.12f, first.second, 0.0001f)
        assertEquals(0.88f, last.second, 0.0001f)
    }

    @Test fun rejectsFractionsOutsideSourceBoundsAndInfiniteValues() {
        assertNull(splitClipFractions(10_000L, -0.1f, 0.9f, 1_000L))
        assertNull(splitClipFractions(10_000L, 0.1f, 1.1f, 1_000L))
        assertNull(splitClipFractions(10_000L, 0.1f, Float.POSITIVE_INFINITY, 1_000L))
    }
}
