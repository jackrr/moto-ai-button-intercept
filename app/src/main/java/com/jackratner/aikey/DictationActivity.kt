package com.jackratner.aikey

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast

private const val REQUEST_MIC = 1

// Mic foreground services can only start from the foreground, so this briefly takes focus.
class DictationActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!ParakeetModel.isDownloaded(this)) {
            Toast.makeText(this, "Download the dictation model in AI Key Remap first", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
            return
        }
        start()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            start()
        } else {
            Toast.makeText(this, "Microphone permission needed", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun start() {
        if (!DictationService.isRecording) DictationService.start(this)
        finish()
    }
}
