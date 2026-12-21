package com.rahgeer.videoeditor

import android.content.Context
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import java.util.concurrent.TimeUnit

internal data class SubtitleLanguagePair(val source: String, val target: String)

internal fun subtitleLanguagePair(direction: String): SubtitleLanguagePair =
    if (direction == "ur-en") {
        SubtitleLanguagePair(TranslateLanguage.URDU, TranslateLanguage.ENGLISH)
    } else {
        SubtitleLanguagePair(TranslateLanguage.ENGLISH, TranslateLanguage.URDU)
    }

/** Translate existing timed subtitle cues while preserving their exact timing. */
internal fun translateSubtitleCues(
    context: Context,
    cues: List<SubtitleCue>,
    direction: String
): List<SubtitleCue>? {
    if (cues.isEmpty()) return emptyList()
    val pair = subtitleLanguagePair(direction)
    val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(pair.source)
            .setTargetLanguage(pair.target)
            .build()
    )
    return try {
        val conditions = DownloadConditions.Builder().build()
        Tasks.await(translator.downloadModelIfNeeded(conditions), 3, TimeUnit.MINUTES)
        cues.map { cue ->
            val translated = Tasks.await(translator.translate(cue.text), 60, TimeUnit.SECONDS)
            cue.copy(text = translated)
        }
    } catch (_: Exception) {
        null
    } finally {
        translator.close()
    }
}
