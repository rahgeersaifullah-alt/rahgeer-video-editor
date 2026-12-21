package com.rahgeer.videoeditor

import android.content.Context
import java.io.File

/**
 * Creates a mono, 16-bit, 44.1 kHz PCM WAV file containing silence.
 *
 * Export audio sequences use this file as a timed prefix so independently
 * mixed music, sound-effect, and voice-over tracks begin at their chosen
 * positions without changing the video sequence.
 */
internal fun writeSilenceWav(file: File, durationMs: Long) {
    val sampleRate = 44100
    val dataBytes = (sampleRate.toLong() * 2L * durationMs.coerceIn(0L, 3_600_000L) / 1000L)
        .coerceAtMost(Int.MAX_VALUE.toLong() - 36L)

    fun writeLeInt(out: java.io.RandomAccessFile, value: Int) {
        out.write(value and 0xff)
        out.write((value ushr 8) and 0xff)
        out.write((value ushr 16) and 0xff)
        out.write((value ushr 24) and 0xff)
    }

    fun writeLeShort(out: java.io.RandomAccessFile, value: Int) {
        out.write(value and 0xff)
        out.write((value ushr 8) and 0xff)
    }

    file.parentFile?.mkdirs()
    java.io.RandomAccessFile(file, "rw").use { out ->
        out.setLength(0L)
        out.writeBytes("RIFF")
        writeLeInt(out, (36L + dataBytes).toInt())
        out.writeBytes("WAVE")
        out.writeBytes("fmt ")
        writeLeInt(out, 16)
        writeLeShort(out, 1)
        writeLeShort(out, 1)
        writeLeInt(out, sampleRate)
        writeLeInt(out, sampleRate * 2)
        writeLeShort(out, 2)
        writeLeShort(out, 16)
        out.writeBytes("data")
        writeLeInt(out, dataBytes.toInt())
        out.setLength(44L + dataBytes)
    }
}

/** Removes only app-owned temporary silence WAV files from an earlier export. */
internal fun cleanupExportSilenceFiles(context: Context) {
    val prefixes = listOf(
        "rahgeer_music_silence_",
        "rahgeer_sfx_silence_",
        "rahgeer_voice_silence_"
    )
    context.cacheDir.listFiles()?.forEach { file ->
        if (file.isFile && prefixes.any { file.name.startsWith(it) } && file.name.endsWith(".wav")) {
            try {
                file.delete()
            } catch (_: Exception) {
                // Cleanup is best-effort; export can still proceed.
            }
        }
    }
}
