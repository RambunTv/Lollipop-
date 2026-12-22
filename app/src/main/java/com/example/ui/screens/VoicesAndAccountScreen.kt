package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.LanguageCatalog
import com.example.data.VoiceGender
import com.example.data.VoiceProfile
import com.example.firebase.signOutUser
import com.example.ui.DataUiState
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.AmberPro
import com.example.ui.theme.CyanTosca
import com.example.util.TtsPreviewPlayer
import com.google.firebase.auth.FirebaseUser

@Composable
fun VoicesAndAccountScreen(
    currentUser: FirebaseUser?,
    voicesState: DataUiState<List<VoiceProfile>>,
    darkMode: Boolean,
    onToggleTheme: () -> Unit,
    onAddVoice: (VoiceProfile) -> Unit,
    onDeleteVoice: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ttsPlayer = remember(context) { TtsPreviewPlayer(context) }
    DisposableEffect(ttsPlayer) {
        onDispose { ttsPlayer.release() }
    }

    var showAddVoiceDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Pustaka Suara & Akun",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Google Account Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = (currentUser?.displayName ?: currentUser?.email ?: "C").take(1).uppercase(),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentUser?.displayName ?: "Kreator Cap Cus",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = currentUser?.email ?: "Akun Google terhubung",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { signOutUser(credentialManager, scope) },
                        modifier = Modifier.testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Keluar akun",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Theme Preference Card
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (darkMode) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Mode Tampilan", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (darkMode) "Dark Studio (#0A1628)" else "Light Minimalis",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(checked = darkMode, onCheckedChange = { onToggleTheme() })
                }
            }
        }

        // Custom Voice Library Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Custom Voice Library", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { showAddVoiceDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_voice_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        when (voicesState) {
            is DataUiState.Loading -> {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
            is DataUiState.Error -> {
                item {
                    Text(
                        text = voicesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            is DataUiState.Success -> {
                if (voicesState.data.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Belum ada suara kustom. Tambahkan profil suara untuk dubbing multi-speaker dan uji langsung dengan pratinjau TTS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(voicesState.data, key = { it.id }) { voice ->
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(voice.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${voice.language} • ${voice.tone} • ${VoiceGender.fromWire(voice.gender).label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (voice.cloneEnabled) {
                                        Text(
                                            "Voice Cloning Aktif",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanTosca
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        ttsPlayer.speak(
                                            text = voice.sampleText.ifBlank { "Halo, ini suara ${voice.name}" },
                                            languageLabel = voice.language,
                                            pitch = voice.pitch.toFloat(),
                                            speed = voice.speed.toFloat()
                                        )
                                    }
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = "Pratinjau suara", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { onDeleteVoice(voice.id) }) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Hapus suara")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Plans Overview (Free / Pro / Business)
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text("Paket Langganan Cap Cus", style = MaterialTheme.typography.titleMedium)
        }
        item {
            PlanCard(
                badge = "AKTIF",
                title = "Free Plan",
                price = "Gratis",
                accent = CyanTosca,
                features = listOf(
                    "Penyimpanan proyek cloud & pustaka suara (Firestore Free Tier)",
                    "AI Translation, Script Improver & Auto Chapter",
                    "Export subtitle SRT, VTT, ASS tanpa batas",
                    "Watermark Cap Cus pada preview & batas durasi standar"
                )
            )
        }
        item {
            PlanCard(
                badge = "PRO",
                title = "Pro Creator",
                price = "Rp149K / bln",
                accent = AmberPro,
                features = listOf(
                    "Tanpa watermark & export video hingga 4K",
                    "Durasi video hingga 2 jam per proyek",
                    "Batch translation & prioritas Lip-Sync AI cloud"
                )
            )
        }
        item {
            PlanCard(
                badge = "BUSINESS",
                title = "Business & Studio",
                price = "Rp499K / bln",
                accent = MaterialTheme.colorScheme.secondary,
                features = listOf(
                    "Workspace kolaborasi tim & shared voice library",
                    "Multi-speaker movie/series workflow",
                    "Akses API & dukungan prioritas"
                )
            )
        }
        item { Spacer(modifier = Modifier.height(24.dp)) }
    }

    if (showAddVoiceDialog) {
        AddVoiceDialog(
            onDismiss = { showAddVoiceDialog = false },
            onSave = { voice ->
                onAddVoice(voice)
                showAddVoiceDialog = false
            }
        )
    }
}

@Composable
private fun PlanCard(
    badge: String,
    title: String,
    price: String,
    accent: androidx.compose.ui.graphics.Color,
    features: List<String>
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                Surface(shape = RoundedCornerShape(999.dp), color = accent.copy(alpha = 0.16f)) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(price, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            features.forEach { feat ->
                Row(verticalAlignment = Alignment.Top) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(15.dp).padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(feat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun AddVoiceDialog(
    onDismiss: () -> Unit,
    onSave: (VoiceProfile) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("Bahasa Indonesia") }
    var tone by remember { mutableStateOf("Natural & Hangat") }
    var gender by remember { mutableStateOf(VoiceGender.MALE) }
    var cloneEnabled by remember { mutableStateOf(true) }
    var pitch by remember { mutableDoubleStateOf(1.0) }
    var speed by remember { mutableDoubleStateOf(1.0) }
    var showLangPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Profil Suara") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Suara") },
                    placeholder = { Text("Contoh: Host Podcast Raka") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showLangPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Bahasa: $language")
                }
                OutlinedTextField(
                    value = tone,
                    onValueChange = { tone = it },
                    label = { Text("Karakter / Emosi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VoiceGender.entries.forEach { g ->
                        FilterChip(
                            selected = gender == g,
                            onClick = { gender = g },
                            label = { Text(g.label) }
                        )
                    }
                }
                Text("Pitch: ${"%.2f".format(pitch)}x", style = MaterialTheme.typography.labelSmall)
                Slider(value = pitch.toFloat(), onValueChange = { pitch = it.toDouble() }, valueRange = 0.6f..1.5f)
                Text("Kecepatan: ${"%.2f".format(speed)}x", style = MaterialTheme.typography.labelSmall)
                Slider(value = speed.toFloat(), onValueChange = { speed = it.toDouble() }, valueRange = 0.7f..1.4f)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mode Voice Clone", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = cloneEnabled, onCheckedChange = { cloneEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        VoiceProfile(
                            name = name.ifBlank { "Suara Kustom" },
                            language = language,
                            tone = tone.ifBlank { "Natural" },
                            gender = gender.wireName,
                            cloneEnabled = cloneEnabled,
                            pitch = pitch,
                            speed = speed
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )

    if (showLangPicker) {
        LanguagePickerDialog(
            title = "Pilih Bahasa Suara",
            languages = LanguageCatalog.targetLanguages,
            selected = language,
            onSelect = { language = it },
            onDismiss = { showLangPicker = false }
        )
    }
}
