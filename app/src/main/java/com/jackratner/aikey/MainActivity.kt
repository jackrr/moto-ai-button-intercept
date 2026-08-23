package com.jackratner.aikey

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

private data class AppEntry(val label: String, val packageName: String)

class MainActivity : Activity() {

    private lateinit var gestureRows: MutableMap<Int, TextView>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gestureRows = mutableMapOf()
        render()
    }

    override fun onResume() {
        super.onResume()
        refreshLabels()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }

        root.addView(Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(TextView(this).apply {
            text = "\nEnable \"AI Key Remap\" there once. After that this app " +
                "doesn't need to stay open.\n\nGesture mappings:"
            textSize = 16f
        })

        for (taps in listOf(1, 2, 3)) {
            val label = TextView(this).apply { textSize = 16f }
            gestureRows[taps] = label
            root.addView(label)
            root.addView(Button(this).apply {
                text = gestureName(taps)
                setOnClickListener { showActionPicker(taps) }
            })
        }

        root.addView(TextView(this).apply {
            text = "\nTap window (ms) - max gap between taps to still count as one gesture:"
            textSize = 16f
        })
        val windowInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(Prefs.getWindowMs(this@MainActivity).toString())
        }
        root.addView(windowInput)
        root.addView(Button(this).apply {
            text = "Save tap window"
            setOnClickListener {
                val ms = windowInput.text.toString().toIntOrNull() ?: DEFAULT_WINDOW_MS
                Prefs.setWindowMs(this@MainActivity, ms)
            }
        })

        setContentView(root)
        refreshLabels()
    }

    private fun gestureName(taps: Int) = when (taps) {
        1 -> "Single tap"
        2 -> "Double tap"
        else -> "Triple tap"
    }

    private fun refreshLabels() {
        for ((taps, label) in gestureRows) {
            val action = Prefs.getAction(this, taps)
            label.text = "${gestureName(taps)}: ${describeAction(action)}"
        }
    }

    private fun describeAction(action: String?): String = when (action) {
        null -> "(not set)"
        ACTION_DICTATION -> "Speech-to-text dictation"
        ACTION_GOOGLE_SEARCH -> "Google search"
        else -> appLabelFor(action) ?: action
    }

    private fun appLabelFor(packageName: String): String? = try {
        val info = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun showActionPicker(taps: Int) {
        val apps = launchableApps()
        val specialActions = listOf(
            "Speech-to-text dictation" to ACTION_DICTATION,
            "Google search" to ACTION_GOOGLE_SEARCH
        )
        val entries = specialActions.map { it.first } + apps.map { it.label }

        AlertDialog.Builder(this)
            .setTitle("Action for ${gestureName(taps)}")
            .setItems(entries.toTypedArray()) { _, which ->
                val action = if (which < specialActions.size) {
                    specialActions[which].second
                } else {
                    apps[which - specialActions.size].packageName
                }
                Prefs.setAction(this, taps, action)
                refreshLabels()
            }
            .show()
    }

    private fun launchableApps(): List<AppEntry> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .map {
                AppEntry(
                    it.loadLabel(packageManager).toString(),
                    it.activityInfo.packageName
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }
}
