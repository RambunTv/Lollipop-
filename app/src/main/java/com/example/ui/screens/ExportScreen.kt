package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.ExportQuality
import com.example.data.ExportType
import com.example.data.ProjectStatus
import com.example.data.SubtitleExporter
import com.example.data.SubtitleFormat
import com.example.data.VideoProject
import com.example.data.formatTimecode
import com.example.ui.components.resolveThumbnailRes
import com.example.ui.theme.AmberPro
import com.example.ui.theme.CyanTosca
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyDeep

@Composable
fun ExportScreen(
    project: VideoProject?,
    onGoHome: () -> Unit,
    onSaveProject: (VideoProject, String?) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (project == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.Subtitles,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "Pilih proyek terlebih dahulu untuk export & bagikan",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onGoHome) { Text("Kembali ke Beranda") }
            }
        }
        return
    }

    val context = LocalContext.current
    var format by remember { mutableStateOf(SubtitleFormat.SRT) }
    var quality by remember(project.id) { mutableStateOf(ExportQuality.fromWire(project.exportQuality)) }
    var exportType by remember(project.id) { mutableStateOf(ExportType.fromWire(project.exportType)) }
    var sharedNote by remember(project.id) { mutableStateOf(project.sharedNote) }

    val exportedText = remember(project, format) {
        SubtitleExporter.export(project, format)
    }

    val saveFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(exportedText.toByteArray(Charsets.UTF_8))
                }
                onSaveProject(
                    project.copy(
                        exportQuality = quality.wireName,
                        exportType = exportType.wireName,
                        sharedNote = sharedNote,
                        status = ProjectStatus.EXPORTED.wireName
                    ),
                    "File .${format.extension} berhasil disimpan!"
                )
            } catch (e: Exception) {
                onShowMessage("Gagal menyimpan file: ${e.localizedMessage}")
            }
        }
    }

    fun copyToClipboard(label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        onShowMessage("$label disalin ke clipboard.")
    }

    fun shareText(title: String, text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        context.startActivity(Intent.createChooser(sendIntent, "Bagikan ke TikTok / YouTube / WhatsApp / Tim"))
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Hasil & Export Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Ekspor subtitle nyata (SRT/VTT/ASS) & konfigurasi dubbing proyek Anda.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Summary Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(104.dp)
                            .height(74.dp)
                            .clip(RoundedCornerShape(12.dp))
                    ) {
                        Image(
                            painter = painterResource(id = resolveThumbnailRes(project.thumbnailKey)),
                            contentDescription = project.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = NavyDeep.copy(alpha = 0.8f),
                            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                        ) {
                            Text(
                                text = formatTimecode(project.durationSec.toDouble()),
                                style = MaterialTheme.typography.labelSmall,
                                color = CyanTosca,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            "${project.sourceLang} → ${project.targetLang}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "${project.segments.size} segmen • ${project.chapters.size} chapter • ${project.cropRatio}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Export Type Selection
        item {
            Text("Jenis Output", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportType.entries.forEach { type ->
                    val selected = exportType == type
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                exportType = type
                                onSaveProject(project.copy(exportType = type.wireName), null)
                            },
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                type.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                type.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quality Selection
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kualitas Resolusi", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportQuality.entries.forEach { q ->
                        FilterChip(
                            selected = quality == q,
                            onClick = {
                                quality = q
                                onSaveProject(project.copy(exportQuality = q.wireName), null)
                            },
                            label = {
                                Text(if (q.isPro) "${q.wireName} (Pro)" else q.wireName)
                            }
                        )
                    }
                }
                if (quality == ExportQuality.UHD_4K) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = AmberPro.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Free Plan mengekspor konfigurasi 4K dengan tanda watermark Cap Cus (upgrade ke Pro untuk tanpa watermark).",
                            style = MaterialTheme.typography.bodySmall,
                            color = AmberPro,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Subtitle Code Preview (SRT / VTT / ASS)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("File Subtitle Siap Ekspor", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SubtitleFormat.entries.forEach { f ->
                            FilterChip(
                                selected = format == f,
                                onClick = { format = f },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(NavyDeep)
                        .padding(12.dp)
                ) {
                    Text(
                        text = exportedText.ifBlank { "(Belum ada segmen subtitle — buka Editor untuk menerjemahkan.)" },
                        fontFamily = JetBrainsMono,
                        color = Color(0xFFD6E6F7),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 12
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyToClipboard("Subtitle ${format.label}", exportedText) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("export_copy_subtitle_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin")
                    }
                    Button(
                        onClick = {
                            val safeName = project.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                            saveFileLauncher.launch("${safeName.ifBlank { "capcus" }}.${format.extension}")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("export_save_file_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Simpan .${format.label}")
                    }
                }
            }
        }

        // Team Collaboration & Direct Share
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kolaborasi Tim & Bagikan Langsung", style = MaterialTheme.typography.titleSmall)
                    }
                    OutlinedTextField(
                        value = sharedNote,
                        onValueChange = { sharedNote = it },
                        label = { Text("Catatan revisi / instruksi tim") },
                        placeholder = { Text("Contoh: Cek intonasi menit 00:12 sebelum upload YouTube.") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            val updated = project.copy(
                                sharedNote = sharedNote,
                                exportQuality = quality.wireName,
                                exportType = exportType.wireName,
                                status = ProjectStatus.EXPORTED.wireName
                            )
                            onSaveProject(updated, null)
                            shareText(
                                project.title,
                                SubtitleExporter.buildProjectShareSummary(updated)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("export_share_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bagikan ke TikTok / YouTube / WhatsApp / Tim", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}
