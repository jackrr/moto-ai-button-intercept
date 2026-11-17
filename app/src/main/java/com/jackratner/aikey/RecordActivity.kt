package com.jackratner.aikey

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AiKeyRecord"
private const val NAME_MAX_SECONDS = 15
private const val REQUEST_MIC = 1

class RecordActivity : Activity() {

    companion object {
        const val ACTION_TOGGLE = "com.jackratner.aikey.TOGGLE_RECORDING"
        const val ACTION_STOPPED = "com.jackratner.aikey.RECORDING_STOPPED"
    }

    private lateinit var status: TextView
    private lateinit var buttons: LinearLayout
    private var idle = true
    private var nameCapture: SpeechCapture? = null
    private var onExit: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(false)
        status = TextView(this).apply { textSize = 20f }
        buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
            addView(status)
            addView(buttons)
        })
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent) {
        if (intent.action == ACTION_STOPPED) {
            idle = false
            promptSave()
        } else if (RecorderService.isRecording) {
            if (intent.action == ACTION_TOGGLE) stopRecording() else showRecording()
        } else if (nameCapture != null) {
            if (intent.action == ACTION_TOGGLE) finishName()
        } else if (idle) {
            startRecording()
        }
    }

    private fun startRecording() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            return
        }
        idle = false
        try {
            RecorderService.start(this)
        } catch (e: Exception) {
            Log.e(TAG, "recording failed to start", e)
            Toast.makeText(this, "Microphone unavailable", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        showRecording()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        if (requestCode != REQUEST_MIC) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startRecording()
        } else {
            Toast.makeText(this, "Microphone permission needed", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showRecording() {
        show("Recording…", "Stop" to ::stopRecording)
    }

    private fun stopRecording() {
        RecorderService.stop(this)
        promptSave()
    }

    private fun promptSave() {
        val file = RecorderService.tempFile(this)
        onExit = { file.delete() }
        show("Save recording?", "Delete" to ::finish, "Save" to ::askName)
    }

    private fun askName() {
        onExit = { persist(defaultName()) }
        if (!ParakeetModel.isDownloaded(this)) {
            confirm(defaultName())
            return
        }
        nameCapture = try {
            SpeechCapture(this, NAME_MAX_SECONDS) { finishName() }
        } catch (e: Exception) {
            Log.e(TAG, "name capture failed to start", e)
            confirm(defaultName())
            return
        }
        show("Say the file name", "Done" to ::finishName)
    }

    private fun finishName() {
        val capture = nameCapture ?: return
        nameCapture = null
        show("Transcribing…")
        capture.stop { spoken ->
            if (!isDestroyed) confirm(RecordingStore.sanitize(spoken) ?: defaultName())
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        nameCapture?.cancel()
        nameCapture = null
        onExit?.invoke()
    }

    private fun confirm(name: String) {
        onExit = { persist(name) }
        show("Save as \"$name\"?", "Re-record name" to ::askName, "Save" to ::finish)
    }

    private fun persist(name: String) {
        val app = applicationContext
        val file = File(cacheDir, "saving-${System.currentTimeMillis()}.wav")
        RecorderService.tempFile(this).renameTo(file)
        Thread {
            val saved = RecordingStore.save(app, file, name)
            Handler(Looper.getMainLooper()).post {
                Toast.makeText(app, if (saved) "Saved \"$name\"" else "Save failed", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    private fun show(message: String, vararg actions: Pair<String, () -> Unit>) {
        status.text = message
        buttons.removeAllViews()
        for ((label, action) in actions) {
            buttons.addView(Button(this).apply {
                text = label
                setOnClickListener { action() }
            })
        }
    }

    private fun defaultName() =
        SimpleDateFormat("yyyy-MM-dd HH-mm-ss", Locale.US).format(Date())
}
