package com.example.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

class TtsPreviewPlayer(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                isReady = status == TextToSpeech.SUCCESS
            }
        } catch (e: Exception) {
            Log.w("TtsPreviewPlayer", "TTS init unavailable: ${e.message}")
        }
    }

    fun speak(text: String, languageLabel: String, pitch: Float = 1.0f, speed: Float = 1.0f) {
        if (!isReady || text.isBlank()) return
        val engine = tts ?: return
        engine.language = mapLocale(languageLabel)
        engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
        engine.setSpeechRate(speed.coerceIn(0.5f, 2.0f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "linguavid_preview")
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    fun release() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
    }

    private fun mapLocale(label: String): Locale {
        val lower = label.lowercase()
        return when {
            "indonesia" in lower || "jawa" in lower || "sunda" in lower || "bali" in lower || "minang" in lower -> Locale.forLanguageTag("id-ID")
            "melayu" in lower -> Locale.forLanguageTag("ms-MY")
            "english (uk)" in lower -> Locale.UK
            "english" in lower -> Locale.US
            "mandarin (tw)" in lower -> Locale.TAIWAN
            "mandarin" in lower || "中文" in lower -> Locale.SIMPLIFIED_CHINESE
            "japanese" in lower || "日本" in lower -> Locale.JAPAN
            "korean" in lower || "한국" in lower -> Locale.KOREA
            "arabic" in lower || "العربية" in lower -> Locale.forLanguageTag("ar-SA")
            "español" in lower -> Locale.forLanguageTag("es-ES")
            "français" in lower -> Locale.FRANCE
            "deutsch" in lower -> Locale.GERMANY
            "português" in lower -> Locale.forLanguageTag("pt-BR")
            "thai" in lower || "ไทย" in lower -> Locale.forLanguageTag("th-TH")
            "việt" in lower -> Locale.forLanguageTag("vi-VN")
            "hindi" in lower || "हिन्दी" in lower -> Locale.forLanguageTag("hi-IN")
            else -> Locale.US
        }
    }
}
