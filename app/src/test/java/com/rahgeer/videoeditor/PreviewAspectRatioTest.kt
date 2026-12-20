package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewAspectRatioTest {
    @Test
    fun preservesPortraitSourceRatio() {
        assertEquals(9f / 16f, previewAspectRatio(1080, 1920, 0, 0), 0.0001f)
    }

    @Test
    fun swapsSourceRatioForQuarterTurnRotation() {
        assertEquals(9f / 16f, previewAspectRatio(1920, 1080, 90, 0), 0.0001f)
        assertEquals(9f / 16f, previewAspectRatio(1920, 1080, 270, 0), 0.0001f)
    }

    @Test
    fun explicitCropRatioOverridesSourceRatio() {
        assertEquals(16f / 9f, previewAspectRatio(1080, 1920, 0, 2), 0.0001f)
    }

    @Test
    fun invalidSourceDimensionsUseLandscapeFallback() {
        assertEquals(16f / 9f, previewAspectRatio(0, 0, 0, 0), 0.0001f)
    }
}
