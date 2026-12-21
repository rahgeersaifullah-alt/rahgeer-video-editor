@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, UnstableApi::class)

package com.rahgeer.videoeditor

import android.os.Bundle
import android.content.pm.ActivityInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Bg)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(modifier = Modifier.fillMaxSize(), color = Bg) {
                        EditorScreen()
                    }
                }
            }
        }
    }
}

@Composable
fun EditorScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    val ed = remember { EditorCtx(context, scope) }
    ed.density = density

    ed.picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris -> ed.onVideosPicked(uris) }
    ed.videoOverlayPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> ed.onVideoOverlayPicked(uri) }

    ed.imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> ed.onImagePicked(uri) }
    ed.musicPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> ed.onMusicPicked(uri) }
    ed.subtitlePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri -> ed.onSubtitlePicked(uri) }
    ed.recordAudioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) ed.startVoiceoverRecording() else ed.toast("وائس اوور کے لیے مائیک کی اجازت ضروری ہے")
    }
    ed.voiceoverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> ed.onVoiceoverPicked(uri) }

    EditorEffects(ed)

    BoxWithConstraints(modifier = Modifier.fillMaxSize().background(Bg)) {
        val wideEditor = maxWidth >= 480.dp
        if (wideEditor) {
            // Match the supplied KineMaster-style reference: left tool rail,
            // preview in the center, circular tool wheel at right, timeline
            // below the work area, and the editing strip along the bottom.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B0E17))
                ) {
                    TopBar(ed)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(Color(0xFF0B0E17))
                    ) {
                        // Reference layout: fixed tool rail, preview + radial hub above,
                        // and a full-width multi-track timeline beneath both work areas.
                        EditorSideRail(ed, Modifier.width(if (ed.interfaceCompact) 68.dp else 84.dp).fillMaxHeight())
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            // Exact reference hierarchy: preview + radial Layer wheel,
                            // then the multi-track timeline directly underneath.
                            Row(
                                modifier = Modifier
                                    .weight(1.45f)
                                    .fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    PreviewArea(ed)
                                }
                                RadialToolMenu(
                                    ed,
                                    Modifier.width(if (ed.interfaceCompact) 232.dp else 260.dp).fillMaxHeight()
                                )
                            }
                            // Keep the timeline as its own dedicated lower workspace,
                            // matching the supplied reference. Tool settings are opened
                            // from the left rail / radial menu rather than being stacked
                            // underneath the timeline and stealing its visible height.
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(Color(0xFF0E0B26))
                            ) {
                                // Keep the timeline visible at all times. Tool controls
                                // open as a compact overlay so Cut/Speed/Crop/Adjust etc.
                                // remain usable without pushing the timeline off-screen.
                                Column(modifier = Modifier.fillMaxSize()) {
                                    TimelineArea(ed)
                                }
                                if (ed.activeTool.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(Color(0xEE171B27))
                                    ) {
                                        ToolPanel(ed)
                                    }
                                }
                            }
                        }
                    }
                    ToolBar(ed)
                }
            }
        } else {
            // Phone layout: keep the preview and transport controls in a stable
            // editing viewport; scroll only the lower timeline/tool workspace.
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF080B12))
            ) {
                ProjectBar(ed)
                TopBar(ed)

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF090D16))
                ) {
                    PreviewArea(ed)
                    EditorHubBar(ed)
                    TransportBar(ed)
                }

                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxWidth()
                        .background(Color(0xFF0B1020))
                        .verticalScroll(rememberScrollState())
                ) {
                    TimelineArea(ed)
                    CutBar(ed)
                    ToolPanel(ed)
                    TickerPanel(ed)
                    ToolBar(ed)
                }
            }
        }
    }

    DrawDialog(ed)
    ExportDialog(ed)
    ProjectHost(ed)
}

@Composable
internal fun EditorEffects(ed: EditorCtx) {
    with(ed) {
        DisposableEffect(exoPlayer) {
            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val i = exoPlayer.currentMediaItemIndex
                    if (i in clips.indices) {
                        selected = i
                        applyPreview(clips[i])
                        exoPlayer.setPlaybackSpeed(clips[i].speed)
                    }
                }
            }
            exoPlayer.addListener(listener)
            onDispose {
                exoPlayer.removeListener(listener)
                releaseVoiceRecorder()
                exoPlayer.release()
            }
        }

        LaunchedEffect(Unit) {
            while (true) {
                val i = exoPlayer.currentMediaItemIndex
                if (isPlaying && i in clips.indices) {
                    val g = startOf(i) + exoPlayer.currentPosition
                    playheadMs = g
                    val px = (g * pxPerMs()).toInt()
                    lastProgrammatic = px
                    scrollState.scrollTo(px)
                }
                delay(40)
            }
        }

        LaunchedEffect(Unit) {
            snapshotFlow { scrollState.value }.collect { v ->
                if (clips.isNotEmpty() && abs(v - lastProgrammatic) > 2) {
                    if (exoPlayer.isPlaying) exoPlayer.pause()
                    seekGlobal((v / pxPerMs()).toLong())
                }
            }
        }

        LaunchedEffect(Unit) {
            snapshotFlow { clips.toList() }.collectLatest { snap ->
                delay(350)
                if (restoring && snap == lastSnapshot) {
                    // Ignore only the exact snapshot produced by undo/redo.
                    restoring = false
                } else if (snap != lastSnapshot) {
                    // Preserve a real edit even if it arrives during the restore debounce.
                    restoring = false
                    undoStack.add(lastSnapshot)
                    if (undoStack.size > 30) undoStack.removeAt(0)
                    redoStack.clear()
                    lastSnapshot = snap
                }
            }
        }

        LaunchedEffect(exportState) {
            val t = transformer
            while (exportState == 1 && t != null) {
                val holder = ProgressHolder()
                if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    exportProgress = holder.progress.toFloat()
                }
                delay(300)
            }
        }
    }
}
