@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, UnstableApi::class)
package com.rahgeer.videoeditor

import android.graphics.Typeface
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


@Composable
internal fun ColumnScope.ToolPanel(ed: EditorCtx) {
    with(ed) {
    var editingCueIndex by remember { mutableStateOf(-1) }
    var editingCueText by remember { mutableStateOf("") }
    var gifBusy by remember { mutableStateOf(false) }
    var stabilizerBusy by remember { mutableStateOf(false) }
    var chromaBusy by remember { mutableStateOf(false) }
    var chromaKeyColor by remember { mutableStateOf("0x00FF00") }
    var chromaBackground by remember { mutableStateOf("0x101020") }
    var chromaSimilarity by remember { mutableStateOf(0.25f) }
    LaunchedEffect(selected) {
        editingCueIndex = -1
        editingCueText = ""
    }
    val fv = fontsVersion
    val fontLabels = listOf("ڈیفالٹ") + fontDefs.mapIndexed { i, d ->
        d.name + if (getTypeface(context, i + 1) != null) "" else " ⬇"
    }
    val cur = clips.getOrNull(selected)
    LaunchedEffect(cur, watermark, muteAll, transitionIdx) {
        applyPreview(cur)
    }

        // ٹول پینل
        if (activeTool.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 240.dp)
                    .background(Panel)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(activeTool, color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "✖",
                        color = TextMain,
                        fontSize = 18.sp,
                        modifier = Modifier.clickable { activeTool = "" }.padding(4.dp)
                    )
                }

                val clipRequiredTools = setOf(
                    "کاٹیں", "تقسیم", "حذف", "ترجمہ", "سب ٹائٹل فائل", "الٹا چلائیں", "رفتار", "گھمائیں",
                    "کراپ", "فلٹرز", "ایفیکٹس", "فریمز اور بارڈر", "رنگ درست کریں",
                    "روشنی / کنٹراسٹ", "بلر", "شفافیت / بلینڈ", "آواز کی سطح", "ایکولائزر",
                    "شور ہٹائیں", "فیڈ اِن / آؤٹ", "موشن ایفیکٹ", "کی فریم", "فریز فریم",
                    "فلم گرین", "ٹیکسٹ اینیمیشن", "ٹیکسٹ ٹیمپلیٹس", "ٹیکسٹ شامل کریں",
                    "ٹیکسٹ رنگ", "اردو فونٹس", "اسٹیکرز", "ایموجی", "شکلیں",
                    "تصویر اوورلے", "وائس چینجر", "اسٹیبلائزر", "GIF", "اسپلٹ اسکرین",
                    "پکچر اِن پکچر", "بیک گراؤنڈ تبدیلی", "گرین اسکرین"
                )
                if (cur == null && activeTool in clipRequiredTools) {
                    Text(
                        "یہ ٹول استعمال کرنے کے لیے پہلے Media سے کم از کم ایک ویڈیو شامل کریں۔",
                        color = TextDim,
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = { pickVideos() },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent)
                    ) {
                        Text("▣  ویڈیو منتخب کریں", color = TextMain)
                    }
                } else when (activeTool) {
                    "تمام ٹولز" -> {
                        Text(
                            "تمام ایڈیٹنگ ٹولز — دستیاب ٹول منتخب کریں",
                            color = TextDim,
                            fontSize = 12.sp
                        )
                        categories.forEach { category ->
                            Text(
                                "${category.icon}  ${category.label}",
                                color = Gold,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                category.tools.forEach { tool ->
                                    AssistChip(
                                        onClick = {
                                            if (tool.ready) onToolClick(tool)
                                            else toast(tool.hint.ifBlank { "${tool.label}: یہ سہولت ابھی مکمل فعال نہیں" })
                                        },
                                        enabled = true,
                                        label = {
                                            Text(
                                                tool.label + if (tool.ready) "" else " • زیرِ تیاری",
                                                fontSize = 11.sp
                                            )
                                        },
                                        leadingIcon = {
                                            Text(tool.icon, fontSize = 13.sp)
                                        },
                                        colors = AssistChipDefaults.assistChipColors(
                                            containerColor = if (tool.ready) Color(0xFF292344) else Color(0xFF30323A),
                                            labelColor = if (tool.ready) TextMain else TextDim,
                                            leadingIconContentColor = TextMain
                                        )
                                    )
                                }
                            }
                        }
                    }

                    "لیئر" -> {
                        Text(
                            "ویڈیو کے اوپر ٹیکسٹ، اسٹیکر، شکل یا تصویر شامل کریں۔",
                            color = TextDim,
                            fontSize = 12.sp
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Tool("T", "ٹیکسٹ شامل کریں", true),
                                Tool("😍", "اسٹیکرز", true),
                                Tool("🙂", "ایموجی", true),
                                Tool("🔷", "شکلیں", true),
                                Tool("📷", "تصویر اوورلے", true),
                                Tool("✏️", "ڈرائنگ", true),
                                Tool("📰", "نیوز ٹکر", true)
                            ).forEach { tool ->
                                Button(
                                    onClick = { onToolClick(tool) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF302653))
                                ) {
                                    Text("${tool.icon} ${tool.label}", color = TextMain, fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    "تقسیم" -> if (cur != null) {
                        Text(
                            "سفید پلے ہیڈ کو کلپ کے درمیان مطلوبہ مقام پر رکھیں، پھر Split دبائیں۔ دونوں حصے الگ کلپس بن جائیں گے۔",
                            color = TextDim,
                            fontSize = 12.sp
                        )
                        Button(
                            onClick = { splitAtPlayhead() },
                            enabled = clips.isNotEmpty() && exportState == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) { Text("✂️ پلے ہیڈ پر کلپ تقسیم کریں", color = TextMain) }
                    }

                    "حذف" -> if (cur != null) {
                        Text(
                            "منتخب ویڈیو کلپ کو ٹائم لائن اور ایکسپورٹ سے ہٹائیں۔",
                            color = TextDim,
                            fontSize = 12.sp
                        )
                        Button(
                            onClick = { deleteSelected() },
                            enabled = selected in clips.indices && exportState == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E))
                        ) { Text("🗑️ منتخب کلپ حذف کریں", color = TextMain) }
                    }

                    "کاٹیں" -> if (cur != null) {
                        Text(
                            "پلے ہیڈ کو مطلوبہ جگہ پر رکھیں، پھر غیر ضروری حصہ ہٹائیں۔ یا ویڈیو کلپ کے سنہری کنارے کھینچ کر ٹرم کریں۔",
                            color = TextDim,
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SmallAction("پلے ہیڈ سے پہلے حذف") { trimAtPlayhead(true) }
                            SmallAction("پلے ہیڈ کے بعد حذف") { trimAtPlayhead(false) }
                        }
                    }

                    "ترجمہ" -> if (cur != null) {
                        var translationDirection by remember { mutableStateOf("en-ur") }
                        var translationBusy by remember { mutableStateOf(false) }
                        Text("موجودہ سب ٹائٹلز کو انگریزی سے اردو یا اردو سے انگریزی میں ترجمہ کریں۔ پہلی بار زبان کا ماڈل ڈاؤن لوڈ ہوگا؛ انٹرنیٹ درکار ہے۔", color = TextDim, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AssistChip(onClick = { translationDirection = "en-ur" }, label = { Text("English → اردو") })
                            AssistChip(onClick = { translationDirection = "ur-en" }, label = { Text("اردو → English") })
                        }
                        Text("ترجمہ کے لیے سب ٹائٹلز: ${cur.subtitles.size}", color = TextMain, fontSize = 11.sp)
                        Button(
                            onClick = {
                                if (!translationBusy && cur.subtitles.isNotEmpty()) {
                                    translationBusy = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            translateSubtitleCues(context, cur.subtitles, translationDirection)
                                        }
                                        translationBusy = false
                                        if (result != null) {
                                            updateClip(cur.copy(subtitles = result))
                                            toast("سب ٹائٹلز کا ترجمہ مکمل ہو گیا")
                                        } else toast("ترجمہ نہیں ہو سکا؛ انٹرنیٹ یا زبان کے ماڈل کی دستیابی چیک کریں")
                                    }
                                } else if (cur.subtitles.isEmpty()) toast("پہلے SRT فائل درآمد کریں یا سب ٹائٹلز شامل کریں")
                            },
                            enabled = !translationBusy && cur.subtitles.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) { Text(if (translationBusy) "ترجمہ جاری ہے..." else "🌐 سب ٹائٹلز ترجمہ کریں", color = TextMain) }
                    }

                    "سب ٹائٹل فائل" -> if (cur != null) {
                        Text("SRT سب ٹائٹل فائل منتخب کریں۔ اوقات منتخب کلپ کے آغاز سے شمار ہوں گے۔", color = TextDim, fontSize = 11.sp)
                        Button(
                            onClick = { subtitlePicker.launch("text/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) { Text("📄 SRT فائل درآمد کریں", color = TextMain) }
                        Text("موجودہ سب ٹائٹلز: ${cur.subtitles.size}", color = TextMain, fontSize = 12.sp)
                        if (cur.subtitles.isNotEmpty()) {
                            SmallAction("🗑️ تمام سب ٹائٹلز ہٹائیں") {
                                updateClip(cur.copy(subtitles = emptyList()))
                            }
                            Text("انفرادی سب ٹائٹل ہٹانے کے لیے اس کے سامنے × دبائیں:", color = TextDim, fontSize = 11.sp)
                            cur.subtitles.forEachIndexed { cueIndex, cue ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(0xFF252044))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            "${formatTime(cue.startMs)} – ${formatTime(cue.endMs)}",
                                            color = Gold,
                                            fontSize = 10.sp
                                        )
                                        Text(
                                            cue.text,
                                            color = TextMain,
                                            fontSize = 12.sp,
                                            maxLines = 2
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            editingCueIndex = cueIndex
                                            editingCueText = cue.text
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                    ) {
                                        Text("✏️ ترمیم", color = Gold, fontSize = 11.sp)
                                    }
                                    Text(
                                        "×",
                                        color = Color(0xFFFF8A80),
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.clickable {
                                            val remaining = cur.subtitles.filterIndexed { index, _ -> index != cueIndex }
                                            updateClip(cur.copy(subtitles = remaining))
                                            when {
                                                editingCueIndex == cueIndex -> editingCueIndex = -1
                                                editingCueIndex > cueIndex -> editingCueIndex -= 1
                                            }
                                        }.padding(horizontal = 6.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SmallAction("◀ 0.5 سیکنڈ") {
                                        val shifted = shiftSubtitleCue(cue, -500L, cur.outDur)
                                        if (shifted == null) {
                                            toast("سب ٹائٹل کا دورانیہ کلپ کی حد میں درست نہیں")
                                        } else {
                                            val updated = cur.subtitles.mapIndexed { index, existing ->
                                                if (index == cueIndex) shifted else existing
                                            }.sortedBy { it.startMs }
                                            updateClip(cur.copy(subtitles = updated))
                                        }
                                    }
                                    SmallAction("0.5 سیکنڈ ▶") {
                                        val shifted = shiftSubtitleCue(cue, 500L, cur.outDur)
                                        if (shifted == null) {
                                            toast("سب ٹائٹل کا دورانیہ کلپ کی حد میں درست نہیں")
                                        } else {
                                            val updated = cur.subtitles.mapIndexed { index, existing ->
                                                if (index == cueIndex) shifted else existing
                                            }.sortedBy { it.startMs }
                                            updateClip(cur.copy(subtitles = updated))
                                        }
                                    }
                                }
                            }
                            if (editingCueIndex in cur.subtitles.indices) {
                                AlertDialog(
                                    onDismissRequest = { editingCueIndex = -1 },
                                    title = { Text("سب ٹائٹل میں ترمیم", color = TextMain) },
                                    text = {
                                        OutlinedTextField(
                                            value = editingCueText,
                                            onValueChange = { editingCueText = it },
                                            label = { Text("سب ٹائٹل کا متن") },
                                            minLines = 2,
                                            maxLines = 4
                                        )
                                    },
                                    confirmButton = {
                                        TextButton(
                                            enabled = editingCueText.isNotBlank(),
                                            onClick = {
                                                val updated = cur.subtitles.mapIndexed { index, existing ->
                                                    if (index == editingCueIndex) existing.copy(text = editingCueText.trim())
                                                    else existing
                                                }
                                                updateClip(cur.copy(subtitles = updated))
                                                editingCueIndex = -1
                                            }
                                        ) { Text("محفوظ کریں") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { editingCueIndex = -1 }) { Text("منسوخ") }
                                    },
                                    containerColor = Panel
                                )
                            }
                        }
                    }

                    "الٹا چلائیں" -> if (cur != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("ویڈیو الٹی چلائیں", color = TextMain, fontSize = 13.sp)
                                Text(
                                    "ریورس حتمی ایکسپورٹ میں لگے گا؛ 30 سیکنڈ تک فی کلپ۔ اصل کلپ کی آواز شامل نہیں ہوگی۔",
                                    color = TextDim,
                                    fontSize = 10.sp
                                )
                            }
                            Switch(
                                checked = cur.reverse,
                                onCheckedChange = { enabled ->
                                    setReverseSelected(enabled)
                                    toast(if (enabled) "ریورس ایکسپورٹ کے لیے آن" else "ریورس بند")
                                }
                            )
                        }
                    }

                    "رفتار" -> if (cur != null) {
                        ChipRow(speedNames, speedValues.indexOf(cur.speed).coerceAtLeast(0)) {
                            updateClip(cur.copy(speed = speedValues[it]))
                            exoPlayer.setPlaybackSpeed(speedValues[it])
                        }
                    }

                    "گھمائیں" -> if (cur != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { updateClip(cur.copy(rotation = (cur.rotation + 90) % 360)) },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                Text("↻ 90° گھمائیں", color = TextMain)
                            }
                            Text("موجودہ: ${cur.rotation}°", color = TextDim, fontSize = 13.sp)
                        }
                    }

                    "کراپ" -> if (cur != null) {
                        ChipRow(cropNames, cur.cropIdx) { updateClip(cur.copy(cropIdx = it)) }
                    }

                    "فلٹرز" -> if (cur != null) {
                        ChipRow(filterNames, cur.filterIdx) { updateClip(cur.copy(filterIdx = it)) }
                    }

                    "ایفیکٹس" -> if (cur != null) {
                        ChipRow(lookNames, cur.lookIdx) { updateClip(cur.copy(lookIdx = it)) }
                    }

                    "فریمز اور بارڈر" -> if (cur != null) {
                        ChipRow(frameNames, cur.frameIdx) { updateClip(cur.copy(frameIdx = it)) }
                        Text("فریم ایکسپورٹ شدہ ویڈیو میں نظر آئے گا", color = TextDim, fontSize = 11.sp)
                    }

                    "رنگ درست کریں", "روشنی / کنٹراسٹ" -> if (cur != null) {
                        LabeledSlider(
                            "روشنی",
                            cur.brightness,
                            -0.5f..0.5f,
                            { clips[selected] = cur.copy(brightness = it) },
                            { applyPreview(clips[selected]) }
                        )
                        LabeledSlider(
                            "کنٹراسٹ",
                            cur.contrast,
                            -0.5f..0.5f,
                            { clips[selected] = cur.copy(contrast = it) },
                            { applyPreview(clips[selected]) }
                        )
                        LabeledSlider(
                            "رنگوں کی شدت",
                            cur.saturation,
                            -100f..100f,
                            { clips[selected] = cur.copy(saturation = it) },
                            { applyPreview(clips[selected]) }
                        )
                        SmallAction("↺ ری سیٹ") {
                            updateClip(cur.copy(brightness = 0f, contrast = 0f, saturation = 0f))
                        }
                    }

                    "بلر" -> if (cur != null) {
                        LabeledSlider(
                            "بلر کی شدت: ${cur.blurSigma.toInt()}",
                            cur.blurSigma,
                            0f..24f,
                            { clips[selected] = cur.copy(blurSigma = it) },
                            { applyPreview(clips[selected]) }
                        )
                        SmallAction("↺ بلر ختم کریں") {
                            clips[selected] = cur.copy(blurSigma = 0f)
                            applyPreview(clips[selected])
                        }
                        Text("Gaussian Blur ویڈیو کے پریویو اور ایکسپورٹ دونوں پر لاگو ہوگا۔ زیادہ شدت سے تصویر نرم اور دھندلی ہوگی۔", color = TextDim, fontSize = 11.sp)
                    }

                    "شفافیت / بلینڈ" -> if (cur != null) {
                        LabeledSlider(
                            "شفافیت: ${(cur.opacity * 100).toInt()}%",
                            cur.opacity,
                            0.1f..1f,
                            { clips[selected] = cur.copy(opacity = it) },
                            {}
                        )
                        ChipRow(listOf("سیاہ پس منظر", "سفید پس منظر"), if (cur.fadeWhite) 1 else 0) {
                            clips[selected] = cur.copy(fadeWhite = it == 1)
                        }
                        Text("اثر ایکسپورٹ شدہ ویڈیو میں نظر آئے گا", color = TextDim, fontSize = 11.sp)
                    }

                    "آواز کی سطح" -> if (cur != null) {
                        LabeledSlider(
                            "آواز: ${(cur.volume * 100).toInt()}%",
                            cur.volume,
                            0f..2f,
                            { clips[selected] = cur.copy(volume = it) },
                            {}
                        )
                        SmallAction("↺ ری سیٹ") { clips[selected] = cur.copy(volume = 1f) }
                    }

                    "ایکولائزر" -> if (cur != null) {
                        ChipRow(eqNames, cur.eqIdx) { clips[selected] = cur.copy(eqIdx = it) }
                    }

                    "شور ہٹائیں" -> if (cur != null) {
                        ChipRow(gateNames, cur.gateIdx) { clips[selected] = cur.copy(gateIdx = it) }
                        Text("خاموش وقفوں کا ہلکا شور کم کرتا ہے", color = TextDim, fontSize = 11.sp)
                    }

                    "فیڈ اِن / آؤٹ" -> if (cur != null) {
                        Text("فیڈ اِن (شروع میں)", color = TextDim, fontSize = 12.sp)
                        ChipRow(fadeNames, cur.fadeInIdx) { clips[selected] = cur.copy(fadeInIdx = it) }
                        Text("فیڈ آؤٹ (آخر میں)", color = TextDim, fontSize = 12.sp)
                        ChipRow(fadeNames, cur.fadeOutIdx) { clips[selected] = cur.copy(fadeOutIdx = it) }
                        ChipRow(listOf("سیاہ", "سفید"), if (cur.fadeWhite) 1 else 0) {
                            clips[selected] = cur.copy(fadeWhite = it == 1)
                        }
                    }

                    "ٹرانزیشنز" -> {
                        ChipRow(transitionNames, transitionIdx) { transitionIdx = it }
                        Text("ہر ویڈیو کے شروع اور آخر میں فیڈ لگے گا", color = TextDim, fontSize = 11.sp)
                    }

                    "موشن ایفیکٹ" -> if (cur != null) {
                        ChipRow(motionNames, cur.motionIdx) { clips[selected] = cur.copy(motionIdx = it) }
                    }

                    "کی فریم" -> if (cur != null) {
                        Text("کلپ کے آغاز اور اختتام پر زوم اور افقی حرکت مقرر کریں۔ تبدیلی پریویو اور ایکسپورٹ دونوں میں شامل ہوگی۔", color = TextDim, fontSize = 11.sp)
                        ChipRow(listOf("بند", "آن"), if (cur.keyframeEnabled) 1 else 0) {
                            updateClip(cur.copy(keyframeEnabled = it == 1))
                        }
                        LabeledSlider("ابتدائی زوم", cur.keyframeStartScale, 1f..2f,
                            { updateClip(cur.copy(keyframeStartScale = it)) },
                            { applyPreview(clips[selected]) })
                        LabeledSlider("آخری زوم", cur.keyframeEndScale, 1f..2f,
                            { updateClip(cur.copy(keyframeEndScale = it)) },
                            { applyPreview(clips[selected]) })
                        LabeledSlider("ابتدائی افقی پوزیشن", cur.keyframeStartX, -0.5f..0.5f,
                            { updateClip(cur.copy(keyframeStartX = it)) },
                            { applyPreview(clips[selected]) })
                        LabeledSlider("آخری افقی پوزیشن", cur.keyframeEndX, -0.5f..0.5f,
                            { updateClip(cur.copy(keyframeEndX = it)) },
                            { applyPreview(clips[selected]) })
                    }

                    "فریز فریم" -> if (cur != null) {
                        Text("سفید پلے ہیڈ کو ویڈیو کے اس مقام پر رکھیں جہاں تصویر روکنی ہے، پھر فریم محفوظ کریں۔", color = TextDim, fontSize = 11.sp)
                        Button(
                            onClick = { freezeFrameAtPlayhead() },
                            enabled = !loading && exportState == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("❄️ موجودہ مقام پر فریز فریم بنائیں", color = TextMain) }
                        Text("فریز فریم کی مدت", color = TextDim, fontSize = 12.sp)
                        val durationOptions = listOf(500L, 1000L, 2000L, 3000L)
                        ChipRow(listOf("0.5 سیکنڈ", "1 سیکنڈ", "2 سیکنڈ", "3 سیکنڈ"),
                            durationOptions.indexOf(cur.freezeFrameDurationMs).coerceAtLeast(0)) { index ->
                            updateClip(cur.copy(freezeFrameDurationMs = durationOptions[index]))
                        }
                        if (cur.freezeFrameUri != null) {
                            Text("✅ فریز فریم منتخب ہے — ${cur.freezeFrameAtMs}ms پر", color = TextDim, fontSize = 11.sp)
                            SmallAction("🗑️ فریز فریم ہٹائیں") {
                                updateClip(cur.copy(freezeFrameUri = null, freezeFrameAtMs = 0L))
                            }
                        }
                        Text("یہ اثر پریویو اور ایکسپورٹ دونوں میں شامل ہوگا۔", color = TextDim, fontSize = 11.sp)
                    }

                    "فلم گرین" -> if (cur != null) {
                        ChipRow(listOf("بند", "آن"), if (cur.grain) 1 else 0) {
                            updateClip(cur.copy(grain = it == 1))
                        }
                        Text("گرین 1080p تک کی ویڈیو پر لگتا ہے", color = TextDim, fontSize = 11.sp)
                    }

                    "ٹیکسٹ اینیمیشن" -> if (cur != null) {
                        ChipRow(animNames, cur.textAnimIdx) { clips[selected] = cur.copy(textAnimIdx = it) }
                        Text("پہلے ٹیکسٹ شامل کریں میں متن لکھیں", color = TextDim, fontSize = 11.sp)
                    }

                    "ٹیکسٹ ٹیمپلیٹس" -> if (cur != null) {
                        ChipRow(templateNames, templateNames.indexOf(cur.text)) {
                            clips[selected] = cur.copy(
                                text = templateNames[it],
                                textColorIdx = 1,
                                textPos = 1
                            )
                        }
                    }

                    "ٹیکسٹ شامل کریں", "ٹیکسٹ رنگ", "اردو فونٹس" -> if (cur != null) {
                        OutlinedTextField(
                            value = cur.text,
                            onValueChange = { updateClip(cur.copy(text = it)) },
                            label = { Text("یہاں متن لکھیں", color = TextDim) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Gold,
                                unfocusedBorderColor = TextDim,
                                cursorColor = Gold,
                                focusedTextColor = TextMain,
                                unfocusedTextColor = TextMain
                            )
                        )
                        Text("فونٹ", color = TextDim, fontSize = 12.sp)
                        ChipRow(fontLabels, cur.fontIdx) { idx ->
                            if (idx == 0 || getTypeface(context, idx) != null) {
                                clips[selected] = cur.copy(fontIdx = idx)
                            } else {
                                toast("پہلے فونٹس ڈاؤن لوڈ کریں")
                            }
                        }
                        AndroidView(
                            factory = { ctx -> TextView(ctx) },
                            update = { tv ->
                                val refresh = fv
                                tv.text = if (cur.text.isNotBlank()) cur.text else "راہگیر ویڈیو ایڈیٹر"
                                tv.textSize = 24f
                                tv.setTextColor(colorValues[cur.textColorIdx])
                                tv.typeface = getTypeface(context, cur.fontIdx) ?: Typeface.DEFAULT
                                tv.setPadding(0, 8, 0, 8)
                                if (refresh < 0) tv.text = ""
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { downloadFonts() },
                                enabled = !downloadingFonts,
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                Text("⬇️ اردو فونٹس ڈاؤن لوڈ", color = TextMain, fontSize = 12.sp)
                            }
                            Text(fontMsg, color = TextDim, fontSize = 11.sp)
                        }
                        Text("جگہ", color = TextDim, fontSize = 12.sp)
                        ChipRow(textPosNames, cur.textPos) { clips[selected] = cur.copy(textPos = it) }
                        Text("رنگ", color = TextDim, fontSize = 12.sp)
                        ChipRow(colorNames, cur.textColorIdx) { clips[selected] = cur.copy(textColorIdx = it) }
                        Text("متن ایکسپورٹ شدہ ویڈیو میں نظر آئے گا", color = TextDim, fontSize = 11.sp)
                    }

                    "اسٹیکرز", "ایموجی" -> if (cur != null) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            emojis.forEach { e ->
                                Text(
                                    e,
                                    fontSize = 26.sp,
                                    color = TextMain,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (cur.sticker == e) Accent else Color(0xFF2A2450))
                                        .clickable { updateClip(cur.copy(sticker = e)) }
                                        .padding(8.dp)
                                )
                            }
                        }
                        ChipRow(cornerNames, cur.stickerPos) { updateClip(cur.copy(stickerPos = it)) }
                        SmallAction("🗑️ اسٹیکر ہٹائیں") { updateClip(cur.copy(sticker = "")) }
                    }

                    "شکلیں" -> if (cur != null) {
                        ChipRow(shapeSymbols, shapeSymbols.indexOf(cur.shape)) {
                            updateClip(cur.copy(shape = shapeSymbols[it]))
                        }
                        ChipRow(colorNames, cur.shapeColorIdx) { updateClip(cur.copy(shapeColorIdx = it)) }
                        ChipRow(cornerNames, cur.shapePos) { updateClip(cur.copy(shapePos = it)) }
                        SmallAction("🗑️ شکل ہٹائیں") { updateClip(cur.copy(shape = "")) }
                    }

                    "تصویر اوورلے" -> if (cur != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                Text("🖼️ تصویر چنیں", color = TextMain)
                            }
                            if (cur.overlayUri != null) {
                                SmallAction("🗑️ ہٹائیں") { clips[selected] = cur.copy(overlayUri = null) }
                            }
                        }
                        ChipRow(cornerNames, cur.imagePos) { clips[selected] = cur.copy(imagePos = it) }
                        if (cur.overlayUri != null) {
                            LabeledSlider(
                                "تصویر کا سائز: \${(cur.overlayScale * 100).toInt()}%",
                                cur.overlayScale,
                                0.2f..2.5f,
                                { clips[selected] = cur.copy(overlayScale = it) },
                                {}
                            )
                            LabeledSlider(
                                "تصویر کی شفافیت: \${(cur.overlayOpacity * 100).toInt()}%",
                                cur.overlayOpacity,
                                0f..1f,
                                { clips[selected] = cur.copy(overlayOpacity = it) },
                                {}
                            )
                            Text("تصویر کو ویڈیو کے اوپر چھوٹا بڑا کریں اور اس کی شفافیت مقرر کریں۔", color = TextDim, fontSize = 11.sp)
                        }
                    }

                    "وائس چینجر" -> if (cur != null) {
                        ChipRow(pitchNames, cur.pitchIdx) { clips[selected] = cur.copy(pitchIdx = it) }
                    }

                    "سائز / ریشو" -> {
                        ChipRow(aspectNames, aspectIdx) { aspectIdx = it }
                        Text("یہ ایکسپورٹ شدہ ویڈیو کا سائز ہے", color = TextDim, fontSize = 11.sp)
                    }

                    "موسیقی" -> {
                        Text(
                            if (musicUri != null) "✅ موسیقی منتخب ہے" else "ابھی کوئی موسیقی نہیں چنی",
                            color = TextMain,
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { musicPicker.launch(arrayOf("audio/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) {
                                Text("🎵 گانا / آڈیو چنیں", color = TextMain)
                            }
                            if (musicUri != null) {
                                SmallAction("🗑️ ہٹائیں") { musicUri = null; musicOffsetMs = 0L; musicFadeInMs = 0; musicFadeOutMs = 0 }
                            }
                        }
                        if (musicUri != null) {
                            LabeledSlider(
                                "موسیقی کی آواز ${(musicVolume * 100).toInt()}%",
                                musicVolume,
                                0f..1.5f,
                                { musicVolume = it },
                                {}
                            )
                            val maxMusicOffset = totalTrimmed().coerceAtLeast(0L)
                            musicOffsetMs = musicOffsetMs.coerceIn(0L, maxMusicOffset)
                            LabeledSlider(
                                "ٹائم لائن میں موسیقی کا آغاز: ${(musicOffsetMs / 1000f).let { String.format("%.1f", it) }} سیکنڈ",
                                musicOffsetMs.toFloat(),
                                0f..maxMusicOffset.toFloat().coerceAtLeast(1f),
                                { musicOffsetMs = it.toLong().coerceIn(0L, maxMusicOffset) },
                                {}
                            )
                            SmallAction("⏮ موسیقی شروع میں لائیں") { musicOffsetMs = 0L }
                            LabeledSlider(
                                "موسیقی آہستہ شروع ہو: ${String.format("%.1f", musicFadeInMs / 1000f)} سیکنڈ",
                                musicFadeInMs.toFloat(),
                                0f..10000f,
                                { musicFadeInMs = it.toInt().coerceIn(0, 10000) },
                                {}
                            )
                            LabeledSlider(
                                "موسیقی آہستہ ختم ہو: ${String.format("%.1f", musicFadeOutMs / 1000f)} سیکنڈ",
                                musicFadeOutMs.toFloat(),
                                0f..10000f,
                                { musicFadeOutMs = it.toInt().coerceIn(0, 10000) },
                                {}
                            )
                            SmallAction("↺ موسیقی فِیڈ ری سیٹ") {
                                musicFadeInMs = 0
                                musicFadeOutMs = 0
                            }
                            Text("اصل ویڈیو کی آواز سے الگ موسیقی کی سطح اور آغاز/اختتام کا نرم فیڈ کنٹرول کریں۔", color = TextDim, fontSize = 11.sp)
                        }
                    }

                    "ساؤنڈ ایفیکٹس" -> {
                        Text(
                            if (soundEffectUri != null) "✅ ساؤنڈ ایفیکٹ منتخب ہے" else "ویڈیو میں کلک، دروازے یا دیگر مختصر صوتی اثرات شامل کریں۔",
                            color = TextMain,
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { musicPicker.launch(arrayOf("audio/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                            ) { Text("🔊 ساؤنڈ ایفیکٹ چنیں", color = TextMain) }
                            if (soundEffectUri != null) {
                                SmallAction("🗑️ ہٹائیں") {
                                    soundEffectUri = null
                                    soundEffectOffsetMs = 0L
                                }
                            }
                        }
                        if (soundEffectUri != null) {
                            LabeledSlider(
                                "ساؤنڈ ایفیکٹ کی آواز ${(soundEffectVolume * 100).toInt()}%",
                                soundEffectVolume,
                                0f..1.5f,
                                { soundEffectVolume = it },
                                {}
                            )
                            val maxEffectOffset = totalTrimmed().coerceAtLeast(0L)
                            soundEffectOffsetMs = soundEffectOffsetMs.coerceIn(0L, maxEffectOffset)
                            LabeledSlider(
                                "ٹائم لائن میں آغاز: ${(soundEffectOffsetMs / 1000f).let { String.format("%.1f", it) }} سیکنڈ",
                                soundEffectOffsetMs.toFloat(),
                                0f..maxEffectOffset.toFloat().coerceAtLeast(1f),
                                { soundEffectOffsetMs = it.toLong().coerceIn(0L, maxEffectOffset) },
                                {}
                            )
                            SmallAction("⏮ پلے ہیڈ کے آغاز پر لائیں") { soundEffectOffsetMs = 0L }
                            Text("فیڈ اِن", color = TextDim, fontSize = 11.sp)
                            ChipRow(fadeNames, fadeMs.indexOf(soundEffectFadeInMs).coerceAtLeast(0)) { soundEffectFadeInMs = fadeMs[it] }
                            Text("فیڈ آؤٹ", color = TextDim, fontSize = 11.sp)
                            ChipRow(fadeNames, fadeMs.indexOf(soundEffectFadeOutMs).coerceAtLeast(0)) { soundEffectFadeOutMs = fadeMs[it] }
                            SmallAction("↺ ساؤنڈ ایفیکٹ فیڈ ری سیٹ") { soundEffectFadeInMs = 0; soundEffectFadeOutMs = 0 }
                            Text("یہ آڈیو ویڈیو کی اصل آواز، موسیقی اور وائس اوور کے ساتھ الگ ٹریک پر مکس ہوگی۔", color = TextDim, fontSize = 11.sp)
                        }
                    }

                    "وائس اوور" -> {
                        Text(
                            if (voiceoverUri != null) "✅ وائس اوور ٹریک منتخب ہے" else "اپنی ریکارڈ کی ہوئی آواز یا وائس میمو درآمد کریں۔",
                            color = TextMain,
                            fontSize = 13.sp
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (isRecordingVoiceover) stopVoiceoverRecording()
                                    else recordAudioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Accent)
                             ) { Text(if (isRecordingVoiceover) "⏹ ریکارڈنگ بند کریں" else "🎙 آواز ریکارڈ کریں", color = TextMain) }
                            Button(
                                onClick = { voiceoverPicker.launch(arrayOf("audio/*")) },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2A2450))
                            ) { Text("فائل درآمد", color = TextMain) }
                            if (voiceoverUri != null) {
                                SmallAction("🗑️ ہٹائیں") { voiceoverUri = null; voiceoverOffsetMs = 0L; voiceoverFadeInMs = 0; voiceoverFadeOutMs = 0 }
                            }
                        }
                        if (isRecordingVoiceover) {
                            Text("🔴 آپ کی آواز ریکارڈ ہو رہی ہے۔ مکمل ہونے پر ریکارڈنگ بند کریں۔", color = Gold, fontSize = 12.sp)
                        }
                        if (voiceoverUri != null) {
                            LabeledSlider(
                                "وائس اوور کی آواز ${(voiceoverVolume * 100).toInt()}%",
                                voiceoverVolume,
                                0f..1.5f,
                                { voiceoverVolume = it },
                                {}
                            )
                            val maxOffset = totalTrimmed().coerceAtLeast(0L)
                            voiceoverOffsetMs = voiceoverOffsetMs.coerceIn(0L, maxOffset)
                            LabeledSlider(
                                "ٹائم لائن میں آغاز: ${(voiceoverOffsetMs / 1000f).toInt()} سیکنڈ",
                                voiceoverOffsetMs.toFloat(),
                                0f..maxOffset.toFloat().coerceAtLeast(1f),
                                { voiceoverOffsetMs = it.toLong().coerceIn(0L, maxOffset) },
                                {}
                            )
                            SmallAction("⏮ شروع پر لائیں") { voiceoverOffsetMs = 0L }
                            LabeledSlider(
                                "آواز آہستہ شروع ہو: ${(voiceoverFadeInMs / 1000f).let { String.format("%.1f", it) }} سیکنڈ",
                                voiceoverFadeInMs.toFloat(),
                                0f..10000f,
                                { voiceoverFadeInMs = it.toInt().coerceIn(0, 10000) },
                                {}
                            )
                            LabeledSlider(
                                "آواز آہستہ ختم ہو: ${(voiceoverFadeOutMs / 1000f).let { String.format("%.1f", it) }} سیکنڈ",
                                voiceoverFadeOutMs.toFloat(),
                                0f..10000f,
                                { voiceoverFadeOutMs = it.toInt().coerceIn(0, 10000) },
                                {}
                            )
                            SmallAction("↺ فِیڈ ری سیٹ") {
                                voiceoverFadeInMs = 0
                                voiceoverFadeOutMs = 0
                            }
                            Text("وائس اوور ٹائم لائن میں منتخب مقام سے شروع ہوگا؛ پراجیکٹ محفوظ کرنے پر اس کی پوزیشن بھی محفوظ رہے گی۔", color = TextDim, fontSize = 11.sp)
                        }
                    }

                    "اسٹیبلائزر" -> if (cur != null) {
                        Text(
                            "یہ ٹول منتخب کلپ کی ہلچل کم کرنے کے لیے موشن اینالیسس کے ساتھ ویڈیو کو دوبارہ پروسیس کرے گا۔ اصل کلپ کی جگہ نئی مستحکم کاپی استعمال ہوگی؛ اصل فائل حذف نہیں ہوگی۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = {
                                if (!stabilizerBusy) {
                                    stabilizerBusy = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            stabilizeClip(context, cur)
                                        }
                                        stabilizerBusy = false
                                        if (result != null) {
                                            updateClip(result)
                                            toast("ویڈیو اسٹیبلائز ہو گئی؛ نئی کلپ محفوظ ہے")
                                        } else {
                                            toast("اسٹیبلائزیشن ناکام؛ ویڈیو فارمیٹ یا اسٹوریج چیک کریں")
                                        }
                                    }
                                }
                            },
                            enabled = !stabilizerBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Text(if (stabilizerBusy) "ویڈیو مستحکم ہو رہی ہے..." else "📹 اسٹیبلائز کریں", color = TextMain)
                        }
                    }

                    "GIF" -> if (cur != null) {
                        Text(
                            "منتخب ویڈیو کلپ کا لوپنگ GIF بنائیں۔ فائل Pictures/RAHGEER میں محفوظ ہوگی۔ بہتر رفتار اور کم فائل سائز کے لیے 480px اور 12 فریم فی سیکنڈ استعمال ہوں گے۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = {
                                if (!gifBusy) {
                                    gifBusy = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            exportClipAsGif(context, cur)
                                        }
                                        gifBusy = false
                                        if (result != null) {
                                            toast("GIF تیار ہو گئی اور Pictures/RAHGEER میں محفوظ ہے")
                                        } else {
                                            toast("GIF نہیں بن سکی؛ ویڈیو فائل، اسٹوریج اور خالی جگہ چیک کریں")
                                        }
                                    }
                                }
                            },
                            enabled = !gifBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Text(if (gifBusy) "GIF بن رہی ہے..." else "🎬 GIF بنائیں", color = TextMain)
                        }
                    }

                    "اسپلٹ اسکرین", "پکچر اِن پکچر" -> if (cur != null) {
                        Text(
                            if (activeTool == "اسپلٹ اسکرین")
                                "دوسری ویڈیو منتخب کریں؛ دونوں ویڈیوز برابر حصوں میں ساتھ دکھائی جائیں گی۔"
                            else
                                "دوسری ویڈیو منتخب کریں؛ وہ مرکزی ویڈیو کے نیچے دائیں جانب چھوٹی ونڈو میں نظر آئے گی۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = { videoOverlayPicker.launch("video/*") },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Text(
                                if (activeTool == "اسپلٹ اسکرین") "🎞️ دوسری ویڈیو منتخب کریں" else "🖼️ PIP ویڈیو منتخب کریں",
                                color = TextMain
                            )
                        }
                    }

                    "بیک گراؤنڈ تبدیلی" -> if (cur != null) {
                        Text(
                            "اپنی گیلری سے تصویر منتخب کریں۔ ایپ سبز پردے کو ہٹا کر منتخب تصویر کو ویڈیو کے پس منظر میں لگائے گی۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                        Button(
                            onClick = {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Text("🖼️ پس منظر کی تصویر منتخب کریں", color = TextMain)
                        }
                    }

                    "گرین اسکرین" -> if (cur != null) {
                        Text(
                            "ویڈیو میں سبز یا نیلا رنگ شفاف کرکے اپنی پسند کا سادہ پس منظر لگائیں۔ صاف نتیجے کے لیے موضوع کے کناروں پر مناسب روشنی رکھیں۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                        Text("ہٹانے والا رنگ", color = Gold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AssistChip(onClick = { chromaKeyColor = "0x00FF00" }, label = { Text("سبز") })
                            AssistChip(onClick = { chromaKeyColor = "0x0000FF" }, label = { Text("نیلا") })
                        }
                        Text("نیا پس منظر", color = Gold, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                "0x101020" to "ڈارک",
                                "0xFFFFFF" to "سفید",
                                "0x2563EB" to "نیلا",
                                "0x16A34A" to "سبز",
                                "0xF59E0B" to "سنہری"
                            ).forEach { (value, label) ->
                                AssistChip(
                                    onClick = { chromaBackground = value },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Text("رنگ ہٹانے کی حساسیت: ${(chromaSimilarity * 100).toInt()}%", color = TextMain, fontSize = 11.sp)
                        Slider(
                            value = chromaSimilarity,
                            onValueChange = { chromaSimilarity = it },
                            valueRange = 0.08f..0.55f
                        )
                        Button(
                            onClick = {
                                if (!chromaBusy) {
                                    chromaBusy = true
                                    scope.launch {
                                        val result = withContext(Dispatchers.IO) {
                                            applyChromaKey(context, cur, chromaKeyColor, chromaBackground, chromaSimilarity)
                                        }
                                        chromaBusy = false
                                        if (result != null) {
                                            updateClip(result)
                                            toast("گرین اسکرین مکمل؛ نئی ویڈیو کلپ تیار ہے")
                                        } else {
                                            toast("گرین اسکرین پروسیس نہیں ہو سکی؛ ویڈیو اور اسٹوریج چیک کریں")
                                        }
                                    }
                                }
                            },
                            enabled = !chromaBusy,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent)
                        ) {
                            Text(if (chromaBusy) "ویڈیو پروسیس ہو رہی ہے..." else "🟩 گرین اسکرین لگائیں", color = TextMain)
                        }
                    }

                    "انٹرفیس سیٹنگ" -> {
                        Text("یہ ترتیبات صرف ایپ کے دکھائی دینے والے لےآؤٹ کو بدلتی ہیں۔ آپ کے ویڈیو، آڈیو، ٹائم لائن اور محفوظ شدہ پروجیکٹس متاثر نہیں ہوں گے۔", color = TextDim, fontSize = 12.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("کمپیکٹ انٹرفیس", color = TextMain, fontWeight = FontWeight.Bold)
                                Text("کم جگہ میں زیادہ ٹولز دکھائیں", color = TextDim, fontSize = 11.sp)
                            }
                            Switch(checked = interfaceCompact, onCheckedChange = { updateInterfaceCompact(it) })
                        }
                        Text(if (interfaceCompact) "کمپیکٹ لےآؤٹ فعال ہے۔" else "حوالہ تصویر والا کشادہ لےآؤٹ فعال ہے۔", color = Gold, fontSize = 11.sp)
                    }

                    "ایکسپورٹ سیٹنگ" -> {
                        SettingRow("ریزولوشن", listOf("720p", "1080p", "4K"), resolution) { resolution = it }
                        SettingRow("فریم ریٹ", listOf("24", "30", "60"), fps) { fps = it }
                        SettingRow("کوالٹی", listOf("کم", "درمیانہ", "اعلیٰ"), quality) { quality = it }
                        Button(
                            onClick = { startExport() },
                            enabled = clips.isNotEmpty() && exportState == 0,
                            colors = ButtonDefaults.buttonColors(containerColor = Accent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (clips.size > 1) "${clips.size} ویڈیوز جوڑ کر ایکسپورٹ کریں"
                                else "ویڈیو ایکسپورٹ کریں",
                                color = TextMain
                            )
                        }
                        Text(
                            "ریزولوشن اور کوالٹی کے مطابق ایکسپورٹ بٹریٹ خودکار منتخب ہوتا ہے۔ 24/30/60 کا انتخاب بٹریٹ کو بھی بہتر بناتا ہے؛ اصل فریم ریٹ سورس اور ڈیوائس انکوڈر کی صلاحیت کے مطابق رہتا ہے۔ شیئر کے بٹن ایکسپورٹ کے بعد کام کرتے ہیں۔",
                            color = TextDim,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

    }
}
