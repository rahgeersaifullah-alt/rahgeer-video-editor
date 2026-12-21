package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SrtParserTest {
    @Test
    fun parsesCommaAndDotMillisecondSeparatorsAndSortsCues() {
        val input = """
            2
            00:00:03,500 --> 00:00:04,000
            دوسرا

            1
            00:00:01.25 --> 00:00:02.5
            پہلا
        """.trimIndent()

        val cues = parseSrt(input)
        assertEquals(2, cues.size)
        assertEquals(1_250L, cues[0].startMs)
        assertEquals(2_500L, cues[0].endMs)
        assertEquals("پہلا", cues[0].text)
        assertEquals(3_500L, cues[1].startMs)
    }

    @Test
    fun ignoresMalformedOrEmptySubtitleBlocks() {
        val input = """
            invalid block

            00:00:03,000 --> 00:00:02,000
            reversed

            00:00:01,000 --> 00:00:02,000

            00:00:04,000 --> 00:00:05,000
            درست
        """.trimIndent()

        val cues = parseSrt(input)
        assertEquals(1, cues.size)
        assertEquals("درست", cues.single().text)
    }

    @Test
    fun acceptsUtf8BomAndWindowsLineEndings() {
        val input = "\uFEFF1\r\n00:00:00,000 --> 00:00:01,000\r\nسلام\r\n"
        val cues = parseSrt(input)
        assertEquals(1, cues.size)
        assertEquals("سلام", cues.single().text)
    }

    @Test
    fun rejectsTimestampsThatWouldOverflowLongMilliseconds() {
        val input = """
            1
            999999999999999999:00:00,000 --> 999999999999999999:00:01,000
            invalid huge timestamp
        """.trimIndent()

        assertTrue(parseSrt(input).isEmpty())
    }

    @Test
    fun returnsEmptyForCompletelyInvalidInput() {
        assertTrue(parseSrt("not an SRT file").isEmpty())
    }
}
