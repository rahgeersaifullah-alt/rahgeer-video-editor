package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TransitionEnvelopeTest {
    @Test fun resolvesBlackAndWhiteFadeTransitions() {
        val black = transitionEnvelope(1, 0, 0, false, 1f)
        assertEquals(600, black.fadeInMs)
        assertEquals(600, black.fadeOutMs)
        assertFalse(black.white)
        val white = transitionEnvelope(2, 0, 0, false, 1f)
        assertTrue(white.white)
        assertEquals(600, white.fadeInMs)
    }

    @Test fun fastFadeUsesThreeHundredMillisecondsAndRespectsLongerClipFades() {
        val result = transitionEnvelope(3, 500, 100, false, 0.8f)
        assertEquals(500, result.fadeInMs)
        assertEquals(300, result.fadeOutMs)
        assertEquals(0.8f, result.opacity, 0.0001f)
    }

    @Test fun clampsInvalidOpacityAndNegativeFadeDurations() {
        val result = transitionEnvelope(0, -10, -20, true, 2f)
        assertEquals(0, result.fadeInMs)
        assertEquals(0, result.fadeOutMs)
        assertEquals(1f, result.opacity, 0.0001f)
        assertTrue(result.white)
    }
}
