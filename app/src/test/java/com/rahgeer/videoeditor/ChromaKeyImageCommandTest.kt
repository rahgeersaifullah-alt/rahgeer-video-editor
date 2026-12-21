package com.rahgeer.videoeditor

import org.junit.Assert.assertTrue
import org.junit.Test

class ChromaKeyImageCommandTest {
    @Test
    fun commandLoopsAndCropsReplacementImageAndKeepsAudio() {
        val command = chromaKeyImageCommand(
            videoPath = "/tmp/foreground.mp4",
            imagePath = "/tmp/background image.jpg",
            outputPath = "/tmp/result.mp4",
            width = 1280,
            height = 720,
            startMs = 2500,
            durationMs = 6000
        )
        assertTrue(command.contains("-ss 2.500"))
        assertTrue(command.contains("-loop 1 -i '/tmp/background image.jpg'"))
        assertTrue(command.contains("scale=1280:720:force_original_aspect_ratio=increase,crop=1280:720"))
        assertTrue(command.contains("chromakey=0x00FF00:0.250:0.080"))
        assertTrue(command.contains("-map '0:a?'"))
        assertTrue(command.contains("-t 6.000"))
    }
}
