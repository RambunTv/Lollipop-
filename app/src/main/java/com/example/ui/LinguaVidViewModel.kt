package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiTranslationService
import com.example.data.LinguaVidRepository
import com.example.data.ProjectStatus
import com.example.data.SubtitleSegment
import com.example.data.TranslationMode
import com.example.data.VideoChapter
import com.example.data.VideoProject
import com.example.data.VoiceProfile
import com.example.data.formatTimecode
import com.example.util.AudioExtractor
import com.example.util.DEFAULT_SCAN_WINDOW_SEC
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class AiProgressState(
    val active: Boolean = false,
    val label: String = "",
    val progress: Float = 0f,
    val etaSeconds: Int = 0
)

class LinguaVidViewModel(
    private val repository: LinguaVidRepository,
    private val aiService: AiTranslationService,
    private val appContext: Context,
    private val currentUserId: String = "local"
) : ViewModel() {

    val projectsState: StateFlow<DataUiState<List<VideoProject>>> =
        repository.observeProjects()
            .map<List<VideoProject>, DataUiState<List<VideoProject>>> { DataUiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local projects", error)
                emit(DataUiState.Error(error.message ?: "Gagal memuat proyek lokal."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    val voicesState: StateFlow<DataUiState<List<VoiceProfile>>> =
        repository.observeVoices()
            .map<List<VoiceProfile>, DataUiState<List<VoiceProfile>>> { DataUiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                Log.w(TAG, "Error observing local voices", error)
                emit(DataUiState.Error(error.message ?: "Gagal memuat pustaka suara."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = DataUiState.Loading
            )

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _aiProgress = MutableStateFlow(AiProgressState())
    val aiProgress: StateFlow<AiProgressState> = _aiProgress.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var progressTickerJob: Job? = null

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun selectProject(projectId: String?) {
        _selectedProjectId.value = projectId
    }

    private fun startProgress(label: String, estimatedSeconds: Int) {
        progressTickerJob?.cancel()
        _aiProgress.value = AiProgressState(
            active = true,
            label = label,
            progress = 0.1f,
            etaSeconds = estimatedSeconds
        )
        progressTickerJob = viewModelScope.launch {
            var elapsed = 0
            while (elapsed < estimatedSeconds + 20) {
                delay(700L)
                elapsed += 1
                val p = (0.1f + (elapsed.toFloat() / (estimatedSeconds + 6f)) * 0.82f).coerceAtMost(0.92f)
                val eta = (estimatedSeconds - elapsed).coerceAtLeast(2)
                _aiProgress.value = AiProgressState(
                    active = true,
                    label = label,
                    progress = p,
                    etaSeconds = eta
                )
            }
        }
    }

    private fun stopProgress(successMessage: String? = null) {
        progressTickerJob?.cancel()
        _aiProgress.value = AiProgressState(active = false, progress = 1f)
        if (successMessage != null) _bannerMessage.value = successMessage
    }

    fun createProjectAndMaybeTranslate(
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
        noiseRemoval: Boolean,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val initialSegments = if (rawScript.isNotBlank()) {
                rawScript.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .take(30)
                    .mapIndexed { idx, line ->
                        SubtitleSegment(
                            startSec = idx * 4.0,
                            endSec = (idx + 1) * 4.0,
                            speaker = if (speakerDiarization && idx % 2 == 1) "Speaker 2" else "Speaker 1",
                            originalText = line,
                            translatedText = "",
                            emotion = "Neutral"
                        )
                    }
            } else {
                emptyList()
            }

            val draftProject = VideoProject(
                userId = currentUserId,
                title = title.ifBlank { "Proyek Video AI" },
                sourceLang = sourceLang,
                targetLang = targetLang,
                mode = mode.wireName,
                status = if (rawScript.isNotBlank() || sourceUri.isNotBlank()) {
                    ProjectStatus.PROCESSING.wireName
                } else {
                    ProjectStatus.DRAFT.wireName
                },
                durationSec = durationSec.coerceIn(5L, 7200L),
                trimStartSec = 0L,
                trimEndSec = durationSec.coerceIn(5L, 7200L),
                cropRatio = if (mode == TranslationMode.SHORTS) "9:16" else "16:9",
                dubbingEnabled = true,
                lipSyncEnabled = lipSync,
                voiceCloneEnabled = voiceClone,
                emotionPreserve = emotionPreserve,
                noiseRemoval = noiseRemoval,
                dualSubtitle = true,
                sourceUri = sourceUri,
                sourceUrl = sourceUrl,
                thumbnailKey = thumbnailKey,
                segments = initialSegments,
                chapters = listOf(VideoChapter(0L, "Pembukaan"))
            )

            val createRes = repository.createProject(draftProject)
            createRes.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Gagal membuat proyek."
                return@launch
            }
            val newId = createRes.getOrNull() ?: return@launch
            _selectedProjectId.value = newId
            onCreated(newId)

            val createdProject = draftProject.copy(id = newId)
            when {
                rawScript.isNotBlank() -> {
                    runAiTranslation(createdProject, rawScript, speakerDiarization)
                }
                sourceUri.isNotBlank() -> {
                    runAudioAutoTranslate(
                        project = createdProject,
                        startSec = 0.0,
                        append = false,
                        speakerDiarization = speakerDiarization
                    )
                }
                else -> {
                    _bannerMessage.value = "Proyek siap. Pilih video lokal untuk deteksi audio otomatis atau masukkan dialog."
                }
            }
        }
    }

    fun loadTemplateProject(templateKey: String, onCreated: (String) -> Unit) {
        viewModelScope.launch {
            val template = when (templateKey) {
                "podcast" -> VideoProject(
                    userId = currentUserId,
                    title = "Podcast AI & Masa Depan Kreator",
                    sourceLang = "Bahasa Indonesia",
                    targetLang = "English (US)",
                    mode = TranslationMode.PODCAST.wireName,
                    status = ProjectStatus.READY.wireName,
                    durationSec = 24,
                    trimStartSec = 0,
                    trimEndSec = 24,
                    cropRatio = "16:9",
                    thumbnailKey = "podcast",
                    voiceCloneEnabled = true,
                    emotionPreserve = true,
                    noiseRemoval = true,
                    dualSubtitle = true,
                    bgMusicName = "Podcast Hangat",
                    segments = listOf(
                        SubtitleSegment(0.0, 6.0, "Speaker 1", "Selamat datang kembali di studio. Hari ini kita bahas bagaimana AI mengubah produksi konten.", "Welcome back to the studio. Today we discuss how AI transforms content production.", "Warm"),
                        SubtitleSegment(6.0, 12.0, "Speaker 2", "Yang paling menarik, kreator lokal sekarang bisa menjangkau audiens global dalam hitungan menit.", "What is most exciting is that local creators can now reach global audiences in minutes.", "Excited"),
                        SubtitleSegment(12.0, 18.0, "Speaker 1", "Dengan voice cloning dan emosi yang terjaga, suara dubbing tidak lagi terasa kaku.", "With voice cloning and preserved emotion, dubbed voices no longer sound robotic.", "Calm"),
                        SubtitleSegment(18.0, 24.0, "Speaker 2", "Betul sekali! Mari kita dengarkan perbandingan langsung bahasa asli dan terjemahannya.", "Exactly! Let us listen to a side-by-side comparison of the original and translated track.", "Warm")
                    ),
                    chapters = listOf(
                        VideoChapter(0L, "Pembukaan Studio"),
                        VideoChapter(6L, "Dampak Global AI"),
                        VideoChapter(18L, "Perbandingan Audio")
                    )
                )
                "travel" -> VideoProject(
                    userId = currentUserId,
                    title = "Vlog Senja Pesisir Kota (Shorts)",
                    sourceLang = "English (US)",
                    targetLang = "Bahasa Indonesia",
                    mode = TranslationMode.SHORTS.wireName,
                    status = ProjectStatus.READY.wireName,
                    durationSec = 18,
                    trimStartSec = 0,
                    trimEndSec = 18,
                    cropRatio = "9:16",
                    thumbnailKey = "travel",
                    voiceCloneEnabled = true,
                    lipSyncEnabled = true,
                    emotionPreserve = true,
                    dualSubtitle = true,
                    bgMusicName = "Upbeat Shorts",
                    segments = listOf(
                        SubtitleSegment(0.0, 6.0, "Speaker 1", "The city lights look unreal right after sunset along the boardwalk.", "Lampu kota terlihat luar biasa indah tepat setelah matahari terbenam di tepi dermaga.", "Excited"),
                        SubtitleSegment(6.0, 12.0, "Speaker 1", "I brought my wireless mic so you can hear the harbor breeze clearly.", "Aku bawa mikrofon nirkabel supaya kamu bisa dengar suasana angin pelabuhan dengan jernih.", "Warm"),
                        SubtitleSegment(12.0, 18.0, "Speaker 1", "Save this spot for your next evening walk!", "Simpan lokasi ini untuk jalan sore kamu berikutnya!", "Cheerful")
                    ),
                    chapters = listOf(
                        VideoChapter(0L, "Suasana Senja"),
                        VideoChapter(12L, "Rekomendasi Spot")
                    )
                )
                else -> VideoProject(
                    userId = currentUserId,
                    title = "Keynote Inovasi Teknologi 2026",
                    sourceLang = "Bahasa Indonesia",
                    targetLang = "日本語 (Japanese)",
                    mode = TranslationMode.STANDARD.wireName,
                    status = ProjectStatus.READY.wireName,
                    durationSec = 20,
                    trimStartSec = 0,
                    trimEndSec = 20,
                    cropRatio = "16:9",
                    thumbnailKey = "keynote",
                    voiceCloneEnabled = true,
                    emotionPreserve = true,
                    noiseRemoval = true,
                    dualSubtitle = true,
                    bgMusicName = "Ambient Tech",
                    segments = listOf(
                        SubtitleSegment(0.0, 7.0, "Speaker 1", "Terima kasih telah hadir. Hari ini kita meluncurkan generasi baru kolaborasi lintas bahasa.", "お越しいただきありがとうございます。本日は多言語コラボレーションの新世代を発表します。", "Confident"),
                        SubtitleSegment(7.0, 14.0, "Speaker 1", "Setiap ide hebat layak dipahami di seluruh dunia tanpa hambatan bahasa.", "すべての素晴らしいアイデアは、言葉の壁なく世界中で理解される価値があります。", "Inspiring"),
                        SubtitleSegment(14.0, 20.0, "Speaker 1", "Mari kita bangun masa depan digital bersama.", "共にデジタルの未来を築きましょう。", "Warm")
                    ),
                    chapters = listOf(
                        VideoChapter(0L, "Sambutan Pembuka"),
                        VideoChapter(7L, "Visi Lintas Bahasa")
                    )
                )
            }

            repository.createProject(template)
                .onSuccess { newId ->
                    _selectedProjectId.value = newId
                    _bannerMessage.value = "Template \"${template.title}\" ditambahkan ke proyek Anda."
                    onCreated(newId)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Gagal memuat template."
                }
        }
    }

    fun saveProject(project: VideoProject, message: String? = null) {
        viewModelScope.launch {
            repository.updateProject(project)
                .onSuccess { if (message != null) _bannerMessage.value = message }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan perubahan." }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess {
                    if (_selectedProjectId.value == projectId) _selectedProjectId.value = null
                    _bannerMessage.value = "Proyek berhasil dihapus."
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Gagal menghapus proyek."
                }
        }
    }

    fun runAudioAutoTranslate(
        project: VideoProject,
        startSec: Double = 0.0,
        append: Boolean = false,
        speakerDiarization: Boolean = true
    ) {
        if (project.sourceUri.isBlank()) {
            _errorMessage.value = "Video belum terhubung ke file perangkat. Pilih video dari Galeri atau File Manager agar AI bisa mendeteksi audionya."
            return
        }
        viewModelScope.launch {
            val endHint = minOf(
                project.durationSec.coerceAtLeast(10L).toDouble(),
                startSec + DEFAULT_SCAN_WINDOW_SEC
            )
            startProgress(
                "Mengekstrak audio (${formatTimecode(startSec)}–${formatTimecode(endHint)})...",
                estimatedSeconds = 5
            )
            val extractedRes = AudioExtractor.extractAudioChunk(
                context = appContext,
                uriString = project.sourceUri,
                startSec = startSec,
                maxWindowSec = DEFAULT_SCAN_WINDOW_SEC
            )
            val extracted = extractedRes.getOrElse { err ->
                stopProgress()
                _errorMessage.value = err.localizedMessage ?: "Gagal mengekstrak audio dari video."
                return@launch
            }

            startProgress(
                "AI mendengarkan & mengoreksi dialog (${formatTimecode(extracted.windowStartSec)}–${formatTimecode(extracted.windowEndSec)})...",
                estimatedSeconds = 12
            )

            val aiResult = aiService.transcribeAndTranslateAudio(
                audioBytes = extracted.bytes,
                mimeType = extracted.mimeType,
                sourceLangHint = project.sourceLang,
                targetLang = project.targetLang,
                mode = TranslationMode.fromWire(project.mode),
                emotionPreserve = project.emotionPreserve,
                speakerDiarization = speakerDiarization,
                offsetSec = extracted.windowStartSec
            )

            aiResult.onSuccess { out ->
                val cleanedExisting = if (append) {
                    project.segments.filterNot {
                        it.originalText.startsWith("Masukkan atau tempel transkrip")
                    }.filter { it.endSec <= extracted.windowStartSec + 0.5 || it.startSec >= extracted.windowEndSec - 0.5 }
                } else {
                    emptyList()
                }
                val merged = (cleanedExisting + out.segments).sortedBy { it.startSec }
                val actualTotalSec = maxOf(
                    project.durationSec,
                    extracted.totalDurationSec.toLong(),
                    merged.maxOfOrNull { it.endSec }?.toLong() ?: 0L
                ).coerceAtLeast(10L)

                val detectedLang = out.detectedSourceLang.ifBlank { project.sourceLang }
                val updated = project.copy(
                    sourceLang = if (project.sourceLang == "Auto-detect" || !append) detectedLang else project.sourceLang,
                    segments = merged,
                    durationSec = actualTotalSec,
                    trimEndSec = if (project.trimEndSec <= 0L || project.trimEndSec == project.durationSec) {
                        actualTotalSec
                    } else {
                        minOf(project.trimEndSec, actualTotalSec)
                    },
                    status = if (merged.isNotEmpty()) ProjectStatus.READY.wireName else ProjectStatus.DRAFT.wireName
                )
                repository.updateProject(updated)
                    .onSuccess {
                        val rangeLabel = "${formatTimecode(extracted.windowStartSec)}–${formatTimecode(extracted.windowEndSec)}"
                        val msg = when {
                            out.segments.isEmpty() -> "Tidak ada dialog ucapan yang terdeteksi pada rentang $rangeLabel."
                            extracted.hasMoreAudio -> "Terdeteksi ${out.segments.size} dialog ($rangeLabel) • Bahasa: $detectedLang. Ketuk 'Lanjut Deteksi' untuk bagian berikutnya."
                            else -> "Selesai! ${out.segments.size} dialog terdeteksi & diterjemahkan ($detectedLang → ${project.targetLang})."
                        }
                        stopProgress(msg)
                    }
                    .onFailure { err ->
                        stopProgress()
                        _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan hasil deteksi audio."
                    }
            }.onFailure { err ->
                stopProgress()
                _errorMessage.value = err.localizedMessage ?: "Gagal mendeteksi audio dengan Gemini AI."
            }
        }
    }

    fun runAiTranslation(
        project: VideoProject,
        rawScript: String,
        speakerDiarization: Boolean = true
    ) {
        if (rawScript.isBlank()) {
            _errorMessage.value = "Isi skrip dialog terlebih dahulu untuk diterjemahkan AI."
            return
        }
        viewModelScope.launch {
            startProgress("Menerjemahkan dengan Gemini AI...", estimatedSeconds = 8)
            val result = aiService.translateScript(
                rawScript = rawScript,
                sourceLang = project.sourceLang,
                targetLang = project.targetLang,
                mode = TranslationMode.fromWire(project.mode),
                emotionPreserve = project.emotionPreserve,
                speakerDiarization = speakerDiarization
            )
            result.onSuccess { out ->
                val computedDuration = out.segments.maxOfOrNull { it.endSec }?.toLong()
                    ?.coerceAtLeast(10L) ?: project.durationSec
                val updated = project.copy(
                    sourceLang = if (project.sourceLang == "Auto-detect") out.detectedSourceLang else project.sourceLang,
                    segments = out.segments,
                    durationSec = maxOf(project.durationSec, computedDuration),
                    trimEndSec = maxOf(project.trimEndSec, computedDuration),
                    status = ProjectStatus.READY.wireName
                )
                repository.updateProject(updated)
                    .onSuccess {
                        stopProgress("Terjemahan AI selesai (${out.segments.size} segmen).")
                    }
                    .onFailure { err ->
                        stopProgress()
                        _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan hasil terjemahan."
                    }
            }.onFailure { err ->
                stopProgress()
                _errorMessage.value = err.localizedMessage ?: "Gagal menerjemahkan dengan Firebase AI Logic."
            }
        }
    }

    fun runAiScriptImprover(project: VideoProject) {
        if (project.segments.isEmpty()) {
            _errorMessage.value = "Belum ada segmen subtitle untuk disempurnakan."
            return
        }
        viewModelScope.launch {
            startProgress("AI Script Improver sedang memoles dialog...", estimatedSeconds = 7)
            val result = aiService.improveScript(
                segments = project.segments,
                targetLang = project.targetLang,
                emotionPreserve = project.emotionPreserve
            )
            result.onSuccess { improved ->
                val updated = project.copy(
                    segments = improved,
                    status = ProjectStatus.READY.wireName
                )
                repository.updateProject(updated)
                    .onSuccess { stopProgress("Skrip berhasil disempurnakan agar lebih natural!") }
                    .onFailure { err ->
                        stopProgress()
                        _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan skrip."
                    }
            }.onFailure { err ->
                stopProgress()
                _errorMessage.value = err.localizedMessage ?: "AI Script Improver gagal."
            }
        }
    }

    fun runAutoChapters(project: VideoProject) {
        if (project.segments.isEmpty()) {
            _errorMessage.value = "Tambahkan segmen dialog terlebih dahulu untuk membuat chapter."
            return
        }
        viewModelScope.launch {
            startProgress("Membuat Auto Chapter & Timestamp...", estimatedSeconds = 6)
            val result = aiService.generateChapters(
                segments = project.segments,
                outputLang = project.targetLang
            )
            result.onSuccess { chapters ->
                repository.updateProject(project.copy(chapters = chapters))
                    .onSuccess { stopProgress("${chapters.size} chapter otomatis berhasil dibuat.") }
                    .onFailure { err ->
                        stopProgress()
                        _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan chapter."
                    }
            }.onFailure { err ->
                stopProgress()
                _errorMessage.value = err.localizedMessage ?: "Auto Chapter gagal."
            }
        }
    }

    fun addCustomVoice(voice: VoiceProfile) {
        viewModelScope.launch {
            repository.createVoice(voice)
                .onSuccess { _bannerMessage.value = "Suara \"${voice.name}\" disimpan ke pustaka." }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Gagal menyimpan suara." }
        }
    }

    fun deleteCustomVoice(voiceId: String) {
        viewModelScope.launch {
            repository.deleteVoice(voiceId)
                .onSuccess { _bannerMessage.value = "Profil suara dihapus." }
                .onFailure { err -> _errorMessage.value = err.localizedMessage ?: "Gagal menghapus suara." }
        }
    }

    override fun onCleared() {
        super.onCleared()
        progressTickerJob?.cancel()
    }

    private companion object {
        const val TAG = "LinguaVidVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
