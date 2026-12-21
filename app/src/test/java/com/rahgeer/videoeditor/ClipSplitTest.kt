package com.rahgeer.videoeditor

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClipSplitTest {
    private fun clip() = Clip(
        uri = Uri.parse("content://media/external/video/1"),
        durationMs = 10_000L,
        width = 1920,
        height = 1080,
        thumbs = emptyList(),
        startFrac = 0.1f,
        endFrac = 0.9f,
        speed = 1.5f,
        rotation = 90,
        text = "Rahgeer"
    )

    @Test fun splitsTrimmedClipAtRequestedSourcePosition() {
        val result = splitClipAtLocalPosition(clip(), 4_000L)!!
        assertEquals(0.5f, result.first.endFrac, 0.0001f)
        assertEquals(0.5f, result.second.startFrac, 0.0001f)
        assertEquals(4_000L, result.first.trimmedMs)
        assertEquals(4_000L, result.second.trimmedMs)
    }

    @Test fun preservesClipEffectsAndPlaybackSettingsOnBothSides() {
        val original = clip()
        val result = splitClipAtLocalPosition(original, 4_000L)!!
        listOf(result.first, result.second).forEach {
            assertEquals(original.uri, it.uri)
            assertEquals(original.speed, it.speed)
            assertEquals(original.rotation, it.rotation)
            assertEquals(original.text, it.text)
            assertEquals(original.width, it.width)
            assertEquals(original.height, it.height)
        }
    }

    @Test fun rejectsCutsTooCloseToEitherEdge() {
        assertNull(splitClipAtLocalPosition(clip(), 199L))
        assertNull(splitClipAtLocalPosition(clip(), 7_801L))
    }

    @Test fun rejectsInvalidOrTooShortClips() {
        assertNull(splitClipAtLocalPosition(clip().copy(durationMs = 0L), 1_000L))
        assertNull(splitClipAtLocalPosition(clip().copy(endFrac = 0.12f), 100L))
        assertNull(splitClipAtLocalPosition(clip().copy(startFrac = Float.NaN), 1_000L))
    }
}
