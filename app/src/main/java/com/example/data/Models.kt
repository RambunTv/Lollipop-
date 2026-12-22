package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TranslationMode(val wireName: String, val label: String, val subtitle: String) {
    STANDARD("STANDARD", "Standar", "Video umum, edukasi & tutorial"),
    REALTIME("REALTIME", "Real-Time", "Alur cepat untuk live & streaming"),
    BATCH("BATCH", "Batch", "Antrean terjemahan banyak video"),
    PODCAST("PODCAST", "Podcast", "Multi-speaker & diarization"),
    MOVIE("MOVIE", "Film / Seri", "Deteksi adegan & intonasi drama"),
    SHORTS("SHORTS", "Shorts/Reels", "Optimasi vertikal 9:16 otomatis");

    companion object {
        fun fromWire(value: String?): TranslationMode =
            entries.firstOrNull { it.wireName == value } ?: STANDARD
    }
}

enum class ProjectStatus(val wireName: String, val label: String) {
    DRAFT("DRAFT", "Draf"),
    PROCESSING("PROCESSING", "Diproses"),
    READY("READY", "Siap Export"),
    EXPORTED("EXPORTED", "Diekspor");

    companion object {
        fun fromWire(value: String?): ProjectStatus =
            entries.firstOrNull { it.wireName == value } ?: DRAFT
    }
}

enum class ExportQuality(val wireName: String, val isPro: Boolean) {
    HD_720("720p", false),
    FHD_1080("1080p", false),
    UHD_4K("4K", true);

    companion object {
        fun fromWire(value: String?): ExportQuality =
            entries.firstOrNull { it.wireName == value } ?: FHD_1080
    }
}

enum class ExportType(val wireName: String, val label: String, val detail: String) {
    VIDEO_DUBBING("VIDEO_DUBBING", "Video + Dubbing", "Video dengan suara terjemahan & opsi subtitle"),
    VIDEO_SUBTITLE("VIDEO_SUBTITLE", "Video + Subtitle", "Audio asli dipertahankan dengan subtitle"),
    SUBTITLE_ONLY("SUBTITLE_ONLY", "Subtitle Saja", "Export file teks SRT, VTT, atau ASS"),
    AUDIO_ONLY("AUDIO_ONLY", "Audio Saja", "Track suara dubbing siap podcast/editing");

    companion object {
        fun fromWire(value: String?): ExportType =
            entries.firstOrNull { it.wireName == value } ?: VIDEO_DUBBING
    }
}

enum class SubtitlePosition(val wireName: String, val label: String) {
    BOTTOM("BOTTOM", "Bawah"),
    CENTER("CENTER", "Tengah"),
    TOP("TOP", "Atas");

    companion object {
        fun fromWire(value: String?): SubtitlePosition =
            entries.firstOrNull { it.wireName == value } ?: BOTTOM
    }
}

enum class VoiceGender(val wireName: String, val label: String) {
    MALE("MALE", "Pria"),
    FEMALE("FEMALE", "Wanita"),
    NEUTRAL("NEUTRAL", "Netral");

    companion object {
        fun fromWire(value: String?): VoiceGender =
            entries.firstOrNull { it.wireName == value } ?: NEUTRAL
    }
}

enum class SubtitleFormat(val extension: String, val label: String) {
    SRT("srt", "SRT"),
    VTT("vtt", "VTT"),
    ASS("ass", "ASS")
}

@Keep
@IgnoreExtraProperties
data class SubtitleSegment(
    val startSec: Double = 0.0,
    val endSec: Double = 4.0,
    val speaker: String = "Speaker 1",
    val originalText: String = "",
    val translatedText: String = "",
    val emotion: String = "Neutral"
) {
    fun toMap(): Map<String, Any> = mapOf(
        "startSec" to startSec.coerceAtLeast(0.0),
        "endSec" to endSec.coerceAtLeast(startSec + 0.5),
        "speaker" to speaker.ifBlank { "Speaker 1" }.take(40),
        "originalText" to originalText.take(600),
        "translatedText" to translatedText.take(600),
        "emotion" to emotion.ifBlank { "Neutral" }.take(30)
    )
}

