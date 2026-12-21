package com.rahgeer.videoeditor

import org.junit.Assert.assertTrue
import org.junit.Test

class VideoLayoutCommandTest {
    @Test
    fun splitScreenBuildsSideBySideComposition() {
        val command = videoLayoutCommand("base.mp4", "overlay.mp4", "out.mp4", 1920, 1080, 5000, "اسپلٹ اسکرین")
        assertTrue(command.contains("hstack=inputs=2"))
        assertTrue(command.contains("scale=960:1080"))
        assertTrue(command.contains("-map '0:a?'"))
        assertTrue(command.contains("-t 5.000"))
    }

    @Test
    fun pictureInPictureUsesSmallBottomRightOverlay() {
        val command = videoLayoutCommand("base.mp4", "overlay.mp4", "out.mp4", 1280, 720, 2500, "پکچر اِن پکچر")
        assertTrue(command.contains("scale=409:-2"))
        assertTrue(command.contains("overlay=W-w-32:H-h-32"))
        assertTrue(command.contains("-stream_loop -1"))
    }
}
