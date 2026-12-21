package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class ExportDimensionsTest {
    @Test fun createsPortraitAndLandscapeFullHdDimensions() {
        assertEquals(1080 to 1920, resolveExportDimensions("1080p", 9f / 16f, 1920, 1080))
        assertEquals(1920 to 1080, resolveExportDimensions("1080p", 16f / 9f, 1920, 1080))
    }

    @Test fun supportsSquareAndFourKOutput() {
        assertEquals(1080 to 1080, resolveExportDimensions("1080p", 1f, 1920, 1080))
        assertEquals(2160 to 3840, resolveExportDimensions("4K", 9f / 16f, 1080, 1920))
    }

    @Test fun fallsBackToSourceOrientationAndKeepsDimensionsEven() {
        assertEquals(1080 to 1920, resolveExportDimensions("unknown", null, 720, 1280))
        val result = resolveExportDimensions("720p", 4f / 3f, 1920, 1080)
        assertEquals(960 to 720, result)
        assertEquals(0, result.first % 2)
        assertEquals(0, result.second % 2)
    }
}
