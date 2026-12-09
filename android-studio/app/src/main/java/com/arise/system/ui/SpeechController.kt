package com.arise.system.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.speech.tts.TextToSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Owns KANJI speech as one cancellable operation. A newer reply or Stop Speaking
 * invalidates the previous generation so stale network responses cannot start playback.
 */
class SpeechController(
    context: Context,
    private val ttsProvider: () -> TextToSpeech?
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var player: MediaPlayer? = null
    private var requestJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var generation: Long = 0L
    private var tempAudioFile: File? = null

    fun speak(
        scope: CoroutineScope,
        text: String,
        synthesize: suspend (String) -> ByteArray?
    ) {
        stop()
        val requestGeneration = generation
        requestJob = scope.launch {
            val audio = withTimeoutOrNull(7_000L) { synthesize(text) }
            if (requestGeneration != generation) return@launch
            if (audio == null || audio.isEmpty() || !isWave(audio)) {
                fallback(text)
                return@launch
            }
            playWave(audio, text, requestGeneration)
        }
    }

    fun stop() {
        generation += 1
        requestJob?.cancel()
        requestJob = null
        runCatching { ttsProvider()?.stop() }
        releasePlayer()
        abandonAudioFocus()
    }

    fun release() {
        stop()
    }

    private fun playWave(audio: ByteArray, text: String, requestGeneration: Long) {
        try {
            requestAudioFocus()
            val file = File.createTempFile("kanji_reply_", ".wav", appContext.cacheDir)
            tempAudioFile = file
            file.writeBytes(audio)
            val nextPlayer = MediaPlayer()
            player = nextPlayer
            nextPlayer.setAudioAttributes(audioAttributes)
            nextPlayer.setDataSource(file.absolutePath)
            nextPlayer.setOnPreparedListener { prepared ->
                if (requestGeneration == generation) {
                    prepared.start()
                } else {
                    releasePlayer()
                }
            }
            nextPlayer.setOnCompletionListener {
                releasePlayer()
                abandonAudioFocus()
            }
            nextPlayer.setOnErrorListener { _, _, _ ->
                releasePlayer()
                abandonAudioFocus()
                if (requestGeneration == generation) fallback(text)
                true
            }
            nextPlayer.prepareAsync()
        } catch (_: Exception) {
            releasePlayer()
            abandonAudioFocus()
            if (requestGeneration == generation) fallback(text)
        }
    }

    private fun fallback(text: String) {
        runCatching {
            ttsProvider()?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kanji_reply_fallback")
        }
    }

    private fun requestAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttributes)
                .setOnAudioFocusChangeListener { change ->
                    if (change == AudioManager.AUDIOFOCUS_LOSS) stop()
                }
                .build()
            focusRequest = request
            audioManager.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            audioManager.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            @Suppress("DEPRECATION")
            audioManager.abandonAudioFocus(null)
        }
    }

    private fun releasePlayer() {
        val active = player
        player = null
        runCatching { active?.reset() }
        runCatching { active?.release() }
        tempAudioFile?.let { runCatching { it.delete() } }
        tempAudioFile = null
    }

    private fun isWave(bytes: ByteArray): Boolean =
        bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()
}
