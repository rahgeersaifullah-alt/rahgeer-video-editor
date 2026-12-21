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
