package com.jackratner.aikey

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.util.Log

class DictationService : Service() {

    companion object {
        private const val TAG = "AiKeyDictation"
        private const val CHANNEL_ID = "dictation"
        private const val NOTIFICATION_ID = 2
        private const val STATUS_HIDE_MS = 1500L
        private const val MAX_SECONDS = 10 * 60
        private var capture: SpeechCapture? = null

        val isRecording get() = capture != null

        fun start(context: Context) {
            val app = context.applicationContext
            capture = try {
                SpeechCapture(app, MAX_SECONDS) { stop(app) }
            } catch (e: Exception) {
                Log.e(TAG, "recording failed to start", e)
                AiKeyAccessibilityService.showStatus("Microphone unavailable", hideAfterMs = STATUS_HIDE_MS)
                return
            }
            context.startForegroundService(Intent(context, DictationService::class.java))
            AiKeyAccessibilityService.showStatus("● Recording", STATUS_RED)
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            val current = capture ?: return
            capture = null
            app.stopService(Intent(app, DictationService::class.java))
            AiKeyAccessibilityService.showStatus("Transcribing…")
            current.stop { deliver(app, it) }
        }

        private fun deliver(context: Context, text: String?) {
            Log.i(TAG, "transcribed: $text")
            val message = when {
                text == null -> "Transcription failed"
                text.isEmpty() -> "Nothing heard"
                AiKeyAccessibilityService.insertDictatedText(text) -> "✓ Inserted"
                else -> {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText("Dictation", text))
                    "No text field; copied to clipboard"
                }
            }
            AiKeyAccessibilityService.showStatus(message, hideAfterMs = STATUS_HIDE_MS)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Dictation", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Dictating")
            .setContentText("Press the AI key again to stop")
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