enum class VideoFilterPreset(val wireName: String, val label: String) {
    ORIGINAL("ORIGINAL", "Asli"),
    CINEMA("CINEMA", "Cinema"),
    TEAL_ORANGE("TEAL_ORANGE", "Teal & Orange"),
    WARM("WARM", "Hangat"),
    COOL("COOL", "Dingin"),
    VIVID("VIVID", "Cerah"),
    MOODY("MOODY", "Moody"),
    BW("BW", "Hitam Putih");

    companion object {
        fun fromWire(value: String?): VideoFilterPreset =
            entries.firstOrNull { it.wireName == value } ?: ORIGINAL
    }
}

enum class TransitionPreset(val wireName: String, val label: String) {
    NONE("NONE", "Tanpa"),
    FADE("FADE", "Fade"),
    DISSOLVE("DISSOLVE", "Dissolve"),
    SLIDE("SLIDE", "Geser"),
    ZOOM("ZOOM", "Zoom");

    companion object {
        fun fromWire(value: String?): TransitionPreset =
            entries.firstOrNull { it.wireName == value } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class VideoClip(
    val startSec: Double = 0.0,
    val endSec: Double = 10.0,
    val label: String = "Klip 1",
    val speed: Double = 1.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "startSec" to startSec.coerceAtLeast(0.0),
        "endSec" to endSec.coerceAtLeast(startSec + 0.5),
        "label" to label.ifBlank { "Klip" }.take(40),
        "speed" to speed.coerceIn(0.25, 4.0)
    )
}

@Keep
@IgnoreExtraProperties
data class VideoChapter(
    val startSec: Long = 0L,
    val title: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "startSec" to startSec.coerceAtLeast(0L),
        "title" to title.ifBlank { "Babak" }.take(80)
    )
}

