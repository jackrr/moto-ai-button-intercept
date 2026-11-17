package com.jackratner.aikey

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView

private const val CLOSED_MAX_HINGE_ANGLE = 30f
const val STATUS_RED = 0xE0D32F2F.toInt()
const val STATUS_GRAY = 0xE0303030.toInt()

class AiKeyAccessibilityService : AccessibilityService() {

    companion object {
        private var instance: AiKeyAccessibilityService? = null

        fun insertDictatedText(text: String): Boolean {
            val service = instance ?: return false
            val node = service.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                ?: return false
            service.getSystemService(ClipboardManager::class.java)
                .setPrimaryClip(ClipData.newPlainText("Dictation", text))
            return node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        }

        fun showStatus(message: String, color: Int = STATUS_GRAY, hideAfterMs: Long? = null) {
            instance?.setStatus(message, color, hideAfterMs)
        }
    }

    private val tag = "AiKeyDiag"
    private val handler = Handler(Looper.getMainLooper())
    private var statusView: TextView? = null
    private val hideStatus = Runnable {
        statusView?.let { getSystemService(WindowManager::class.java).removeView(it) }
        statusView = null
    }

    private fun setStatus(message: String, color: Int, hideAfterMs: Long?) {
        handler.removeCallbacks(hideStatus)
        val view = statusView ?: TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 15f
            setPadding(40, 20, 40, 20)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = 160
            }
            getSystemService(WindowManager::class.java).addView(this, params)
            statusView = this
        }
        view.text = message
        view.background = GradientDrawable().apply {
            cornerRadius = 100f
            setColor(color)
        }
        if (hideAfterMs != null) handler.postDelayed(hideStatus, hideAfterMs)
    }
    private var tapCount = 0
    private var hingeAngle: Float? = null

    private val hingeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            hingeAngle = event.values[0]
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
    }

    private fun foldState(): FoldState {
        val angle = hingeAngle ?: return FoldState.OPEN
        return if (angle < CLOSED_MAX_HINGE_ANGLE) FoldState.CLOSED else FoldState.OPEN
    }

    private val resolveTaps = Runnable {
        val taps = tapCount
        tapCount = 0
        val state = foldState()
        Log.i(tag, "resolved gesture: $taps tap(s), $state (hinge=$hingeAngle)")
        val action = Prefs.resolveAction(this, state, taps)
        if (action != null) {
            ActionDispatcher.dispatch(this, action)
        } else {
            Log.i(tag, "no action mapped for $taps tap(s), $state")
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
        if (!RecorderService.isRecording) {
            cacheDir.listFiles { file -> file.extension == "wav" }?.forEach { it.delete() }
        }
        Log.i(tag, "onServiceConnected: registering receiver for CQA_TEST_SYSTEM_KEY")
        registerReceiver(
            aiKeyReceiver,
            IntentFilter("com.motorola.action.CQA_TEST_SYSTEM_KEY"),
            Context.RECEIVER_EXPORTED
        )
        val sensorManager = getSystemService(SensorManager::class.java)
        val hinge = sensorManager.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
        if (hinge != null) {
            sensorManager.registerListener(hingeListener, hinge, SensorManager.SENSOR_DELAY_NORMAL)
        } else {
            Log.w(tag, "no hinge angle sensor; treating phone as always open")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
        handler.removeCallbacks(resolveTaps)
        handler.removeCallbacks(hideStatus)
        hideStatus.run()
        getSystemService(SensorManager::class.java).unregisterListener(hingeListener)
        unregisterReceiver(aiKeyReceiver)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // unused: only registered to keep the service (and our broadcast receiver) alive
    }

    override fun onInterrupt() {}
}
