package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.LanguageCatalog
import com.example.data.TransitionPreset
import com.example.data.VideoClip
import com.example.data.VideoFilterPreset
import com.example.data.VideoProject
import com.example.data.formatTimecode
import kotlin.math.abs

fun buildVideoColorMatrix(
    filterPreset: VideoFilterPreset,
    brightness: Float,
    contrast: Float,
    saturation: Float
): ColorMatrix {
    val satMult = when (filterPreset) {
        VideoFilterPreset.BW -> 0f
        VideoFilterPreset.VIVID -> saturation * 1.35f
        VideoFilterPreset.MOODY -> saturation * 0.72f
        VideoFilterPreset.CINEMA -> saturation * 0.88f
        else -> saturation
    }
    val conMult = when (filterPreset) {
        VideoFilterPreset.CINEMA -> contrast * 1.12f
        VideoFilterPreset.MOODY -> contrast * 1.2f
        VideoFilterPreset.VIVID -> contrast * 1.08f
        else -> contrast
    }
    val bOffset = (brightness * 255f) + when (filterPreset) {
        VideoFilterPreset.MOODY -> -14f
        VideoFilterPreset.VIVID -> 8f
        else -> 0f
    }

    val matrix = ColorMatrix()
    matrix.setToSaturation(satMult)

    val t = (-0.5f * conMult + 0.5f) * 255f + bOffset
    val rTint = when (filterPreset) {
        VideoFilterPreset.WARM -> 18f
        VideoFilterPreset.TEAL_ORANGE -> 14f
        VideoFilterPreset.COOL -> -12f
        else -> 0f
    }
    val gTint = when (filterPreset) {
        VideoFilterPreset.WARM -> 6f
        VideoFilterPreset.TEAL_ORANGE -> 2f
        else -> 0f
    }
    val bTint = when (filterPreset) {
        VideoFilterPreset.COOL -> 20f
        VideoFilterPreset.TEAL_ORANGE -> 12f
        VideoFilterPreset.CINEMA -> 8f
        VideoFilterPreset.WARM -> -10f
        else -> 0f
    }

    val adjust = ColorMatrix(
        floatArrayOf(
            conMult, 0f, 0f, 0f, t + rTint,
            0f, conMult, 0f, 0f, t + gTint,
            0f, 0f, conMult, 0f, t + bTint,
            0f, 0f, 0f, 1f, 0f
        )
    )
    matrix.timesAssign(adjust)
    return matrix
}

@Composable
fun CropAndTransformPanel(
    project: VideoProject,
    onUpdateProject: (VideoProject) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Rasio Crop Video", style = MaterialTheme.typography.titleSmall)
                TextButton(
                    onClick = {
                        onUpdateProject(
                            project.copy(
                                cropRatio = "16:9",
                                cropZoom = 1.0,
                                cropOffsetX = 0.0,
                                cropOffsetY = 0.0,
                                rotationDeg = 0L,
                                flipHorizontal = false
                            )
                        )
                    }
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LanguageCatalog.cropRatios) { ratio ->
                    FilterChip(
                        selected = project.cropRatio == ratio,
                        onClick = { onUpdateProject(project.copy(cropRatio = ratio)) },
                        label = { Text(ratio) },
                        modifier = Modifier.testTag("crop_ratio_${ratio.replace(':', '_')}")
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Rotasi & Flip", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val next = ((project.rotationDeg - 90L) % 360L + 360L) % 360L
                                onUpdateProject(project.copy(rotationDeg = next))
                            },
                            modifier = Modifier.weight(1f).testTag("rotate_left_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("-90°")
                        }
                        OutlinedButton(
                            onClick = {
                                val next = ((project.rotationDeg + 90L) % 360L + 360L) % 360L
                                onUpdateProject(project.copy(rotationDeg = next))
                            },
                            modifier = Modifier.weight(1f).testTag("rotate_right_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+90°")
                        }
                        FilterChip(
                            selected = project.flipHorizontal,
                            onClick = { onUpdateProject(project.copy(flipHorizontal = !project.flipHorizontal)) },
                            leadingIcon = { Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text("Flip") },
                            modifier = Modifier.testTag("flip_horizontal_chip")
                        )
                    }
                    Text(
                        text = "Rotasi saat ini: ${project.rotationDeg}° • Flip: ${if (project.flipHorizontal) "Aktif" else "Normal"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Zoom Crop: ${"%.2f".format(project.cropZoom)}x",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = project.cropZoom.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(cropZoom = it.toDouble())) },
                        valueRange = 1.0f..2.5f,
                        modifier = Modifier.testTag("crop_zoom_slider")
                    )

                    Text(
                        "Geser Horizontal (X): ${(project.cropOffsetX * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = project.cropOffsetX.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(cropOffsetX = it.toDouble())) },
                        valueRange = -1.0f..1.0f
                    )

                    Text(
                        "Geser Vertikal (Y): ${(project.cropOffsetY * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Slider(
                        value = project.cropOffsetY.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(cropOffsetY = it.toDouble())) },
                        valueRange = -1.0f..1.0f
                    )
                }
            }
        }
    }
}

