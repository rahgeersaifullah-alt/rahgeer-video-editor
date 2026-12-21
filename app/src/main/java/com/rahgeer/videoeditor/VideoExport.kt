package com.rahgeer.videoeditor

/** Calculates even-sized output dimensions for encoder compatibility. */
internal fun resolveExportDimensions(
    resolution: String,
    requestedAspectRatio: Float?,
    sourceWidth: Int,
    sourceHeight: Int
): Pair<Int, Int> {
    val shortSide = when (resolution) {
        "720p" -> 720
        "4K" -> 2160
        else -> 1080
    }
    val ratio = requestedAspectRatio ?: if (sourceHeight > sourceWidth) 9f / 16f else 16f / 9f
    val width: Int
    val height: Int
    if (ratio >= 1f) {
        height = shortSide
        width = (shortSide * ratio).toInt()
    } else {
        width = shortSide
        height = (shortSide / ratio).toInt()
    }
    return Pair(width - width % 2, height - height % 2)
}
