package com.jackratner.aikey

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.util.Log

object ActionDispatcher {
    private const val TAG = "AiKeyDispatch"

    fun dispatch(context: Context, action: String) {
        Log.i(TAG, "dispatching action=$action")
        when (action) {
            ACTION_DICTATION -> launchDictation(context)
            ACTION_GOOGLE_SEARCH -> launchGoogleSearch(context)
            ACTION_RECORD -> toggleRecording(context)
            else -> launchApp(context, action)
        }
    }

    private fun toggleRecording(context: Context) {
        val intent = Intent(context, RecordActivity::class.java).apply {
            action = RecordActivity.ACTION_TOGGLE
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun launchGoogleSearch(context: Context) {
        val intent = Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun launchApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        if (intent == null) {
            Log.w(TAG, "no launch intent for $packageName")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun launchDictation(context: Context) {
        if (DictationService.isRecording) {
            DictationService.stop(context)
            return
        }
        val intent = Intent(context, DictationActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
