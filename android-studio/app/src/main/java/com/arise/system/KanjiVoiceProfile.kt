package com.arise.system

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import java.util.Locale

/**
 * Shared KANJI voice tuning for Android's installed TTS engine.
 * Android exposes pitch as a multiplier, not an absolute fundamental frequency in Hz.
 */
object KanjiVoiceProfile {
    enum class Preset(
        val pitch: Float,
        val speechRate: Float
    ) {
        SOFT_AUTHORITATIVE(0.88f, 0.92f),
        NEUTRAL_DOMINANT(0.86f, 1.00f),
        COMMANDING(0.82f, 0.92f)
    }

    fun apply(tts: TextToSpeech, preset: Preset = Preset.SOFT_AUTHORITATIVE) {
        val preferredVoice = tts.voices.orEmpty()
            .filter { it.locale.language == "en" }
            .sortedWith(
                compareBy<Voice> {
                    when (it.locale.country) {
                        "GB" -> 0
                        "IN" -> 1
                        "US" -> 2
                        else -> 3
                    }
                }.thenByDescending { it.quality }
                    .thenBy { it.isNetworkConnectionRequired }
            )
            .firstOrNull()

        if (preferredVoice != null) {
            tts.voice = preferredVoice
        } else {
            tts.language = Locale("en", "IN")
        }

        tts.setPitch(preset.pitch)
        tts.setSpeechRate(preset.speechRate)
    }
}
