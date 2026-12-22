package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "LinguaVidAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

data class AiTranslationOutput(
    val detectedSourceLang: String,
    val segments: List<SubtitleSegment>
)

class AiTranslationService {

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "detectedSourceLang" to Schema.string(description = "Detected source language name"),
            "segments" to Schema.array(
                description = "Timed subtitle and dubbing segments",
                items = Schema.obj(
                    properties = mapOf(
                        "startSec" to Schema.double(description = "Segment start time in seconds"),
                        "endSec" to Schema.double(description = "Segment end time in seconds"),
                        "speaker" to Schema.string(description = "Speaker label such as Speaker 1 or Speaker 2"),
                        "originalText" to Schema.string(description = "Original dialogue text"),
                        "translatedText" to Schema.string(description = "Natural target language translation"),
                        "emotion" to Schema.string(description = "Detected vocal emotion tag")
                    )
                )
            )
        )
    )

    private val improverSchema = Schema.obj(
        properties = mapOf(
            "improvedSegments" to Schema.array(
                description = "Refined natural translated lines matching input order",
                items = Schema.obj(
                    properties = mapOf(
                        "translatedText" to Schema.string(description = "Improved natural translation"),
                        "emotion" to Schema.string(description = "Preserved vocal emotion tag")
                    )
                )
            )
        )
    )

    private val chapterSchema = Schema.obj(
        properties = mapOf(
            "chapters" to Schema.array(
                description = "Video chapter markers with start second and concise title",
                items = Schema.obj(
                    properties = mapOf(
                        "startSec" to Schema.integer(description = "Chapter start timestamp in seconds"),
                        "title" to Schema.string(description = "Concise chapter title")
                    )
                )
            )
        )
    )

    private fun buildModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 8192
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        }
    )

    private val primaryTranslationModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, translationSchema, 8192)
    }
    private val fallbackTranslationModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, translationSchema, 8192)
    }

    private val primaryImproverModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, improverSchema, 4096)
    }
    private val fallbackImproverModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, improverSchema, 4096)
    }

    private val primaryChapterModel by lazy {
        buildModel("gemini-4-hydrogen", ThinkingLevel.LOW, chapterSchema, 4096)
    }
    private val fallbackChapterModel by lazy {
        buildModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, chapterSchema, 4096)
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; falling back to gemini-3.5-flash-lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(AI_TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        return buffer.toString()
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: Content): String {
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) buffer.append(delta)
        }
        return buffer.toString()
    }

    suspend fun transcribeAndTranslateAudio(
        audioBytes: ByteArray,
        mimeType: String,
        sourceLangHint: String,
        targetLang: String,
        mode: TranslationMode,
        emotionPreserve: Boolean,
        speakerDiarization: Boolean,
        offsetSec: Double = 0.0
    ): Result<AiTranslationOutput> = try {
        val instruction = """
            You are Cap Cus AI Video Speech-to-Text, Proofreader & Translator engine.
            Listen carefully to EVERY spoken word in the attached audio track.
            1. Detect the ACTUAL spoken language accurately (ignore the hint "$sourceLangHint" if the audio is clearly another language such as Japanese, English, Korean, Mandarin, Indonesian, Javanese, Sundanese, Arabic, etc.).
            2. Transcribe accurately in the original spoken language AND automatically correct transcription errors, punctuation, proper nouns, slang, and sentence flow.
            3. Translate every spoken line naturally and accurately into "$targetLang", matching speaking cadence closely for voice dubbing and lip-sync.
            4. Split into concise timed subtitle segments with startSec and endSec relative to this audio clip starting at 0.0 seconds.
            5. Speaker diarization: ${if (speakerDiarization) "detect distinct voices as Speaker 1, Speaker 2, etc." else "label as Speaker 1"}.
            6. Emotion preservation: ${if (emotionPreserve) "tag each segment's vocal emotion concisely (e.g., Warm, Excited, Calm, Serious, Neutral)" else "Neutral"}.
            7. Mode context: ${mode.label} (${mode.subtitle}).
            Do NOT fabricate dialogue. Skip pure silence or background music with no speech. If no clear speech is present, return an empty segments array.
        """.trimIndent()

        val multimodalPrompt = content(role = "user") {
            inlineData(audioBytes, mimeType)
            text(instruction)
        }

        val jsonText = runWithFallback(primaryTranslationModel, fallbackTranslationModel) { model ->
            collectStream(model, multimodalPrompt)
        }
        if (jsonText.isBlank()) {
            return Result.failure(IllegalStateException("AI mengembalikan respons kosong dari audio."))
        }
        val obj = JSONObject(jsonText)
        val detected = obj.optString("detectedSourceLang", sourceLangHint).ifBlank { sourceLangHint }
        val arr = obj.getJSONArray("segments")
        val segments = (0 until arr.length()).mapNotNull { idx ->
            val s = arr.getJSONObject(idx)
            val original = s.optString("originalText", "").trim()
            val translated = s.optString("translatedText", "").trim()
            if (original.isEmpty() && translated.isEmpty()) return@mapNotNull null
            val start = (offsetSec + s.optDouble("startSec", idx * 4.0)).coerceAtLeast(offsetSec)
            val end = (offsetSec + s.optDouble("endSec", (s.optDouble("startSec", idx * 4.0) + 4.0)))
                .coerceAtLeast(start + 0.8)
            SubtitleSegment(
                startSec = start,
                endSec = end,
                speaker = s.optString("speaker", "Speaker 1").ifBlank { "Speaker 1" },
                originalText = original,
                translatedText = translated,
                emotion = s.optString("emotion", "Neutral").ifBlank { "Neutral" }
            )
        }
        Result.success(AiTranslationOutput(detected, segments))
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Audio transcription & translation timed out", e)
        Result.failure(IllegalStateException("Deteksi audio melewati batas waktu. Coba rentang klip lebih pendek."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Multimodal audio transcription failed", e)
        Result.failure(e)
    }

    suspend fun translateScript(
        rawScript: String,
        sourceLang: String,
        targetLang: String,
        mode: TranslationMode,
        emotionPreserve: Boolean,
        speakerDiarization: Boolean
    ): Result<AiTranslationOutput> = try {
        val prompt = """
            You are Cap Cus AI Video Translator engine.
            Translate the following video script/dialogue into natural, dubbing-ready "$targetLang".
            Source language hint: "$sourceLang" (if "Auto-detect", identify it accurately).
            Mode: ${mode.label} (${mode.subtitle}).
            Emotion preservation: ${if (emotionPreserve) "enabled - tag each segment's vocal emotion concisely (e.g., Warm, Excited, Calm, Serious)" else "Neutral"}.
            Speaker diarization: ${if (speakerDiarization) "enabled - detect distinct speakers as Speaker 1, Speaker 2, etc." else "use Speaker 1"}.
            Match syllable cadence closely so dubbing and optional lip-sync feel natural.
            Split into concise timed subtitle segments (startSec, endSec) suitable for video captions.

            Input script:
            $rawScript
        """.trimIndent()

        val jsonText = runWithFallback(primaryTranslationModel, fallbackTranslationModel) { model ->
            collectStream(model, prompt)
        }
        if (jsonText.isBlank()) {
            return Result.failure(IllegalStateException("AI mengembalikan respons kosong."))
        }
        val obj = JSONObject(jsonText)
        val detected = obj.optString("detectedSourceLang", sourceLang).ifBlank { sourceLang }
        val arr = obj.getJSONArray("segments")
        val segments = (0 until arr.length()).map { idx ->
            val s = arr.getJSONObject(idx)
            val start = s.optDouble("startSec", idx * 4.0).coerceAtLeast(0.0)
            val end = s.optDouble("endSec", start + 4.0).coerceAtLeast(start + 1.0)
            SubtitleSegment(
                startSec = start,
                endSec = end,
                speaker = s.optString("speaker", "Speaker 1").ifBlank { "Speaker 1" },
                originalText = s.optString("originalText", ""),
                translatedText = s.optString("translatedText", ""),
                emotion = s.optString("emotion", "Neutral").ifBlank { "Neutral" }
            )
        }
        Result.success(AiTranslationOutput(detected, segments))
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Translation timed out", e)
        Result.failure(IllegalStateException("Waktu terjemahan habis. Coba lagi sebentar."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "AI translation failed", e)
        Result.failure(e)
    }

    suspend fun improveScript(
        segments: List<SubtitleSegment>,
        targetLang: String,
        emotionPreserve: Boolean
    ): Result<List<SubtitleSegment>> = try {
        val scriptBlock = segments.mapIndexed { idx, seg ->
            "${idx + 1}. [${seg.speaker} | ${seg.emotion}] Original: ${seg.originalText} | Draft: ${seg.translatedText}"
        }.joinToString("\n")

        val prompt = """
            You are Cap Cus AI Script Improver.
            Polish every translated line below so it sounds authentically native in "$targetLang",
            fluent for human voice dubbing, concise for lip-sync timing, and emotionally resonant.
            Emotion preservation: ${if (emotionPreserve) "enabled" else "neutral"}.
            Return EXACTLY ${segments.size} improved entries in the same order.

            Lines:
            $scriptBlock
        """.trimIndent()

        val jsonText = runWithFallback(primaryImproverModel, fallbackImproverModel) { model ->
            collectStream(model, prompt)
        }
        if (jsonText.isBlank()) {
            return Result.failure(IllegalStateException("AI Improver mengembalikan respons kosong."))
        }
        val arr = JSONObject(jsonText).getJSONArray("improvedSegments")
        val updated = segments.mapIndexed { idx, seg ->
            if (idx < arr.length()) {
                val item = arr.getJSONObject(idx)
                seg.copy(
                    translatedText = item.optString("translatedText", seg.translatedText)
                        .ifBlank { seg.translatedText },
                    emotion = item.optString("emotion", seg.emotion).ifBlank { seg.emotion }
                )
            } else {
                seg
            }
        }
        Result.success(updated)
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Script improver timed out", e)
        Result.failure(IllegalStateException("Waktu AI Script Improver habis. Coba lagi."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "AI Script Improver failed", e)
        Result.failure(e)
    }

    suspend fun generateChapters(
        segments: List<SubtitleSegment>,
        outputLang: String
    ): Result<List<VideoChapter>> = try {
        val transcript = segments.joinToString("\n") { seg ->
            "[${formatTimecode(seg.startSec)}] ${seg.speaker}: ${seg.translatedText.ifBlank { seg.originalText }}"
        }
        val prompt = """
            Generate concise, engaging video chapter timestamps in "$outputLang" from this transcript.
            Start the first chapter at 0 seconds. Include 2 to 6 chapters appropriate to the duration.

            Transcript:
            $transcript
        """.trimIndent()

        val jsonText = runWithFallback(primaryChapterModel, fallbackChapterModel) { model ->
            collectStream(model, prompt)
        }
        if (jsonText.isBlank()) {
            return Result.failure(IllegalStateException("Gagal membuat chapter: respons kosong."))
        }
        val arr = JSONObject(jsonText).getJSONArray("chapters")
        val chapters = (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            VideoChapter(
                startSec = obj.optLong("startSec", 0L).coerceAtLeast(0L),
                title = obj.optString("title", "Babak ${idx + 1}").ifBlank { "Babak ${idx + 1}" }
            )
        }
        Result.success(chapters)
    } catch (e: TimeoutCancellationException) {
        Log.e(AI_TAG, "Chapter generation timed out", e)
        Result.failure(IllegalStateException("Waktu pembuatan chapter habis. Coba lagi."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(AI_TAG, "Chapter generation failed", e)
        Result.failure(e)
    }
}
