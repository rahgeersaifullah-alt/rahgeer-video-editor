package com.rahgeer.videoeditor

import org.junit.Assert.assertEquals
import org.junit.Test

class SubtitleTranslationTest {
    @Test
    fun englishToUrduUsesExpectedLanguagePair() {
        val pair = subtitleLanguagePair("en-ur")
        assertEquals("en", pair.source)
        assertEquals("ur", pair.target)
    }

    @Test
    fun urduToEnglishUsesExpectedLanguagePair() {
        val pair = subtitleLanguagePair("ur-en")
        assertEquals("ur", pair.source)
        assertEquals("en", pair.target)
    }
}
