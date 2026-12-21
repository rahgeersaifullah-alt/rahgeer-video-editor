@file:OptIn(ExperimentalMaterial3Api::class)

package com.rahgeer.videoeditor

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// پراجیکٹ کی موجودہ حالت (نام، کھلی ہوئی ونڈوز)
internal object ProjectState {
    var name by mutableStateOf("میرا پراجیکٹ")
    var projects by mutableStateOf<List<String>>(emptyList())
    var showOpen by mutableStateOf(false)
    var showName by mutableStateOf(false)
    var confirmNew by mutableStateOf(false)
    var nameInput by mutableStateOf("")
    var hasAutosave by mutableStateOf(false)
}

internal fun safeName(n: String): String {
    val s = n.trim().replace(Regex("[^\\p{L}\\p{N} _-]"), "_")
    return if (s.isEmpty()) "project" else s.take(60)
}

internal fun EditorCtx.projectsDir(): File {
    val d = File(context.filesDir, "projects")
    d.mkdirs()
    return d
}

// میڈیا تک رسائی دوبارہ کھولنے کے لیے یاد رکھنے کی کوشش
internal fun persistUris(context: Context, uris: List<Uri>) {
    for (u in uris) {
        try {
            context.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            // کچھ فون یہ اجازت نہیں دیتے، پراجیکٹ پھر بھی محفوظ ہوگا
        }
    }
}

internal fun EditorCtx.listProjects(): List<String> {
    val files = projectsDir().listFiles { f -> f.name.endsWith(".json") && f.name != "_autosave.json" }
        ?: return emptyList()
    return files.sortedByDescending { it.lastModified() }.map { it.name.removeSuffix(".json") }
}

