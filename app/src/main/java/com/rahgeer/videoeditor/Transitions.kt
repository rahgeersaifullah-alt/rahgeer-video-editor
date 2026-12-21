package com.rahgeer.videoeditor

/** Resolved fade envelope shared by preview/export transition controls. */
internal data class TransitionEnvelope(
    val fadeInMs: Int,
    val fadeOutMs: Int,
    val white: Boolean,
    val opacity: Float
)

/** Converts the selected transition and clip fade settings into a safe envelope. */
internal fun transitionEnvelope(
    transitionIdx: Int,
    fadeInMs: Int,
    fadeOutMs: Int,
    fadeWhite: Boolean,
    opacity: Float
): TransitionEnvelope {
    val transitionDurationMs = when (transitionIdx) {
        1, 2 -> 600
        3 -> 300
        else -> 0
    }
    return TransitionEnvelope(
        fadeInMs = maxOf(fadeInMs.coerceAtLeast(0), transitionDurationMs),
        fadeOutMs = maxOf(fadeOutMs.coerceAtLeast(0), transitionDurationMs),
        white = fadeWhite || transitionIdx == 2,
        opacity = opacity.coerceIn(0f, 1f)
    )
}
