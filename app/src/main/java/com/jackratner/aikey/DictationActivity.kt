package com.jackratner.aikey

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import android.util.Log
import android.widget.Toast

private const val RETURN_FOCUS_DELAY_MS = 250L

class DictationActivity : Activity() {

    private val tag = "AiKeyDictation"
    private val handler = Handler(Looper.getMainLooper())
    private var pendingText: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, 1)
        } catch (e: ActivityNotFoundException) {
            Log.w(tag, "no speech recognizer available", e)
            Toast.makeText(this, "No speech recognizer available", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val results = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        pendingText = results?.firstOrNull()
        if (pendingText == null) {
            Log.i(tag, "no recognition result, resultCode=$resultCode")
        }
        // Insertion happens in onStop(), once this activity has actually lost focus
        // and the previously-focused app's window is active again.
        finish()
    }

    override fun onStop() {
        super.onStop()
        val text = pendingText ?: return
        pendingText = null
        handler.postDelayed({
            Log.i(tag, "inserting: $text")
            val inserted = AiKeyAccessibilityService.insertDictatedText(text)
            if (!inserted) {
                Log.w(tag, "no focused editable field found for insertion")
            }
        }, RETURN_FOCUS_DELAY_MS)
    }
}