@Keep
@IgnoreExtraProperties
data class VideoProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceLang: String = "Auto-detect",
    val targetLang: String = "English (US)",
    val mode: String = TranslationMode.STANDARD.wireName,
    val status: String = ProjectStatus.DRAFT.wireName,
    val durationSec: Long = 60L,
    val dubbingEnabled: Boolean = true,
    val lipSyncEnabled: Boolean = false,
    val voiceCloneEnabled: Boolean = true,
    val emotionPreserve: Boolean = true,
    val noiseRemoval: Boolean = true,
    val dualSubtitle: Boolean = true,
    val burnInSubtitle: Boolean = true,
    val originalVolume: Double = 0.25,
    val dubbingVolume: Double = 0.95,
    val bgMusicVolume: Double = 0.15,
    val bgMusicName: String = "Tanpa Musik",
    val trimStartSec: Long = 0L,
    val trimEndSec: Long = 60L,
    val cropRatio: String = "16:9",
    val subtitlePosition: String = SubtitlePosition.BOTTOM.wireName,
    val subtitleColorHex: String = "#FFFFFF",
    val subtitleFontSize: Long = 16L,
    val subtitleBgOpacity: Double = 0.65,
    val exportQuality: String = ExportQuality.FHD_1080.wireName,
    val exportType: String = ExportType.VIDEO_DUBBING.wireName,
    val sourceUri: String = "",
    val sourceUrl: String = "",
    val thumbnailKey: String = "keynote",
    val sharedNote: String = "",
    val segments: List<SubtitleSegment> = emptyList(),
    val chapters: List<VideoChapter> = emptyList(),
    val clips: List<VideoClip> = emptyList(),
    val playbackSpeed: Double = 1.0,
    val rotationDeg: Long = 0L,
    val flipHorizontal: Boolean = false,
    val cropZoom: Double = 1.0,
    val cropOffsetX: Double = 0.0,
    val cropOffsetY: Double = 0.0,
    val filterPreset: String = VideoFilterPreset.ORIGINAL.wireName,
    val brightness: Double = 0.0,
    val contrast: Double = 1.0,
    val saturation: Double = 1.0,
    val transitionPreset: String = TransitionPreset.NONE.wireName,
    val overlayText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VoiceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val language: String = "Bahasa Indonesia",
    val tone: String = "Natural & Hangat",
    val gender: String = VoiceGender.NEUTRAL.wireName,
    val cloneEnabled: Boolean = false,
    val pitch: Double = 1.0,
    val speed: Double = 1.0,
    val sampleText: String = "Halo, ini adalah pratinjau suara Cap Cus AI.",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object LanguageCatalog {
    val supportedFormats = listOf("MP4", "MOV", "MKV", "AVI", "WebM")

    val bgMusicPresets = listOf(
        "Tanpa Musik",
        "Ambient Tech",
        "Lo-Fi Fokus",
        "Sinematik Halus",
        "Podcast Hangat",
        "Upbeat Shorts"
    )

    val subtitleColorPresets = listOf(
        "#FFFFFF" to "Putih",
        "#00E5C4" to "Tosca",
        "#FFE066" to "Kuning",
        "#7CE8FF" to "Cyan"
    )

    val cropRatios = listOf("16:9", "9:16", "1:1", "4:5", "4:3", "21:9")
    val speedPresets = listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0, 3.0)

    val sourceLanguages = listOf(
        "Auto-detect",
        "Bahasa Indonesia",
        "Basa Jawa",
        "Basa Sunda",
        "Bahasa Melayu",
        "English (US)",
        "English (UK)",
        "Mandarin (中文)",
        "日本語 (Japanese)",
        "한국어 (Korean)",
        "العربية (Arabic)",
        "Español",
        "Français",
        "Deutsch",
        "Português",
        "हिन्दी (Hindi)",
        "ไทย (Thai)",
        "Tiếng Việt",
        "Tagalog",
        "Русский",
        "Italiano",
        "Nederlands",
        "Türkçe",
        "Polski",
        "Svenska",
        "Dansk",
        "Norsk",
        "Suomi",
        "Ελληνικά",
        "עברית",
        "فارسی",
        "বাংলা (Bengali)",
        "தமிழ் (Tamil)",
        "తెలుగు (Telugu)",
        "اردو (Urdu)",
        "Bahasa Bali",
        "Bahasa Minang",
        "Bahasa Bugis",
        "Bahasa Batak",
        "Bahasa Aceh",
        "Bahasa Madura",
        "Català",
        "Čeština",
        "Magyar",
        "Română",
        "Українська",
        "Српски",
        "Hrvatski",
        "Slovenčina",
        "Български",
        "Kiswahili",
        "Hausa",
        "Yorùbá",
        "Afrikaans",
        "ქართული",
        "Հայերեն",
        "မြန်မာ (Burmese)",
        "ខ្មែរ (Khmer)",
        "ລາວ (Lao)",
        "नेपाली (Nepali)",
        "සිංහල (Sinhala)",
        "മലയാളം",
        "ಕನ್ನಡ",
        "ગુજરાતી",
        "मराठी",
        "ਪੰਜਾਬੀ",
        "Gaeilge",
        "Cymraeg",
        "Íslenska",
        "Lietuvių",
        "Latviešu",
        "Eesti",
        "Shqip",
        "Bosanski",
        "Makedonski",
        "Slovenščina",
        "Қазақша",
        "Oʻzbek",
        "Монгол",
        "Azərbaycan",
        "Kurdî",
        "Amharic",
        "Somali",
        "Zulu",
        "Xhosa",
        "Malagasy",
        "Esperanto",
        "Basque",
        "Galician",
        "Malti",
        "Kreyòl Ayisyen",
        "Jawa Krama",
        "Sunda Halus",
        "Mandarin (TW)",
        "Cantonese (粵語)",
        "Español (MX)",
        "Français (CA)",
        "Português (BR)",
        "English (AU)"
    )

    val targetLanguages = sourceLanguages.filter { it != "Auto-detect" }
}

fun formatTimecode(seconds: Double): String {
    val total = seconds.coerceAtLeast(0.0).toLong()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}

fun formatTimecodeDetailed(seconds: Double): String {
    val safe = seconds.coerceAtLeast(0.0)
    val totalSec = safe.toLong()
    val centi = ((safe - totalSec) * 100).toLong().coerceIn(0, 99)
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return "%02d:%02d.%02d".format(m, s, centi)
}
