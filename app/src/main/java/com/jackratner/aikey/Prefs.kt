package com.jackratner.aikey

import android.content.Context

const val ACTION_DICTATION = "dictation"
const val ACTION_GOOGLE_SEARCH = "google_search"
const val DEFAULT_WINDOW_MS = 400

object Prefs {
    private const val FILE = "aikey_prefs"
    private const val KEY_WINDOW_MS = "window_ms"

    private fun keyForTaps(taps: Int) = "gesture_$taps"

    private fun store(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getAction(context: Context, taps: Int): String? =
        store(context).getString(keyForTaps(taps), null)

    fun setAction(context: Context, taps: Int, action: String) {
        store(context).edit().putString(keyForTaps(taps), action).apply()
    }

    fun getWindowMs(context: Context): Int =
        store(context).getInt(KEY_WINDOW_MS, DEFAULT_WINDOW_MS)

    fun setWindowMs(context: Context, ms: Int) {
        store(context).edit().putInt(KEY_WINDOW_MS, ms).apply()
    }
}
