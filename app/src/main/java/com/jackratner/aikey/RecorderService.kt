package com.jackratner.aikey

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import java.io.File

class RecorderService : Service() {

    companion object {
        private const val CHANNEL_ID = "recording"
        private const val NOTIFICATION_ID = 1
        private var recorder: WavRecorder? = null

        val isRecording get() = recorder != null

        fun tempFile(context: Context) = File(context.cacheDir, "recording.wav")

        fun start(context: Context) {
            val app = context.applicationContext
            recorder = WavRecorder(tempFile(app)) { autoStop(app) }.also { it.start() }
            context.startForegroundService(Intent(context, RecorderService::class.java))
        }

        private fun autoStop(context: Context) {
            stop(context)
            context.startActivity(
                Intent(context, RecordActivity::class.java)
                    .setAction(RecordActivity.ACTION_STOPPED)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }

        fun stop(context: Context): File {
            recorder?.stop()
            recorder = null
            context.stopService(Intent(context, RecorderService::class.java))
            return tempFile(context)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Recording", NotificationManager.IMPORTANCE_LOW)
        )
        val openRecorder = PendingIntent.getActivity(
            this, 0, Intent(this, RecordActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Recording")
            .setContentIntent(openRecorder)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