@Composable
fun ClipCutAndSpeedPanel(
    project: VideoProject,
    playheadSec: Double,
    onUpdateProject: (VideoProject) -> Unit,
    onSeek: (Double) -> Unit,
    onGenerateChapters: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxDur = project.durationSec.coerceAtLeast(10L).toDouble()
    val effectiveClips = if (project.clips.isEmpty()) {
        listOf(
            VideoClip(
                startSec = project.trimStartSec.toDouble().coerceIn(0.0, maxDur),
                endSec = project.trimEndSec.toDouble().coerceIn(1.0, maxDur),
                label = "Klip 1",
                speed = project.playbackSpeed
            )
        )
    } else project.clips

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Split / Cut Action
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Potong & Bagi Klip", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Playhead ${formatTimecode(playheadSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Button(
                        onClick = {
                            val targetIdx = effectiveClips.indexOfFirst {
                                playheadSec > it.startSec + 0.8 && playheadSec < it.endSec - 0.8
                            }
                            if (targetIdx >= 0) {
                                val target = effectiveClips[targetIdx]
                                val first = target.copy(endSec = playheadSec)
                                val second = target.copy(
                                    startSec = playheadSec,
                                    label = "Klip ${effectiveClips.size + 1}"
                                )
                                val updated = effectiveClips.toMutableList().apply {
                                    removeAt(targetIdx)
                                    add(targetIdx, first)
                                    add(targetIdx + 1, second)
                                }.take(30)
                                onUpdateProject(project.copy(clips = updated))
                            } else {
                                // Fallback: split longest clip in half
                                val longestIdx = effectiveClips.indices.maxByOrNull {
                                    effectiveClips[it].endSec - effectiveClips[it].startSec
                                } ?: 0
                                val target = effectiveClips[longestIdx]
                                val mid = (target.startSec + target.endSec) / 2.0
                                if (target.endSec - target.startSec > 1.5) {
                                    val first = target.copy(endSec = mid)
                                    val second = target.copy(
                                        startSec = mid,
                                        label = "Klip ${effectiveClips.size + 1}"
                                    )
                                    val updated = effectiveClips.toMutableList().apply {
                                        removeAt(longestIdx)
                                        add(longestIdx, first)
                                        add(longestIdx + 1, second)
                                    }.take(30)
                                    onUpdateProject(project.copy(clips = updated))
                                    onSeek(mid)
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().testTag("split_clip_button")
                    ) {
                        Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Potong (Split) di Playhead")
                    }

                    // Trim Start / End
                    Text(
                        text = "Trim Awal–Akhir: ${formatTimecode(project.trimStartSec.toDouble())} – ${formatTimecode(project.trimEndSec.toDouble())}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    RangeSlider(
                        value = project.trimStartSec.toFloat().coerceIn(0f, maxDur.toFloat())..project.trimEndSec.toFloat().coerceIn(0f, maxDur.toFloat()),
                        onValueChange = { range ->
                            onUpdateProject(
                                project.copy(
                                    trimStartSec = range.start.toLong(),
                                    trimEndSec = range.endInclusive.toLong().coerceAtLeast(range.start.toLong() + 1L)
                                )
                            )
                        },
                        valueRange = 0f..maxDur.toFloat()
                    )
                }
            }
        }

        // Clip List
        item {
            Text("Daftar Klip (${effectiveClips.size})", style = MaterialTheme.typography.titleSmall)
        }
        itemsIndexed(effectiveClips) { idx, clip ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${formatTimecode(clip.startSec)}–${formatTimecode(clip.endSec)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(clip.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Durasi ${formatTimecode(clip.endSec - clip.startSec)} • ${clip.speed}x",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            if (effectiveClips.size < 30) {
                                val dup = clip.copy(label = "${clip.label} (Copy)")
                                val updated = effectiveClips.toMutableList().apply { add(idx + 1, dup) }
                                onUpdateProject(project.copy(clips = updated))
                            }
                        }
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Duplikat klip", modifier = Modifier.size(18.dp))
                    }
                    if (effectiveClips.size > 1) {
                        IconButton(
                            onClick = {
                                val updated = effectiveClips.toMutableList().apply { removeAt(idx) }
                                onUpdateProject(project.copy(clips = updated))
                            }
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus klip", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Speed & Transition
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kecepatan Video (${project.playbackSpeed}x)", style = MaterialTheme.typography.titleSmall)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(LanguageCatalog.speedPresets) { spd ->
                            FilterChip(
                                selected = abs(project.playbackSpeed - spd) < 0.05,
                                onClick = { onUpdateProject(project.copy(playbackSpeed = spd)) },
                                label = { Text("${spd}x") }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Transisi Antar Klip", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(TransitionPreset.entries) { tr ->
                            FilterChip(
                                selected = project.transitionPreset == tr.wireName,
                                onClick = { onUpdateProject(project.copy(transitionPreset = tr.wireName)) },
                                label = { Text(tr.label) }
                            )
                        }
                    }
                }
            }
        }

        // Auto Chapters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Auto Chapter & Timestamp", style = MaterialTheme.typography.titleSmall)
                Button(
                    onClick = onGenerateChapters,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("editor_auto_chapter_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate AI")
                }
            }
        }
        items(project.chapters) { chapter ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatTimecode(chapter.startSec.toDouble()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(chapter.title, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
fun FilterAndOverlayPanel(
    project: VideoProject,
    onUpdateProject: (VideoProject) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter Warna Sinematik", style = MaterialTheme.typography.titleSmall)
                TextButton(
                    onClick = {
                        onUpdateProject(
                            project.copy(
                                filterPreset = VideoFilterPreset.ORIGINAL.wireName,
                                brightness = 0.0,
                                contrast = 1.0,
                                saturation = 1.0
                            )
                        )
                    }
                ) {
                    Text("Reset")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(VideoFilterPreset.entries) { preset ->
                    FilterChip(
                        selected = project.filterPreset == preset.wireName,
                        onClick = { onUpdateProject(project.copy(filterPreset = preset.wireName)) },
                        label = { Text(preset.label) },
                        modifier = Modifier.testTag("filter_${preset.wireName.lowercase()}")
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Color Grading", style = MaterialTheme.typography.titleSmall)
                    Text("Kecerahan: ${(project.brightness * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = project.brightness.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(brightness = it.toDouble())) },
                        valueRange = -0.4f..0.4f
                    )
                    Text("Kontras: ${"%.2f".format(project.contrast)}x", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = project.contrast.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(contrast = it.toDouble())) },
                        valueRange = 0.6f..1.6f
                    )
                    Text("Saturasi: ${(project.saturation * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = project.saturation.toFloat(),
                        onValueChange = { onUpdateProject(project.copy(saturation = it.toDouble())) },
                        valueRange = 0f..1.8f
                    )
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Title, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Teks Overlay / Hook Video", style = MaterialTheme.typography.titleSmall)
                    }
                    OutlinedTextField(
                        value = project.overlayText,
                        onValueChange = { onUpdateProject(project.copy(overlayText = it.take(120))) },
                        label = { Text("Judul / Hook di atas video") },
                        placeholder = { Text("Contoh: TIPS AI 2026 • WATCH TILL END") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("overlay_text_input")
                    )
                }
            }
        }
    }
}
