package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverseVideoTest {
    @Test fun splitsDurationIntoCompleteNonOverlappingChunks() {
        assertEquals(
            listOf(
                ReverseSegment(0L, 2_000L),
                ReverseSegment(2_000L, 2_000L),
                ReverseSegment(4_000L, 500L)
            ),
            reverseSegments(4_500L, 2_000L)
        )
    }

    @Test fun rejectsInvalidSegmentInputs() {
        assertTrue(reverseSegments(0L, 1_000L).isEmpty())
        assertTrue(reverseSegments(1_000L, 0L).isEmpty())
        assertTrue(reverseSegments(-1L, 1_000L).isEmpty())
    }

    @Test fun reverseCommandTrimsAndReversesVideoWithoutSourceAudio() {
        val command = reverseChunkCommand("/tmp/source file.mp4", "/tmp/reversed.mp4", 1_250L, 2_000L)
        assertTrue(command.contains("-ss 1.250"))
        assertTrue(command.contains("-t 2.000"))
        assertTrue(command.contains("-vf \"reverse,setpts=PTS-STARTPTS\""))
        assertTrue(command.contains("-an"))
        assertTrue(command.contains("-c:v mpeg4"))
    }

    @Test fun concatCommandUsesReverseChunkListInStreamCopyMode() {
        val command = reverseConcatCommand("/tmp/list.txt", "/tmp/output.mp4")
        assertTrue(command.contains("-f concat -safe 0"))
        assertTrue(command.contains("-c copy"))
    }
}