private fun clipToJson(c: Clip, dir: File, safe: String, index: Int): JSONObject {
    val o = JSONObject()
    o.put("uri", c.uri.toString())
    o.put("startFrac", c.startFrac.toDouble())
    o.put("endFrac", c.endFrac.toDouble())
    o.put("speed", c.speed.toDouble())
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

private fun applyJson(base: Clip, o: JSONObject, dir: File): Clip {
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
private fun writeProjectAtomically(target: File, content: String): Boolean {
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

internal fun EditorCtx.saveProject(name: String, list: List<Clip> = clips.toList()): Boolean {
    return try {
        val dir = projectsDir()
        val safe = if (name == "_autosave") name else safeName(name)
        val root = JSONObject()
        root.put("version", 1)
        root.put("name", name)
        root.put("resolution", resolution)
        root.put("fps", fps)
        root.put("quality", quality)
        root.put("aspectIdx", aspectIdx)
        root.put("transitionIdx", transitionIdx)
        root.put("muteAll", muteAll)
        root.put("watermark", watermark)
        val music = musicUri
        if (music != null) root.put("musicUri", music.toString())
        root.put("musicVolume", musicVolume.toDouble())
        root.put("musicOffsetMs", musicOffsetMs)
        root.put("musicFadeInMs", musicFadeInMs)
        root.put("musicFadeOutMs", musicFadeOutMs)
        voiceoverUri?.let { root.put("voiceoverUri", it.toString()) }
        root.put("voiceoverVolume", voiceoverVolume.toDouble())
        root.put("voiceoverOffsetMs", voiceoverOffsetMs)
        root.put("voiceoverFadeInMs", voiceoverFadeInMs)
        root.put("voiceoverFadeOutMs", voiceoverFadeOutMs)
        soundEffectUri?.let { root.put("soundEffectUri", it.toString()) }
        root.put("soundEffectVolume", soundEffectVolume.toDouble())
        root.put("soundEffectOffsetMs", soundEffectOffsetMs)
        root.put("soundEffectFadeInMs", soundEffectFadeInMs)
        root.put("soundEffectFadeOutMs", soundEffectFadeOutMs)
        val t = JSONObject()
        t.put("enabled", TickerSettings.enabled)
        t.put("text", TickerSettings.text)
        t.put("label", TickerSettings.label)
        t.put("colorIdx", TickerSettings.colorIdx)
        t.put("speedIdx", TickerSettings.speedIdx)
        t.put("urduStyle", TickerSettings.urduStyle)
        t.put("fontIdx", TickerSettings.fontIdx)
        root.put("ticker", t)
        val arr = JSONArray()
        list.forEachIndexed { i, c -> arr.put(clipToJson(c, dir, safe, i)) }
        root.put("clips", arr)
        writeProjectAtomically(File(dir, "$safe.json"), root.toString())
    } catch (e: Exception) {
        false
    }
}

internal fun EditorCtx.deleteProject(name: String) {
    val dir = projectsDir()
    val safe = safeName(name)
    dir.listFiles {
        it.name == "$safe.json" ||
            it.name == "$safe.json.bak" ||
            it.name == "$safe.json.tmp" ||
            it.name.startsWith(safe + "_draw") ||
            it.name.startsWith(safe + "_freeze")
    }?.forEach { it.delete() }
}

internal fun EditorCtx.newProject() {
    exoPlayer.pause()
    clips.clear()
    undoStack.clear()
    redoStack.clear()
    lastSnapshot = emptyList()
    musicUri = null
    musicVolume = 0.8f
    musicOffsetMs = 0L
    musicFadeInMs = 0
    musicFadeOutMs = 0
    voiceoverUri = null
    voiceoverVolume = 1f
    voiceoverOffsetMs = 0L
    voiceoverFadeInMs = 0
    voiceoverFadeOutMs = 0
    soundEffectUri = null
    soundEffectVolume = 1f
    soundEffectOffsetMs = 0L
    soundEffectFadeInMs = 0
    soundEffectFadeOutMs = 0
    muteAll = false
    watermark = false
    // A new project starts from clean export defaults instead of inheriting
    // the previous project's resolution, frame rate, or quality selection.
    resolution = "1080p"
    fps = "30"
    quality = "اعلیٰ"
    transitionIdx = 0
    aspectIdx = 0
    activeTool = ""
    TickerSettings.shown = false
    TickerSettings.enabled = true
    TickerSettings.text = ""
    TickerSettings.label = "تازہ خبر"
    TickerSettings.colorIdx = 0
    TickerSettings.speedIdx = 1
    TickerSettings.urduStyle = true
    TickerSettings.fontIdx = 0
    rebuild(0L)
    ProjectState.name = "میرا پراجیکٹ"
    toast("نیا پراجیکٹ شروع ہو گیا")
}

internal fun EditorCtx.openProject(name: String) {
    val dir = projectsDir()
    val safe = if (name == "_autosave") name else safeName(name)
    val file = File(dir, "$safe.json")
    val backupFile = File(dir, "$safe.json.bak")
    if (!file.exists() && !backupFile.exists()) {
        toast("پراجیکٹ نہیں ملا")
        return
    }
    scope.launch {
        loading = true
        val parsed = withContext(Dispatchers.IO) {
            try {
                val root = try {
                    JSONObject(file.readText())
                } catch (primaryError: Exception) {
                    // Recover the last complete save if the latest file was interrupted.
                    JSONObject(backupFile.readText())
                }
                val arr = root.optJSONArray("clips") ?: JSONArray()
                val list = ArrayList<Clip>()
                var missing = 0
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val base = loadClip(context, Uri.parse(o.getString("uri")))
                    if (base == null) {
                        missing++
                    } else {
                        list.add(applyJson(base, o, dir))
                    }
                }
                Triple(root, list, missing)
            } catch (e: Exception) {
                null
            }
        }
        loading = false
        if (parsed == null) {
            toast("پراجیکٹ کھل نہیں سکا")
            return@launch
        }
        val (root, list, missing) = parsed
        exoPlayer.pause()
        resolution = root.optString("resolution", resolution).takeIf { it in listOf("720p", "1080p", "4K") } ?: "1080p"
        fps = root.optString("fps", fps).takeIf { it in listOf("24", "30", "60") } ?: "30"
        quality = root.optString("quality", quality).takeIf { it in listOf("کم", "درمیانہ", "اعلیٰ") } ?: "اعلیٰ"
        aspectIdx = root.optInt("aspectIdx", 0).coerceIn(aspectRatios.indices)
        transitionIdx = root.optInt("transitionIdx", 0).coerceIn(transitionNames.indices)
        muteAll = root.optBoolean("muteAll", false)
        watermark = root.optBoolean("watermark", false)
        val music = root.optString("musicUri", "")
        musicUri = if (music.isNotEmpty()) Uri.parse(music) else null
        musicVolume = root.optDouble("musicVolume", 0.8).toFloat().coerceIn(0f, 1.5f)
        musicOffsetMs = root.optLong("musicOffsetMs", 0L).coerceAtLeast(0L)
        musicFadeInMs = root.optInt("musicFadeInMs", 0).coerceIn(0, 10000)
        musicFadeOutMs = root.optInt("musicFadeOutMs", 0).coerceIn(0, 10000)
        val voice = root.optString("voiceoverUri", "")
        voiceoverUri = if (voice.isNotEmpty()) Uri.parse(voice) else null
        voiceoverVolume = root.optDouble("voiceoverVolume", 1.0).toFloat().coerceIn(0f, 1.5f)
        voiceoverOffsetMs = root.optLong("voiceoverOffsetMs", 0L).coerceAtLeast(0L)
        voiceoverFadeInMs = root.optInt("voiceoverFadeInMs", 0).coerceIn(0, 10000)
        voiceoverFadeOutMs = root.optInt("voiceoverFadeOutMs", 0).coerceIn(0, 10000)
        val soundEffect = root.optString("soundEffectUri", "")
        soundEffectUri = if (soundEffect.isNotEmpty()) Uri.parse(soundEffect) else null
        soundEffectVolume = root.optDouble("soundEffectVolume", 1.0).toFloat().coerceIn(0f, 1.5f)
        soundEffectOffsetMs = root.optLong("soundEffectOffsetMs", 0L).coerceAtLeast(0L)
        soundEffectFadeInMs = root.optInt("soundEffectFadeInMs", 0).coerceIn(0, 10000)
        soundEffectFadeOutMs = root.optInt("soundEffectFadeOutMs", 0).coerceIn(0, 10000)
        val t = root.optJSONObject("ticker")
        TickerSettings.shown = false
        TickerSettings.enabled = t?.optBoolean("enabled", true) ?: true
        TickerSettings.text = t?.optString("text", "") ?: ""
        TickerSettings.label = t?.optString("label", "تازہ خبر") ?: "تازہ خبر"
        TickerSettings.colorIdx = (t?.optInt("colorIdx", 0) ?: 0).coerceIn(0, 4)
        TickerSettings.speedIdx = (t?.optInt("speedIdx", 1) ?: 1).coerceIn(0, 2)
        TickerSettings.urduStyle = t?.optBoolean("urduStyle", true) ?: true
        TickerSettings.fontIdx = (t?.optInt("fontIdx", 0) ?: 0).coerceIn(0, fontDefs.size)
        undoStack.clear()
        redoStack.clear()
        lastSnapshot = list
        clips.clear()
        clips.addAll(list)
        rebuild(0L)
        ProjectState.name = if (name == "_autosave") "بحال شدہ پراجیکٹ" else name
        toast(
            if (missing > 0) "کھل گیا، مگر $missing ویڈیو نہیں ملیں (فائل ہٹ گئی یا رسائی ختم)"
            else "پراجیکٹ کھل گیا"
        )
    }
}

@Composable
private fun BarButton(icon: String, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF2A2450))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(icon, fontSize = 14.sp, color = TextMain)
        Text(label, fontSize = 11.sp, color = TextMain, maxLines = 1)
    }
}

