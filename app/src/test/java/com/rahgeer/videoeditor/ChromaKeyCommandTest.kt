package com.rahgeer.videoeditor

import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaKeyCommandTest {
    @Test
    fun commandUsesSelectedKeyAndBackgroundColors() {
        val command = chromaKeyCommand(
            inputPath = "/tmp/input clip.mp4",
            outputPath = "/tmp/output clip.mp4",
            width = 1920,
            height = 1080,
            keyColor = "0x0000FF",
            backgroundColor = "0xFFFFFF",
            similarity = 0.31f,
            startMs = 1500,
            durationMs = 5000
        )
        assertTrue(command.contains("chromakey=0x0000FF:0.310:0.080"))
        assertTrue(command.contains("color=c=0xFFFFFF:s=1920x1080:r=30"))
        assertTrue(command.contains("-ss 1.500 -t 5.000"))
        assertTrue(command.contains("-map '0:a?'"))
        assertTrue(command.contains("input clip.mp4"))
    }

    @Test
    fun commandClampsDimensionsAndRejectsUnsafeColorTokens() {
        val command = chromaKeyCommand(
            inputPath = "in.mp4",
            outputPath = "out.mp4",
            width = 1,
            height = 9000,
            keyColor = "red;malicious",
            backgroundColor = "#fff",
            similarity = 4f
        )
        assertTrue(command.contains("chromakey=0x00FF00:0.550:0.080"))
        assertTrue(command.contains("color=c=0x101020:s=2x4096:r=30"))
    }
}
