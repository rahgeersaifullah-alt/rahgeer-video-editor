package com.rahgeer.videoeditor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Project JSON serialization and safe restoration of clip edit state. */
internal fun clipToJson(c: Clip, dir: File, safe: String, index: Int): JSONObject {
    val o = JSONObject()
    o.put("uri", c.uri.toString())
    o.put("startFrac", c.startFrac.toDouble())
    o.put("endFrac", c.endFrac.toDouble())
    o.put("speed", c.speed.toDouble())
    o.put("reverse", c.reverse)
    o.put("rotation", c.rotation)
    o.put("cropIdx", c.cropIdx)
    o.put("filterIdx", c.filterIdx)
    o.put("lookIdx", c.lookIdx)
    o.put("brightness", c.brightness.toDouble())
    o.put("contrast", c.contrast.toDouble())
    o.put("saturation", c.saturation.toDouble())
    o.put("blurSigma", c.blurSigma.toDouble())
    o.put("pitchIdx", c.pitchIdx)
    o.put("volume", c.volume.toDouble())
    o.put("eqIdx", c.eqIdx)
    o.put("gateIdx", c.gateIdx)
    o.put("fadeInIdx", c.fadeInIdx)
    o.put("fadeOutIdx", c.fadeOutIdx)
    o.put("fadeWhite", c.fadeWhite)
    o.put("opacity", c.opacity.toDouble())
    o.put("motionIdx", c.motionIdx)
    o.put("keyframeEnabled", c.keyframeEnabled)
    o.put("keyframeStartScale", c.keyframeStartScale.toDouble())
    o.put("keyframeEndScale", c.keyframeEndScale.toDouble())
    o.put("keyframeStartX", c.keyframeStartX.toDouble())
    o.put("keyframeEndX", c.keyframeEndX.toDouble())
    o.put("freezeFrameAtMs", c.freezeFrameAtMs)
    o.put("freezeFrameDurationMs", c.freezeFrameDurationMs)
    c.freezeFrameUri?.takeIf { it.scheme == "file" }?.path?.let { path ->
        val source = File(path)
        if (source.isFile && source.length() > 0L) {
            val target = File(dir, safe + "_freeze" + index + ".png")
            // When saving an already-open project, source and target can be the same file.
            // Avoid truncating the freeze-frame asset by copying a file onto itself.
            if (source.canonicalFile != target.canonicalFile) {
                source.inputStream().use { input -> target.outputStream().use { output -> input.copyTo(output) } }
            }
            if (target.isFile && target.length() > 0L) o.put("freezeFrame", target.name)
        }
    }
    o.put("grain", c.grain)
    o.put("text", c.text)
    o.put("textPos", c.textPos)
    o.put("textColorIdx", c.textColorIdx)
    o.put("textAnimIdx", c.textAnimIdx)
    o.put("fontIdx", c.fontIdx)
    o.put("sticker", c.sticker)
    o.put("stickerPos", c.stickerPos)
    o.put("shape", c.shape)
    o.put("shapeColorIdx", c.shapeColorIdx)
    o.put("shapePos", c.shapePos)
    o.put("frameIdx", c.frameIdx)
    o.put("imagePos", c.imagePos)
    o.put("overlayScale", c.overlayScale.toDouble())
    o.put("overlayOpacity", c.overlayOpacity.toDouble())
    val subtitleArray = JSONArray()
    c.subtitles.forEach { cue ->
        subtitleArray.put(JSONObject().put("startMs", cue.startMs).put("endMs", cue.endMs).put("text", cue.text))
    }
    o.put("subtitles", subtitleArray)
    val img = c.overlayUri
    if (img != null) o.put("overlayUri", img.toString())
    val drawn = c.drawing
    if (drawn != null) {
        val f = File(dir, safe + "_draw" + index + ".png")
        f.outputStream().use { drawn.compress(Bitmap.CompressFormat.PNG, 100, it) }
        o.put("drawing", f.name)
    }
    return o
}