// اوپر کی پراجیکٹ پٹی: نیا، کھولیں، محفوظ، نام
@Composable
internal fun ColumnScope.ProjectBar(ed: EditorCtx) {
    val ps = ProjectState
    LaunchedEffect(ed.clips.size) {
        ps.hasAutosave = File(ed.projectsDir(), "_autosave.json").exists()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF111026))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BarButton("🆕", "نیا") {
            if (ed.clips.isEmpty()) ed.newProject() else ps.confirmNew = true
        }
        BarButton("📂", "کھولیں") {
            ps.projects = ed.listProjects()
            ps.showOpen = true
        }
        BarButton("💾", "محفوظ") {
            if (ed.saveProject(ps.name)) ed.toast("محفوظ ہو گیا: ${ps.name}")
            else ed.toast("محفوظ نہیں ہو سکا")
        }
        BarButton("📝", "نام") {
            ps.nameInput = ps.name
            ps.showName = true
        }
        if (ps.hasAutosave && ed.clips.isEmpty()) {
            BarButton("🛟", "آخری کام") { ed.openProject("_autosave") }
        }
        Text(
            ps.name,
            color = TextDim,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

// خودکار محفوظ اور تینوں ونڈوز
@Composable
internal fun ProjectHost(ed: EditorCtx) {
    val ps = ProjectState

    // Autosave must react to editor settings as well as clip-list edits.
    // Otherwise changing music, aspect ratio, export quality or ticker options
    // could be lost when the app is closed before the next clip edit.
    LaunchedEffect(ed) {
        snapshotFlow {
            listOf(
                ed.clips.toList(),
                ed.resolution,
                ed.fps,
                ed.quality,
                ed.aspectIdx,
                ed.transitionIdx,
                ed.muteAll,
                ed.watermark,
                ed.musicUri,
                ed.musicVolume,
                ed.musicOffsetMs,
                ed.musicFadeInMs,
                ed.musicFadeOutMs,
                ed.voiceoverUri,
                ed.voiceoverVolume,
                ed.voiceoverOffsetMs,
                ed.voiceoverFadeInMs,
                ed.voiceoverFadeOutMs,
                ed.soundEffectUri,
                ed.soundEffectVolume,
                ed.soundEffectOffsetMs,
                ed.soundEffectFadeInMs,
                ed.soundEffectFadeOutMs,
                TickerSettings.enabled,
                TickerSettings.text,
                TickerSettings.label,
                TickerSettings.colorIdx,
                TickerSettings.speedIdx,
                TickerSettings.urduStyle,
                TickerSettings.fontIdx
            )
        }.collectLatest {
            delay(2500)
            if (ed.clips.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    ed.saveProject("_autosave", ed.clips.toList())
                }
                ProjectState.hasAutosave = File(ed.projectsDir(), "_autosave.json").exists()
            }
        }
    }

    if (ps.showOpen) {
        Dialog(onDismissRequest = { ps.showOpen = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Panel)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("📂 محفوظ شدہ پراجیکٹس", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                if (ps.projects.isEmpty()) {
                    Text("ابھی کوئی پراجیکٹ محفوظ نہیں", color = TextDim, fontSize = 13.sp)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ps.projects.forEach { n ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2A2450))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                n,
                                color = TextMain,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        ps.showOpen = false
                                        ed.openProject(n)
                                    }
                            )
                            Text(
                                "🗑️",
                                fontSize = 18.sp,
                                color = TextMain,
                                modifier = Modifier
                                    .clickable {
                                        ed.deleteProject(n)
                                        ps.projects = ed.listProjects()
                                    }
                                    .padding(start = 12.dp)
                            )
                        }
                    }
                }
                Button(
                    onClick = { ps.showOpen = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Text("بند کریں", color = TextMain)
                }
            }
        }
    }

    if (ps.showName) {
        Dialog(onDismissRequest = { ps.showName = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Panel)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("📝 پراجیکٹ کا نام / Save As", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = ps.nameInput,
                    onValueChange = { ps.nameInput = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold,
                        unfocusedBorderColor = TextDim,
                        cursorColor = Gold,
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain
                    )
                )
                Button(
                    onClick = {
                        val n = ps.nameInput.trim()
                        if (n.isEmpty()) {
                            ed.toast("نام خالی نہیں ہو سکتا")
                        } else {
                            if (ed.saveProject(n)) {
                                ps.name = n
                                ps.showName = false
                                ed.toast("محفوظ ہو گیا: $n")
                            } else {
                                ed.toast("پراجیکٹ محفوظ نہیں ہو سکا، دوبارہ کوشش کریں")
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("اس نام سے محفوظ کریں", color = TextMain)
                }
            }
        }
    }

    if (ps.confirmNew) {
        Dialog(onDismissRequest = { ps.confirmNew = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Panel)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("نیا پراجیکٹ؟", color = Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("موجودہ کام کا کیا کریں؟", color = TextMain, fontSize = 14.sp)
                Button(
                    onClick = {
                        ed.saveProject(ps.name)
                        ps.confirmNew = false
                        ed.newProject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("💾 محفوظ کر کے نیا", color = TextMain)
                }
                Button(
                    onClick = {
                        ps.confirmNew = false
                        ed.newProject()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("بغیر محفوظ کیے نیا", color = TextMain)
                }
                Button(
                    onClick = { ps.confirmNew = false },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2450)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("منسوخ", color = TextMain)
                }
            }
        }
    }
}
