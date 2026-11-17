package com.jackratner.aikey

import android.content.Context

const val ACTION_DICTATION = "dictation"
const val ACTION_GOOGLE_SEARCH = "google_search"
const val ACTION_RECORD = "record"
const val DEFAULT_WINDOW_MS = 400

enum class FoldState { OPEN, CLOSED }

object Prefs {
    private const val FILE = "aikey_prefs"
    private const val KEY_WINDOW_MS = "window_ms"

    private fun keyFor(state: FoldState, taps: Int) = when (state) {
        FoldState.OPEN -> "gesture_$taps"
        FoldState.CLOSED -> "gesture_closed_$taps"
    }

    private fun store(context: Context) =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun getAction(context: Context, state: FoldState, taps: Int): String? =
        store(context).getString(keyFor(state, taps), null)

    fun resolveAction(context: Context, state: FoldState, taps: Int): String? =
        getAction(context, state, taps) ?: getAction(context, FoldState.OPEN, taps)

    fun setAction(context: Context, state: FoldState, taps: Int, action: String?) {
        store(context).edit().putString(keyFor(state, taps), action).apply()
    }

    fun getWindowMs(context: Context): Int =
        store(context).getInt(KEY_WINDOW_MS, DEFAULT_WINDOW_MS)

    fun setWindowMs(context: Context, ms: Int) {
        store(context).edit().putInt(KEY_WINDOW_MS, ms).apply()
    }
}