internal fun applyJson(base: Clip, o: JSONObject, dir: File): Clip {
    val img = o.optString("overlayUri", "")
    val drawFile = o.optString("drawing", "")
    val startFrac = o.optDouble("startFrac", 0.0).toFloat().coerceIn(0f, 0.999f)
    val endFrac = o.optDouble("endFrac", 1.0).toFloat().coerceIn(startFrac + 0.001f, 1f)
    val restoredSpeed = o.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 3f)
    val restoredDurationMs = (((endFrac - startFrac) * base.durationMs).toLong() / restoredSpeed)
        .toLong().coerceAtLeast(1L)
    val freezeFileName = o.optString("freezeFrame", "")
    val freezeFile = if (freezeFileName.isNotEmpty() && File(freezeFileName).name == freezeFileName) {
        File(dir, freezeFileName).takeIf { it.canonicalFile.parentFile == dir.canonicalFile }
            ?.takeIf { it.isFile && it.length() > 0L }
    } else null
    val draw = if (drawFile.isNotEmpty() && File(drawFile).name == drawFile) {
        File(dir, drawFile).takeIf { it.canonicalFile.parentFile == dir.canonicalFile }
            ?.takeIf { it.isFile && it.length() > 0L }
            ?.let { BitmapFactory.decodeFile(it.absolutePath) }
    } else null
    return base.copy(
        startFrac = startFrac,
        endFrac = if (endFrac > startFrac) endFrac else 1f.coerceAtMost(startFrac + 0.001f),
        speed = restoredSpeed,
        reverse = o.optBoolean("reverse", false),
        rotation = ((((o.optInt("rotation", 0) % 360) + 360) % 360) / 90) * 90,
        cropIdx = o.optInt("cropIdx", 0).coerceIn(cropRatios.indices),
        filterIdx = o.optInt("filterIdx", 0).coerceIn(filterNames.indices),
        lookIdx = o.optInt("lookIdx", 0).coerceIn(lookNames.indices),
        brightness = o.optDouble("brightness", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
        contrast = o.optDouble("contrast", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
        saturation = o.optDouble("saturation", 0.0).toFloat().coerceIn(-100f, 100f),
        blurSigma = o.optDouble("blurSigma", 0.0).toFloat().coerceIn(0f, 24f),
        pitchIdx = o.optInt("pitchIdx", 1).coerceIn(pitchValues.indices),
        volume = o.optDouble("volume", 1.0).toFloat().coerceIn(0f, 2f),
        eqIdx = o.optInt("eqIdx", 0).coerceIn(eqNames.indices),
        gateIdx = o.optInt("gateIdx", 0).coerceIn(gateNames.indices),
        fadeInIdx = o.optInt("fadeInIdx", 0).coerceIn(fadeMs.indices),
        fadeOutIdx = o.optInt("fadeOutIdx", 0).coerceIn(fadeMs.indices),
        fadeWhite = o.optBoolean("fadeWhite", false),
        opacity = o.optDouble("opacity", 1.0).toFloat().coerceIn(0.1f, 1f),
        motionIdx = o.optInt("motionIdx", 0).coerceIn(motionNames.indices),
        keyframeEnabled = o.optBoolean("keyframeEnabled", false),
        keyframeStartScale = o.optDouble("keyframeStartScale", 1.0).toFloat().coerceIn(1f, 2f),
        keyframeEndScale = o.optDouble("keyframeEndScale", 1.2).toFloat().coerceIn(1f, 2f),
        keyframeStartX = o.optDouble("keyframeStartX", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
        keyframeEndX = o.optDouble("keyframeEndX", 0.0).toFloat().coerceIn(-0.5f, 0.5f),
        freezeFrameUri = freezeFile?.let { Uri.fromFile(it) },
        freezeFrameAtMs = o.optLong("freezeFrameAtMs", 0L).coerceIn(0L, (base.trimmedMs - 1L).coerceAtLeast(0L)),
        freezeFrameDurationMs = o.optLong("freezeFrameDurationMs", 1000L).coerceIn(1L, 10000L),
        grain = o.optBoolean("grain", false),
        text = o.optString("text", ""),
        textPos = o.optInt("textPos", 2).coerceIn(textPosY.indices),
        textColorIdx = o.optInt("textColorIdx", 0).coerceIn(colorValues.indices),
        textAnimIdx = o.optInt("textAnimIdx", 0).coerceIn(animNames.indices),
        fontIdx = o.optInt("fontIdx", 0).coerceIn(0, fontDefs.size),
        sticker = o.optString("sticker", ""),
        stickerPos = o.optInt("stickerPos", 0).coerceIn(cornerX.indices),
        shape = o.optString("shape", ""),
        shapeColorIdx = o.optInt("shapeColorIdx", 1).coerceIn(colorValues.indices),
        shapePos = o.optInt("shapePos", 1).coerceIn(cornerX.indices),
        frameIdx = o.optInt("frameIdx", 0).coerceIn(frameNames.indices),
        imagePos = o.optInt("imagePos", 3).coerceIn(cornerX.indices),
        overlayScale = o.optDouble("overlayScale", 1.0).toFloat().coerceIn(0.2f, 2.5f),
        overlayOpacity = o.optDouble("overlayOpacity", 1.0).toFloat().coerceIn(0f, 1f),
        subtitles = (o.optJSONArray("subtitles") ?: JSONArray()).let { arr ->
            (0 until arr.length()).mapNotNull { index ->
                val cue = arr.optJSONObject(index) ?: return@mapNotNull null
                val start = cue.optLong("startMs", -1L)
                val end = cue.optLong("endMs", -1L)
                val text = cue.optString("text", "").trim()
                if (start >= 0L && end > start && start < restoredDurationMs && text.isNotEmpty()) {
                    SubtitleCue(start.coerceAtMost(restoredDurationMs - 1L), end.coerceAtMost(restoredDurationMs), text)
                } else null
            }
        },
        overlayUri = if (img.isNotEmpty()) Uri.parse(img) else null,
        drawing = draw
    )
}

// Write beside the destination, then rename into place so an interrupted save
// cannot leave a half-written project JSON. Keep one previous valid copy.
internal fun writeProjectAtomically(target: File, content: String): Boolean {
    val temp = File(target.parentFile, target.name + ".tmp")
    val backup = File(target.parentFile, target.name + ".bak")
    return try {
        java.io.FileOutputStream(temp).use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
            stream.fd.sync()
        }
        if (target.exists()) {
            if (backup.exists() && !backup.delete()) return false
            if (!target.renameTo(backup)) return false
        }
        if (temp.renameTo(target)) {
            true
        } else {
            if (!target.exists() && backup.exists()) backup.renameTo(target)
            false
        }
    } catch (e: Exception) {
        if (!target.exists() && backup.exists()) backup.renameTo(target)
        false
    } finally {
        if (temp.exists()) temp.delete()
    }
}

