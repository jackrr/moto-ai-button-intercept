package com.jackratner.aikey

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class AiKeyAccessibilityService : AccessibilityService() {

    companion object {
        private var instance: AiKeyAccessibilityService? = null

        fun insertDictatedText(text: String): Boolean {
            val node = instance?.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: return false
            val arguments = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    text
                )
            }
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)
        }
    }

    private val tag = "AiKeyDiag"
    private val handler = Handler(Looper.getMainLooper())
    private var tapCount = 0

    private val resolveTaps = Runnable {
        val taps = tapCount
        tapCount = 0
        Log.i(tag, "resolved gesture: $taps tap(s)")
        val action = Prefs.getAction(this, taps)
        if (action != null) {
            ActionDispatcher.dispatch(this, action)
        } else {
            Log.i(tag, "no action mapped for $taps tap(s)")
        }
    }

    private val aiKeyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            tapCount++
            handler.removeCallbacks(resolveTaps)
            handler.postDelayed(resolveTaps, Prefs.getWindowMs(this@AiKeyAccessibilityService).toLong())
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.i(tag, "onServiceConnected: registering receiver for CQA_TEST_SYSTEM_KEY")
        registerReceiver(
            aiKeyReceiver,
            IntentFilter("com.motorola.action.CQA_TEST_SYSTEM_KEY"),
            Context.RECEIVER_EXPORTED
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        handler.removeCallbacks(resolveTaps)
        unregisterReceiver(aiKeyReceiver)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // unused: only registered to keep the service (and our broadcast receiver) alive
    }

    override fun onInterrupt() {}
}
