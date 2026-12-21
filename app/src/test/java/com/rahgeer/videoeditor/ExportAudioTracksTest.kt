package com.rahgeer.videoeditor

import java.io.File
import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportAudioTracksTest {
    @Test
    fun writesValidMonoPcmWavHeaderAndPayloadLength() {
        val file = File.createTempFile("rahgeer-silence-test", ".wav")
        try {
            writeSilenceWav(file, 250L)
            val bytes = file.readBytes()

            assertEquals(44 + 22_050, bytes.size)
            assertEquals("RIFF", String(bytes, 0, 4, Charset.forName("US-ASCII")))
            assertEquals("WAVE", String(bytes, 8, 4, Charset.forName("US-ASCII")))
            assertEquals("fmt ", String(bytes, 12, 4, Charset.forName("US-ASCII")))
            assertEquals("data", String(bytes, 36, 4, Charset.forName("US-ASCII")))
            assertEquals(1, littleEndianShort(bytes, 20)) // PCM
            assertEquals(1, littleEndianShort(bytes, 22)) // mono
            assertEquals(44_100, littleEndianInt(bytes, 24))
            assertEquals(16, littleEndianShort(bytes, 34))
            assertEquals(22_050, littleEndianInt(bytes, 40))
        } finally {
            file.delete()
        }
    }

    @Test
    fun clampsNegativeAndOverlongDurationsSafely() {
        val file = File.createTempFile("rahgeer-silence-clamp", ".wav")
        try {
            writeSilenceWav(file, -500L)
            assertEquals(44L, file.length())

            writeSilenceWav(file, 3_600_001L)
            assertEquals(44L + 44100L * 2L * 3600L, file.length())
        } finally {
            file.delete()
        }
    }

    private fun littleEndianShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8)

    private fun littleEndianInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xff) or
            ((bytes[offset + 1].toInt() and 0xff) shl 8) or
            ((bytes[offset + 2].toInt() and 0xff) shl 16) or
            ((bytes[offset + 3].toInt() and 0xff) shl 24)
}
