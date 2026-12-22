package com.example.ui.screens

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LanguageCatalog
import com.example.data.TranslationMode
import com.example.data.formatTimecode
import com.example.ui.components.LanguagePickerDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewProjectSheet(
    initialMode: TranslationMode?,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        sourceLang: String,
        targetLang: String,
        mode: TranslationMode,
        durationSec: Long,
        sourceUri: String,
        sourceUrl: String,
        thumbnailKey: String,
        rawScript: String,
        voiceClone: Boolean,
        lipSync: Boolean,
        emotionPreserve: Boolean,
        speakerDiarization: Boolean,
        noiseRemoval: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember { mutableStateOf("") }
    var sourceUri by remember { mutableStateOf("") }
    var sourceUrl by remember { mutableStateOf("") }
    var pickedLabel by remember { mutableStateOf<String?>(null) }
    var durationSec by remember { mutableLongStateOf(45L) }
    var sourceLang by remember { mutableStateOf("Auto-detect") }
    var targetLang by remember { mutableStateOf("Bahasa Indonesia") }
    var mode by remember { mutableStateOf(initialMode ?: TranslationMode.STANDARD) }
    var rawScript by remember { mutableStateOf("") }
    var voiceClone by remember { mutableStateOf(true) }
    var lipSync by remember { mutableStateOf(false) }
    var emotionPreserve by remember { mutableStateOf(true) }
    var speakerDiarization by remember { mutableStateOf(true) }
    var noiseRemoval by remember { mutableStateOf(true) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }

    fun inspectPickedVideo(uri: Uri) {
        sourceUri = uri.toString()
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex >= 0) {
                    val fileName = cursor.getString(nameIndex)
                    pickedLabel = fileName
                    if (title.isBlank()) title = fileName.substringBeforeLast('.')
                }
            }
        } catch (_: Exception) {
        }
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            if (ms != null && ms > 0L) {
                durationSec = (ms / 1000L).coerceIn(5L, 7200L)
            }
            retriever.release()
        } catch (_: Exception) {
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) inspectPickedVideo(uri)
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) inspectPickedVideo(uri)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Import & Pengaturan Bahasa",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Supported Formats Pill Row
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LanguageCatalog.supportedFormats) { fmt ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = fmt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Max 2 jam (Pro)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Real Zero-Permission Video Import Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_gallery_video_button")
                ) {
                    Icon(Icons.Filled.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Galeri")
                }
                OutlinedButton(
                    onClick = {
                        filePicker.launch(arrayOf("video/*"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_file_video_button")
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("File Manager")
                }
            }

            if (pickedLabel != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Video dipilih: $pickedLabel (${formatTimecode(durationSec.toDouble())})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "AI akan otomatis mendeteksi & menerjemahkan audio video saat proyek dibuka.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            OutlinedTextField(
                value = sourceUrl,
                onValueChange = { sourceUrl = it },
                label = { Text("Link YouTube / TikTok / Reels / Drive / Dropbox") },
                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null) },
                placeholder = { Text("https://...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Judul Proyek") },
                placeholder = { Text("Contoh: Review Produk EP 4") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_title_input")
            )

            // Language Selectors
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showSourcePicker = true }
                        .testTag("source_lang_picker"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Bahasa Sumber", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(sourceLang, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = "Ke bahasa",
                    tint = MaterialTheme.colorScheme.primary
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { showTargetPicker = true }
                        .testTag("target_lang_picker"),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Bahasa Target", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(targetLang, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                }
            }

            // Mode Selection
            Text("Mode Studio", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TranslationMode.entries) { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = { mode = m },
                        label = { Text(m.label) }
                    )
                }
            }

            // Optional manual script fallback only if user wants to type/paste manually
            OutlinedTextField(
                value = rawScript,
                onValueChange = { rawScript = it },
                label = { Text("Skrip Manual (Opsional — dilewati jika pilih video)") },
                placeholder = { Text("Biarkan kosong untuk deteksi audio otomatis dari video.") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_project_script_input")
            )

            // AI Feature Toggles
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    ToggleRow("Voice Cloning (tiru suara asli)", voiceClone) { voiceClone = it }
                    ToggleRow("Speaker Diarization (multi-pembicara)", speakerDiarization) { speakerDiarization = it }
                    ToggleRow("Pertahankan Emosi & Intonasi", emotionPreserve) { emotionPreserve = it }
                    ToggleRow("Hapus Noise Latar Belakang", noiseRemoval) { noiseRemoval = it }
                    ToggleRow("Lip-Sync AI (opsional, config export)", lipSync) { lipSync = it }
                }
            }

            Button(
                onClick = {
                    val thumb = when (mode) {
                        TranslationMode.PODCAST -> "podcast"
                        TranslationMode.SHORTS -> "travel"
                        else -> "keynote"
                    }
                    onCreate(
                        title.ifBlank { "Proyek ${mode.label}" },
                        sourceLang,
                        targetLang,
                        mode,
                        durationSec,
                        sourceUri,
                        sourceUrl.trim(),
                        thumb,
                        rawScript.trim(),
                        voiceClone,
                        lipSync,
                        emotionPreserve,
                        speakerDiarization,
                        noiseRemoval
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("create_project_submit_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        rawScript.isNotBlank() -> "Buat & Terjemahkan Skrip AI"
                        sourceUri.isNotBlank() -> "Buat & Deteksi Audio Otomatis"
                        else -> "Buat Proyek & Buka Editor"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = "Pilih Bahasa Sumber",
            languages = LanguageCatalog.sourceLanguages,
            selected = sourceLang,
            onSelect = { sourceLang = it },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = "Pilih Bahasa Target",
            languages = LanguageCatalog.targetLanguages,
            selected = targetLang,
            onSelect = { targetLang = it },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
