package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubtitleParsingTest {
    @Test
    fun parsesBomWindowsLineEndingsAndCommaMilliseconds() {
        val input = "\uFEFF1\r\n00:00:01,000 --> 00:00:02,500\r\nسلام\r\n"
        val cues = parseSrt(input)

        assertEquals(1, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(2_500L, cues[0].endMs)
        assertEquals("سلام", cues[0].text)
    }

    @Test
    fun supportsOneTwoAndThreeDigitMillisecondFractions() {
        val input = """
            1
            00:00:01.1 --> 00:00:02.12
            First

            2
            00:00:03.123 --> 00:00:04.000
            Second
        """.trimIndent()

        val cues = parseSrt(input)

        assertEquals(2, cues.size)
        assertEquals(1_100L, cues[0].startMs)
        assertEquals(2_120L, cues[0].endMs)
        assertEquals(3_123L, cues[1].startMs)
        assertEquals(4_000L, cues[1].endMs)
    }

    @Test
    fun preservesMultilineSubtitleText() {
        val cues = parseSrt("1\n00:00:01,000 --> 00:00:02,000\nFirst line\nSecond line")

        assertEquals("First line\nSecond line", cues.single().text)
    }

    @Test
    fun skipsInvalidTimesAndNonPositiveDurations() {
        val input = """
            1
            00:00:02,000 --> 00:00:01,000
            Reversed

            2
            00:61:00,000 --> 00:62:00,000
            Invalid clock

            3
            00:00:03,000 --> 00:00:04,000
            Valid
        """.trimIndent()

        val cues = parseSrt(input)

        assertEquals(1, cues.size)
        assertEquals("Valid", cues.single().text)
    }

    @Test
    fun sortsCuesByStartTime() {
        val input = """
            1
            00:00:05,000 --> 00:00:06,000
            Later

            2
            00:00:01,000 --> 00:00:02,000
            Earlier
        """.trimIndent()

        val cues = parseSrt(input)

        assertEquals(listOf("Earlier", "Later"), cues.map { it.text })
        assertTrue(cues[0].startMs < cues[1].startMs)
    }
}
