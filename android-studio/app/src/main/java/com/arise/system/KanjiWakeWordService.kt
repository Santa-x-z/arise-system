package com.arise.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import java.util.Locale

/**
 * Explicitly user-started, visible microphone service.
 * It only forwards speech that begins with "Hey Kanji" or "Kanji".
 */
class KanjiWakeWordService : Service() {
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var restarting = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_ACTIVE, true))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recognizer == null) beginRecognition()
        return START_STICKY
    }

    private fun beginRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopSelf()
            return
        }
        try {
            val speechEngine = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(this)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
            } else {
                SpeechRecognizer.createSpeechRecognizer(this)
            }
            recognizer = speechEngine.also { speech ->
                speech.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { restarting = false }
                    override fun onBeginningOfSpeech() = Unit
                    override fun onRmsChanged(rmsdB: Float) = Unit
                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit
                    override fun onError(error: Int) { scheduleRestart() }
                    override fun onResults(results: Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty().trim()
                        val match = Regex("(?i)^\\s*(?:hey\\s+)?kanji\\b[, ]*(.*)$").find(phrase)
                        if (match != null) {
                            val command = match.groupValues.getOrNull(1).orEmpty().trim()
                            sendBroadcast(Intent(ACTION_COMMAND).setPackage(packageName).putExtra(EXTRA_COMMAND, command))
                        }
                        scheduleRestart()
                    }
                    override fun onPartialResults(partialResults: Bundle?) = Unit
                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                startListening(speech)
            }
        } catch (_: Exception) {
            scheduleRestart()
        }
    }

    private fun startListening(speech: SpeechRecognizer) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale("en", "IN").toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        speech.startListening(intent)
    }

    private fun scheduleRestart() {
        if (restarting) return
        restarting = true
        handler.postDelayed({
            val current = recognizer
            if (current != null) {
                try { startListening(current) } catch (_: Exception) {
                    try { current.destroy() } catch (_: Exception) {}
                    recognizer = null
                    beginRecognition()
                }
            } else {
                beginRecognition()
            }
            restarting = false
        }, RESTART_DELAY_MS)
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, KanjiWakeWordService::class.java).setAction(ACTION_STOP)
        val stopPending = PendingIntent.getService(
            this, 41, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("KANJI wake-word mode is active")
            .setContentText("Microphone listening is on. Say “Hey Kanji” or tap Stop. Speech recognition uses your device provider.")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .addAction(android.R.drawable.ic_media_pause, "Stop listening", stopPending)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "KANJI voice listening", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel() } catch (_: Exception) {}
        try { recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        sendBroadcast(Intent(ACTION_STATUS).setPackage(packageName).putExtra(EXTRA_ACTIVE, false))
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_COMMAND = "com.arise.system.KANJI_COMMAND"
        const val EXTRA_COMMAND = "command"
        const val ACTION_STOP = "com.arise.system.KANJI_STOP"
        const val ACTION_STATUS = "com.arise.system.KANJI_STATUS"
        const val EXTRA_ACTIVE = "active"
        private const val CHANNEL_ID = "kanji_wake_word"
        private const val NOTIFICATION_ID = 7401
        private const val RESTART_DELAY_MS = 900L
    }
}
