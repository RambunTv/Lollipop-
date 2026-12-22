package com.example.ui.screens

import android.net.Uri
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterBAndW
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.LanguageCatalog
import com.example.data.SubtitlePosition
import com.example.data.SubtitleSegment
import com.example.data.TransitionPreset
import com.example.data.VideoClip
import com.example.data.VideoFilterPreset
import com.example.data.VideoProject
import com.example.data.formatTimecode
import com.example.data.formatTimecodeDetailed
import com.example.ui.AiProgressState
import com.example.ui.components.AiProgressBanner
import com.example.ui.components.ClipCutAndSpeedPanel
import com.example.ui.components.CropAndTransformPanel
import com.example.ui.components.FilterAndOverlayPanel
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.buildVideoColorMatrix
import com.example.ui.components.parseHexColor
import com.example.ui.components.resolveThumbnailRes
import com.example.ui.theme.CyanTosca
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.NavyDeep
import com.example.util.TtsPreviewPlayer
import kotlinx.coroutines.delay

@Composable
fun EditorScreen(
    project: VideoProject?,
    aiProgress: AiProgressState,
    onBack: () -> Unit,
    onOpenExport: () -> Unit,
    onSaveProject: (VideoProject, String?) -> Unit,
    onRunAutoDetectAudio: (VideoProject, Double, Boolean) -> Unit,
    onRunTranslate: (VideoProject, String) -> Unit,
    onRunImproveScript: (VideoProject) -> Unit,
    onRunAutoChapters: (VideoProject) -> Unit,
    modifier: Modifier = Modifier
) {
    if (project == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Filled.Subtitles,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Pilih proyek dari Beranda untuk mulai mengedit",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onBack) { Text("Buka Beranda Studio") }
            }
        }
        return
    }

    val context = LocalContext.current
    val ttsPlayer = remember(context) { TtsPreviewPlayer(context) }
    DisposableEffect(ttsPlayer) {
        onDispose { ttsPlayer.release() }
    }

    var draft by remember(project.id) { mutableStateOf(project) }
    val undoStack = remember(project.id) { mutableStateListOf<VideoProject>() }
    val redoStack = remember(project.id) { mutableStateListOf<VideoProject>() }

    fun applyEdit(next: VideoProject) {
        if (next == draft) return
        if (undoStack.size > 20) undoStack.removeAt(0)
        undoStack.add(draft)
        redoStack.clear()
        draft = next
    }

    LaunchedEffect(project) {
        if (project.id == draft.id &&
            (project.segments != draft.segments || project.chapters != draft.chapters || project.sourceLang != draft.sourceLang)
        ) {
            draft = project
        }
    }

    var sideBySide by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadSec by remember(project.id) { mutableDoubleStateOf(0.0) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showTranslateDialog by remember { mutableStateOf(false) }
    var rawScriptInput by remember { mutableStateOf("") }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var lastSpokenIdx by remember { mutableIntStateOf(-1) }
    var seekRequestMs by remember(project.id) { mutableStateOf<Int?>(null) }
    var showCc by remember(project.id) { mutableStateOf(true) }
    var lastAutoScanSec by remember(project.id) { mutableDoubleStateOf(-999.0) }

    val duration = draft.durationSec.coerceAtLeast(10L).toDouble()
    val activeSegmentIdx = remember(playheadSec, draft.segments) {
        draft.segments.indexOfFirst { playheadSec >= it.startSec && playheadSec <= it.endSec }
            .takeIf { it >= 0 } ?: 0
    }
    val activeSegment = draft.segments.getOrNull(activeSegmentIdx)
    val liveColorFilter = remember(draft.filterPreset, draft.brightness, draft.contrast, draft.saturation) {
        ColorFilter.colorMatrix(
            buildVideoColorMatrix(
                filterPreset = VideoFilterPreset.fromWire(draft.filterPreset),
                brightness = draft.brightness.toFloat(),
                contrast = draft.contrast.toFloat(),
                saturation = draft.saturation.toFloat()
            )
        )
    }

    val previewRatio = remember(draft.cropRatio) {
        when (draft.cropRatio) {
            "9:16" -> 9f / 16f
            "1:1" -> 1f
            "4:5" -> 4f / 5f
            "4:3" -> 4f / 3f
            "21:9" -> 21f / 9f
            else -> 16f / 9f
        }
    }

    // YouTube-style auto CC: when playing a Gallery video with CC ON and no subtitle near playhead,
    // automatically extract & translate audio directly from playheadSec!
    LaunchedEffect(isPlaying, showCc, aiProgress.active, draft.sourceUri, playheadSec.toInt() / 10) {
        if (!isPlaying || !showCc || aiProgress.active || draft.sourceUri.isBlank()) return@LaunchedEffect
        val validSegments = draft.segments.filterNot {
            it.originalText.startsWith("Masukkan atau tempel transkrip")
        }
        val coveredNow = validSegments.any {
            playheadSec >= (it.startSec - 1.0) && playheadSec <= (it.endSec + 10.0)
        }
        if (!coveredNow && kotlin.math.abs(playheadSec - lastAutoScanSec) >= 20.0) {
            lastAutoScanSec = playheadSec
            onRunAutoDetectAudio(draft, playheadSec, validSegments.isNotEmpty())
        }
    }

    LaunchedEffect(isPlaying, duration, draft.segments, draft.playbackSpeed) {
        if (isPlaying) {
            while (isPlaying) {
                delay(200L)
                playheadSec += 0.2 * draft.playbackSpeed.coerceIn(0.25, 4.0)
                if (playheadSec >= duration) {
                    playheadSec = 0.0
                    isPlaying = false
                    lastSpokenIdx = -1
                    ttsPlayer.stop()
                } else {
                    val idx = draft.segments.indexOfFirst { playheadSec >= it.startSec && playheadSec <= it.endSec }
                    if (idx >= 0 && idx != lastSpokenIdx && draft.dubbingEnabled) {
                        lastSpokenIdx = idx
                        val textToSpeak = draft.segments[idx].translatedText
                            .ifBlank { draft.segments[idx].originalText }
                        ttsPlayer.speak(textToSpeak, draft.targetLang, speed = draft.playbackSpeed.toFloat())
                    }
                }
            }
        } else {
            ttsPlayer.stop()
            lastSpokenIdx = -1
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Editor Top Toolbar with Undo / Redo
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = draft.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${draft.cropRatio} • ${draft.playbackSpeed}x • ${VideoFilterPreset.fromWire(draft.filterPreset).label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = {
                    if (undoStack.isNotEmpty()) {
                        redoStack.add(draft)
                        draft = undoStack.removeAt(undoStack.lastIndex)
                    }
                },
                enabled = undoStack.isNotEmpty(),
                modifier = Modifier.testTag("editor_undo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
            }
            IconButton(
                onClick = {
                    if (redoStack.isNotEmpty()) {
                        undoStack.add(draft)
                        draft = redoStack.removeAt(redoStack.lastIndex)
                    }
                },
                enabled = redoStack.isNotEmpty(),
                modifier = Modifier.testTag("editor_redo_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
            }
            IconButton(onClick = { sideBySide = !sideBySide }) {
                Icon(
                    imageVector = Icons.Outlined.Compare,
                    contentDescription = "Side-by-side",
                    tint = if (sideBySide) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = { onSaveProject(draft, "Proyek disimpan di perangkat.") },
                modifier = Modifier.testTag("editor_save_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = "Simpan")
            }
            IconButton(
                onClick = {
                    onSaveProject(draft, null)
                    onOpenExport()
                },
                modifier = Modifier.testTag("editor_export_button")
            ) {
                Icon(Icons.Outlined.FileDownload, contentDescription = "Export", tint = MaterialTheme.colorScheme.primary)
            }
        }

        if (aiProgress.active) {
            AiProgressBanner(
                state = aiProgress,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        // Video Preview Stage with LIVE Crop Ratio, Zoom, Pan, Rotate, Flip, ColorMatrix & Text Overlay
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF050B14)),
            contentAlignment = Alignment.Center
        ) {
            if (sideBySide) {
                Row(modifier = Modifier.fillMaxSize()) {
                    PreviewFrame(
                        project = draft,
                        colorFilter = null,
                        label = "ORIGINAL • ${draft.sourceLang}",
                        subtitlePrimary = activeSegment?.originalText.orEmpty(),
                        subtitleSecondary = "",
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(CyanTosca)
                    )
                    PreviewFrame(
                        project = draft,
                        colorFilter = liveColorFilter,
                        label = "EDITED • ${draft.targetLang}",
                        subtitlePrimary = activeSegment?.translatedText?.ifBlank { activeSegment.originalText }.orEmpty(),
                        subtitleSecondary = if (draft.dualSubtitle) activeSegment?.originalText.orEmpty() else "",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val frameModifier = if (previewRatio >= 1f) {
                    Modifier.fillMaxWidth().aspectRatio(previewRatio)
                } else {
                    Modifier.fillMaxHeight().aspectRatio(previewRatio)
                }
                Box(
                    modifier = frameModifier
                        .clip(RoundedCornerShape(8.dp))
                        .border(
                            width = if (selectedTab == 2) 1.5.dp else 0.dp,
                            color = if (selectedTab == 2) CyanTosca else Color.Transparent,
                            shape = RoundedCornerShape(8.dp)
                        )
                ) {
                    val mediaModifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = (draft.cropZoom.toFloat()) * (if (draft.flipHorizontal) -1f else 1f)
                            scaleY = draft.cropZoom.toFloat()
                            rotationZ = draft.rotationDeg.toFloat()
                            translationX = draft.cropOffsetX.toFloat() * size.width * 0.25f
                            translationY = draft.cropOffsetY.toFloat() * size.height * 0.25f
                        }

                    if (draft.sourceUri.isNotBlank()) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    try {
                                        setVideoURI(Uri.parse(draft.sourceUri))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            mp.setVolume(draft.originalVolume.toFloat(), draft.originalVolume.toFloat())
                                            // Show first frame immediately instead of a black screen
                                            try { seekTo(1) } catch (_: Exception) {}
                                        }
                                    } catch (_: Exception) {
                                    }
                                }
                            },
                            update = { view ->
                                val req = seekRequestMs
                                if (req != null) {
                                    try { view.seekTo(req) } catch (_: Exception) {}
                                    seekRequestMs = null
                                }
                                if (isPlaying && !view.isPlaying) {
                                    try { view.start() } catch (_: Exception) {}
                                } else if (!isPlaying && view.isPlaying) {
                                    try { view.pause() } catch (_: Exception) {}
                                }
                            },
                            modifier = mediaModifier
                        )
                    } else {
                        Image(
                            painter = painterResource(id = resolveThumbnailRes(draft.thumbnailKey)),
                            contentDescription = draft.title,
                            contentScale = ContentScale.Crop,
                            colorFilter = liveColorFilter,
                            modifier = mediaModifier
                        )
                    }

                    // Rule-of-thirds crop guide overlay while in Crop tab
                    if (selectedTab == 2) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = CyanTosca.copy(alpha = 0.5f)
                            drawLine(gridColor, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1.dp.toPx())
                            drawLine(gridColor, Offset(size.width * 2f / 3f, 0f), Offset(size.width * 2f / 3f, size.height), 1.dp.toPx())
                            drawLine(gridColor, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1.dp.toPx())
                            drawLine(gridColor, Offset(0f, size.height * 2f / 3f), Offset(size.width, size.height * 2f / 3f), 1.dp.toPx())
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.25f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.52f)
                                    )
                                )
                            )
                    )

                    // Custom Overlay / Hook Text
                    if (draft.overlayText.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = CyanTosca.copy(alpha = 0.9f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 10.dp, start = 10.dp, end = 10.dp)
                        ) {
                            Text(
                                text = draft.overlayText,
                                color = NavyDeep,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    // Live YouTube-style CC Subtitle Overlay
                    if (showCc && activeSegment != null &&
                        !activeSegment.originalText.startsWith("Masukkan atau tempel transkrip")
                    ) {
                        val alignment = when (SubtitlePosition.fromWire(draft.subtitlePosition)) {
                            SubtitlePosition.TOP -> Alignment.TopCenter
                            SubtitlePosition.CENTER -> Alignment.Center
                            SubtitlePosition.BOTTOM -> Alignment.BottomCenter
                        }
                        val subColor = parseHexColor(draft.subtitleColorHex, Color.White)
                        Box(
                            modifier = Modifier
                                .align(alignment)
                                .padding(horizontal = 10.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = draft.subtitleBgOpacity.toFloat()))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = activeSegment.translatedText.ifBlank { activeSegment.originalText },
                                    color = subColor,
                                    fontSize = draft.subtitleFontSize.coerceIn(12L, 22L).toInt().sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (draft.dualSubtitle && activeSegment.translatedText.isNotBlank()) {
                                    Text(
                                        text = activeSegment.originalText,
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 10.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Corner Badges
                Row(
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(shape = RoundedCornerShape(6.dp), color = NavyDeep.copy(alpha = 0.8f)) {
                        Text(
                            text = draft.cropRatio,
                            style = MaterialTheme.typography.labelSmall,
                            color = CyanTosca,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    if (draft.transitionPreset != TransitionPreset.NONE.wireName) {
                        Surface(shape = RoundedCornerShape(6.dp), color = NavyDeep.copy(alpha = 0.8f)) {
                            Text(
                                text = TransitionPreset.fromWire(draft.transitionPreset).label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (showCc) CyanTosca else Color.Black.copy(alpha = 0.7f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clickable { showCc = !showCc }
                        .testTag("editor_cc_toggle_button")
                ) {
                    Text(
                        text = if (showCc) "CC ON" else "CC OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (showCc) NavyDeep else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Playback Controls + Multi-Track Timeline (Video Clips + Audio + Dub + Subtitle)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(48.dp)
                            .clickable { isPlaying = !isPlaying }
                            .testTag("editor_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda" else "Putar",
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "${formatTimecodeDetailed(playheadSec)} / ${formatTimecode(duration)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { showSourcePicker = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(shortLangBadge(draft.sourceLang), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showTargetPicker = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(shortLangBadge(draft.targetLang), style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            MultiTrackTimeline(
                clips = draft.clips,
                segments = draft.segments,
                durationSec = duration,
                playheadSec = playheadSec,
                onSeek = { newSec ->
                    playheadSec = newSec
                    seekRequestMs = (newSec * 1000.0).toInt().coerceAtLeast(1)
                    lastSpokenIdx = -1
                }
            )
        }

        // 6 Complete Studio Tool Tabs
        val tabs = listOf(
            "Skrip" to Icons.Filled.Subtitles,
            "Potong" to Icons.Filled.ContentCut,
            "Crop" to Icons.Filled.Crop,
            "Filter" to Icons.Filled.FilterBAndW,
            "Suara" to Icons.Filled.GraphicEq,
            "Gaya" to Icons.Filled.Style
        )
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 8.dp) {
            tabs.forEachIndexed { idx, (label, icon) ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                    icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("editor_tab_${label.lowercase()}")
                )
            }
        }

        when (selectedTab) {
            0 -> ScriptAndSubtitleTab(
                project = draft,
                activeIdx = activeSegmentIdx,
                aiActive = aiProgress.active,
                onUpdateProject = { applyEdit(it) },
                onSelectSegmentTime = { sec ->
                    playheadSec = sec
                    seekRequestMs = (sec * 1000.0).toInt().coerceAtLeast(1)
                    val seg = draft.segments.firstOrNull { it.startSec == sec }
                    if (seg != null) {
                        ttsPlayer.speak(seg.translatedText.ifBlank { seg.originalText }, draft.targetLang)
                    }
                },
                onRunAutoDetectAudio = { startSec, append ->
                    onRunAutoDetectAudio(draft, startSec, append)
                },
                onOpenManualTranslate = {
                    rawScriptInput = draft.segments
                        .filterNot { it.originalText.startsWith("Masukkan atau tempel transkrip") }
                        .joinToString("\n") { it.originalText }
                    showTranslateDialog = true
                },
                onRunImprove = { onRunImproveScript(draft) },
                onSave = { onSaveProject(draft, "Subtitle disimpan.") }
            )

            1 -> ClipCutAndSpeedPanel(
                project = draft,
                playheadSec = playheadSec,
                onUpdateProject = { applyEdit(it) },
                onSeek = { playheadSec = it },
                onGenerateChapters = { onRunAutoChapters(draft) }
            )

            2 -> CropAndTransformPanel(
                project = draft,
                onUpdateProject = { applyEdit(it) }
            )

            3 -> FilterAndOverlayPanel(
                project = draft,
                onUpdateProject = { applyEdit(it) }
            )

            4 -> AudioAndDubbingTab(
                project = draft,
                onUpdateProject = { applyEdit(it) },
                onPreviewTts = {
                    val sample = activeSegment?.translatedText?.ifBlank { activeSegment.originalText }
                        ?: "Halo, ini pratinjau dubbing Cap Cus AI."
                    ttsPlayer.speak(sample, draft.targetLang, speed = draft.playbackSpeed.toFloat())
                }
            )

            5 -> SubtitleStyleTab(
                project = draft,
                onUpdateProject = { applyEdit(it) }
            )
        }
    }

    if (showTranslateDialog) {
        AlertDialog(
            onDismissRequest = { showTranslateDialog = false },
            title = { Text("Terjemahkan Skrip dengan Gemini AI") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${draft.sourceLang} → ${draft.targetLang}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = rawScriptInput,
                        onValueChange = { rawScriptInput = it },
                        label = { Text("Tempel / Edit Dialog Video") },
                        minLines = 5,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTranslateDialog = false
                        onRunTranslate(draft, rawScriptInput)
                    }
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Terjemahkan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTranslateDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = "Bahasa Sumber",
            languages = LanguageCatalog.sourceLanguages,
            selected = draft.sourceLang,
            onSelect = { applyEdit(draft.copy(sourceLang = it)) },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = "Bahasa Target",
            languages = LanguageCatalog.targetLanguages,
            selected = draft.targetLang,
            onSelect = { applyEdit(draft.copy(targetLang = it)) },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun PreviewFrame(
    project: VideoProject,
    colorFilter: ColorFilter?,
    label: String,
    subtitlePrimary: String,
    subtitleSecondary: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = resolveThumbnailRes(project.thumbnailKey)),
            contentDescription = label,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))
        )
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = NavyDeep.copy(alpha = 0.8f),
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CyanTosca,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (subtitlePrimary.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.7f))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = subtitlePrimary,
                        color = Color.White,
                        fontSize = 10.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (subtitleSecondary.isNotBlank()) {
                        Text(
                            text = subtitleSecondary,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 8.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiTrackTimeline(
    clips: List<VideoClip>,
    segments: List<SubtitleSegment>,
    durationSec: Double,
    playheadSec: Double,
    onSeek: (Double) -> Unit
) {
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHigh
    val videoColor = Color(0xFF2B4C7E)
    val origAudioColor = ElectricBlue.copy(alpha = 0.65f)
    val dubColor = CyanTosca
    val subColor = Color(0xFF6B5CE7)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(trackBg)
            .pointerInput(durationSec) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeek(ratio * durationSec)
                }
            }
    ) {
        val padX = 6.dp.toPx()
        val innerW = (size.width - padX * 2).coerceAtLeast(1f)

        // Track 1: Video Clip Strips (reflecting real split cuts!)
        if (clips.isEmpty()) {
            drawRoundRect(
                color = videoColor,
                topLeft = Offset(padX, 6.dp.toPx()),
                size = Size(innerW, 14.dp.toPx()),
                cornerRadius = CornerRadius(4.dp.toPx())
            )
        } else {
            clips.forEach { clip ->
                val sx = padX + ((clip.startSec / durationSec).toFloat().coerceIn(0f, 1f)) * innerW
                val ex = padX + ((clip.endSec / durationSec).toFloat().coerceIn(0f, 1f)) * innerW
                val sw = (ex - sx - 4f).coerceAtLeast(6f)
                drawRoundRect(
                    color = videoColor,
                    topLeft = Offset(sx, 6.dp.toPx()),
                    size = Size(sw, 14.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }
        }

        // Track 2: Original Audio Waveform
        val barCount = 46
        val barW = innerW / barCount
        for (i in 0 until barCount) {
            val hFactor = ((kotlin.math.sin(i * 0.9) * 0.4 + 0.55) * 10.dp.toPx()).toFloat()
            drawRect(
                color = origAudioColor,
                topLeft = Offset(padX + i * barW + 1f, 30.dp.toPx() - hFactor / 2f),
                size = Size((barW * 0.6f).coerceAtLeast(2f), hFactor)
            )
        }

        // Track 3: Dubbed AI Voice & Subtitle Pills
        segments.forEach { seg ->
            val sx = padX + ((seg.startSec / durationSec).toFloat().coerceIn(0f, 1f)) * innerW
            val ex = padX + ((seg.endSec / durationSec).toFloat().coerceIn(0f, 1f)) * innerW
            val sw = (ex - sx - 3f).coerceAtLeast(8f)
            drawRoundRect(
                color = dubColor.copy(alpha = 0.85f),
                topLeft = Offset(sx, 38.dp.toPx()),
                size = Size(sw, 10.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
            drawRoundRect(
                color = subColor.copy(alpha = 0.85f),
                topLeft = Offset(sx, 51.dp.toPx()),
                size = Size(sw, 9.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx())
            )
        }

        // Playhead
        val px = padX + ((playheadSec / durationSec).toFloat().coerceIn(0f, 1f)) * innerW
        drawLine(
            color = Color.White,
            start = Offset(px, 0f),
            end = Offset(px, size.height),
            strokeWidth = 2.5.dp.toPx()
        )
        drawCircle(color = CyanTosca, radius = 5.dp.toPx(), center = Offset(px, 5.dp.toPx()))
    }
}

private fun shortLangBadge(lang: String): String = when {
    lang.startsWith("Auto") -> "Auto"
    lang.contains("Indonesia") -> "ID"
    lang.contains("English") -> "EN"
    lang.contains("Japanese") || lang.contains("日本語") -> "JA"
    lang.contains("Korean") || lang.contains("한국어") -> "KO"
    lang.contains("Mandarin") || lang.contains("中文") -> "ZH"
    lang.contains("Cantonese") -> "YUE"
    lang.contains("Arabic") || lang.contains("العربية") -> "AR"
    lang.contains("Jawa") -> "JV"
    lang.contains("Sunda") -> "SU"
    lang.contains("Melayu") -> "MS"
    lang.contains("Español") -> "ES"
    lang.contains("Français") -> "FR"
    lang.contains("Deutsch") -> "DE"
    lang.contains("Português") -> "PT"
    lang.contains("Hindi") -> "HI"
    lang.contains("Thai") -> "TH"
    lang.contains("Tiếng Việt") -> "VI"
    lang.contains("Tagalog") -> "TL"
    lang.contains("Русский") -> "RU"
    lang.contains("Italiano") -> "IT"
    else -> lang.take(6).trim()
}

@Composable
private fun ScriptAndSubtitleTab(
    project: VideoProject,
    activeIdx: Int,
    aiActive: Boolean,
    onUpdateProject: (VideoProject) -> Unit,
    onSelectSegmentTime: (Double) -> Unit,
    onRunAutoDetectAudio: (Double, Boolean) -> Unit,
    onOpenManualTranslate: () -> Unit,
    onRunImprove: () -> Unit,
    onSave: () -> Unit
) {
    val visibleSegments = remember(project.segments) {
        project.segments.filterNot {
            it.originalText.startsWith("Masukkan atau tempel transkrip")
        }
    }
    val hasLocalVideo = project.sourceUri.isNotBlank()
    val lastEndSec = remember(visibleSegments) {
        visibleSegments.maxOfOrNull { it.endSec } ?: 0.0
    }
    val hasMoreVideoAudio = hasLocalVideo && visibleSegments.isNotEmpty() &&
        lastEndSec + 2.0 < project.durationSec.toDouble()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (hasLocalVideo) onRunAutoDetectAudio(0.0, false)
                        else onOpenManualTranslate()
                    },
                    enabled = !aiActive,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1.15f).testTag("editor_ai_translate_button")
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (hasLocalVideo) "Deteksi Audio AI" else "Terjemah AI", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onRunImprove,
                    enabled = !aiActive && visibleSegments.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(0.85f).testTag("editor_ai_improver_button")
                ) {
                    Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Koreksi AI", maxLines = 1)
                }
            }
        }

        if (visibleSegments.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = if (hasLocalVideo) {
                                "Siap Deteksi Suara Video Otomatis"
                            } else {
                                "Belum Ada Audio / Dialog"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (hasLocalVideo) {
                                "AI akan mendengarkan suara di dalam video, menyalin & mengoreksi ejaan otomatis, lalu menerjemahkan ke ${project.targetLang}."
                            } else {
                                "Impor video dari perangkat agar AI bisa mendeteksi suaranya langsung, atau gunakan input skrip manual."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (hasLocalVideo) {
                            Button(
                                onClick = { onRunAutoDetectAudio(0.0, false) },
                                enabled = !aiActive,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (aiActive) "Sedang Menganalisis Audio..." else "Deteksi & Terjemahkan Sekarang")
                            }
                        }
                        TextButton(onClick = onOpenManualTranslate) {
                            Text("Input / tempel skrip manual")
                        }
                    }
                }
            }
        }

        itemsIndexed(visibleSegments) { idx, seg ->
            val realIdx = project.segments.indexOf(seg).coerceAtLeast(idx)
            val isActive = realIdx == activeIdx
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier.fillMaxWidth().clickable { onSelectSegmentTime(seg.startSec) }
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    text = seg.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = "${formatTimecode(seg.startSec)}–${formatTimecode(seg.endSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "• ${seg.emotion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        if (visibleSegments.size > 1) {
                            IconButton(
                                onClick = {
                                    val updated = project.segments.toMutableList().apply { remove(seg) }
                                    onUpdateProject(project.copy(segments = updated))
                                }
                            ) {
                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus segmen", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = seg.originalText,
                        onValueChange = { text ->
                            val updated = project.segments.toMutableList().apply {
                                val target = indexOf(seg)
                                if (target >= 0) this[target] = seg.copy(originalText = text)
                            }
                            onUpdateProject(project.copy(segments = updated))
                        },
                        label = { Text("Teks Asli") },
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = seg.translatedText,
                        onValueChange = { text ->
                            val updated = project.segments.toMutableList().apply {
                                val target = indexOf(seg)
                                if (target >= 0) this[target] = seg.copy(translatedText = text)
                            }
                            onUpdateProject(project.copy(segments = updated))
                        },
                        label = { Text("Terjemahan (${project.targetLang})") },
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (hasMoreVideoAudio) {
            item {
                val nextEnd = minOf(project.durationSec.toDouble(), lastEndSec + 120.0)
                OutlinedButton(
                    onClick = { onRunAutoDetectAudio(lastEndSec, true) },
                    enabled = !aiActive,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lanjut Deteksi Audio (${formatTimecode(lastEndSec)}–${formatTimecode(nextEnd)})")
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val lastEnd = project.segments.maxOfOrNull { it.endSec } ?: 0.0
                        val updated = project.segments + SubtitleSegment(
                            startSec = lastEnd,
                            endSec = lastEnd + 5.0,
                            speaker = "Speaker 1"
                        )
                        onUpdateProject(
                            project.copy(
                                segments = updated,
                                durationSec = maxOf(project.durationSec, (lastEnd + 5.0).toLong())
                            )
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Baris")
                }
                Button(onClick = onSave, modifier = Modifier.weight(1f)) {
                    Text("Simpan Skrip")
                }
            }
        }
    }
}

@Composable
private fun AudioAndDubbingTab(
    project: VideoProject,
    onUpdateProject: (VideoProject) -> Unit,
    onPreviewTts: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Button(
                onClick = onPreviewTts,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Putar Pratinjau Suara (${project.targetLang})")
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Mixer Volume", style = MaterialTheme.typography.titleSmall)
                    Spacer(modifier = Modifier.height(8.dp))
                    VolumeSliderRow("Audio Asli", project.originalVolume.toFloat()) {
                        onUpdateProject(project.copy(originalVolume = it.toDouble()))
                    }
                    VolumeSliderRow("Suara Dubbing AI", project.dubbingVolume.toFloat()) {
                        onUpdateProject(project.copy(dubbingVolume = it.toDouble()))
                    }
                    VolumeSliderRow("Musik Latar", project.bgMusicVolume.toFloat()) {
                        onUpdateProject(project.copy(bgMusicVolume = it.toDouble()))
                    }
                }
            }
        }
        item {
            Text("Musik Latar", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LanguageCatalog.bgMusicPresets) { music ->
                    FilterChip(
                        selected = project.bgMusicName == music,
                        onClick = { onUpdateProject(project.copy(bgMusicName = music)) },
                        label = { Text(music) }
                    )
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    EditorSwitchRow("Aktifkan Dubbing AI", project.dubbingEnabled) {
                        onUpdateProject(project.copy(dubbingEnabled = it))
                    }
                    EditorSwitchRow("Voice Cloning (tiru suara pembicara)", project.voiceCloneEnabled) {
                        onUpdateProject(project.copy(voiceCloneEnabled = it))
                    }
                    EditorSwitchRow("Emotion & Tone Preservation", project.emotionPreserve) {
                        onUpdateProject(project.copy(emotionPreserve = it))
                    }
                    EditorSwitchRow("Background Noise Removal", project.noiseRemoval) {
                        onUpdateProject(project.copy(noiseRemoval = it))
                    }
                    EditorSwitchRow("Lip-Sync AI (opsional saat export)", project.lipSyncEnabled) {
                        onUpdateProject(project.copy(lipSyncEnabled = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun SubtitleStyleTab(
    project: VideoProject,
    onUpdateProject: (VideoProject) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    EditorSwitchRow("Dual Subtitle (Asli + Terjemahan)", project.dualSubtitle) {
                        onUpdateProject(project.copy(dualSubtitle = it))
                    }
                    EditorSwitchRow("Burn-in Subtitle ke Video", project.burnInSubtitle) {
                        onUpdateProject(project.copy(burnInSubtitle = it))
                    }
                }
            }
        }
        item {
            Text("Posisi Subtitle", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SubtitlePosition.entries.forEach { pos ->
                    FilterChip(
                        selected = project.subtitlePosition == pos.wireName,
                        onClick = { onUpdateProject(project.copy(subtitlePosition = pos.wireName)) },
                        label = { Text(pos.label) }
                    )
                }
            }
        }
        item {
            Text("Warna Teks", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LanguageCatalog.subtitleColorPresets.forEach { (hex, label) ->
                    FilterChip(
                        selected = project.subtitleColorHex == hex,
                        onClick = { onUpdateProject(project.copy(subtitleColorHex = hex)) },
                        label = { Text(label) }
                    )
                }
            }
        }
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Ukuran Font: ${project.subtitleFontSize} sp", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = project.subtitleFontSize.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(subtitleFontSize = it.toLong())) },
                        valueRange = 12f..32f
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Opasitas Latar: ${(project.subtitleBgOpacity * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = project.subtitleBgOpacity.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(subtitleBgOpacity = it.toDouble())) },
                        valueRange = 0f..1f
                    )
                }
            }
        }
    }
}

@Composable
private fun VolumeSliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("${(value * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onValueChange, valueRange = 0f..1f)
    }
}

@Composable
private fun EditorSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
