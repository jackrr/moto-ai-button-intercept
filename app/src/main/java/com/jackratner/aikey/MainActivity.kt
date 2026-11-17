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
import android.widget.ScrollView
import android.widget.TextView

private data class AppEntry(val label: String, val packageName: String)

class MainActivity : Activity() {

    private lateinit var gestureRows: MutableMap<Pair<FoldState, Int>, TextView>
    private lateinit var modelButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        gestureRows = mutableMapOf()
        render()
    }

    override fun onResume() {
        super.onResume()
        refreshLabels()
    }

    override fun onDestroy() {
        super.onDestroy()
        ParakeetModel.onDownloadUpdate = null
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        })

        root.addView(Button(this).apply {
            text = "Recordings"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, RecordingsActivity::class.java))
            }
        })

        modelButton = Button(this).apply {
            setOnClickListener { ParakeetModel.startDownload(context) }
        }
        root.addView(modelButton)
        ParakeetModel.onDownloadUpdate = ::refreshModelButton
        refreshModelButton()

        root.addView(TextView(this).apply {
            text = "\nEnable \"AI Key Remap\" there once. After that this app " +
                "doesn't need to stay open."
            textSize = 16f
        })

        for (state in FoldState.entries) {
            root.addView(TextView(this).apply {
                text = when (state) {
                    FoldState.OPEN -> "\nGesture mappings (phone open):"
                    FoldState.CLOSED -> "\nGesture mappings (phone closed, unset falls back to open):"
                }
                textSize = 16f
            })
            for (taps in listOf(1, 2, 3)) {
                val label = TextView(this).apply { textSize = 16f }
                gestureRows[state to taps] = label
                root.addView(label)
                root.addView(Button(this).apply {
                    text = gestureName(taps)
                    setOnClickListener { showActionPicker(state, taps) }
                })
            }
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

        setContentView(ScrollView(this).apply {
            padForSystemBars(48)
            addView(root)
        })
        refreshLabels()
    }

    private fun refreshModelButton() {
        val mb = ParakeetModel.downloadedMb
        val downloaded = ParakeetModel.isDownloaded(this)
        modelButton.text = when {
            mb != null -> "Downloading… $mb MB"
            downloaded -> "Dictation model downloaded"
            ParakeetModel.downloadFailed -> "Download failed, tap to retry"
            else -> "Download dictation model (~670 MB)"
        }
        modelButton.isEnabled = mb == null && !downloaded
    }

    private fun gestureName(taps: Int) = when (taps) {
        1 -> "Single tap"
        2 -> "Double tap"
        else -> "Triple tap"
    }

    private fun refreshLabels() {
        for ((key, label) in gestureRows) {
            val (state, taps) = key
            val action = Prefs.getAction(this, state, taps)
            label.text = "${gestureName(taps)}: ${describeAction(action)}"
        }
    }

    private fun describeAction(action: String?): String = when (action) {
        null -> "(not set)"
        ACTION_DICTATION -> "Speech-to-text dictation"
        ACTION_GOOGLE_SEARCH -> "Google search"
        ACTION_RECORD -> "Voice recorder"
        else -> appLabelFor(action) ?: action
    }

    private fun appLabelFor(packageName: String): String? = try {
        val info = packageManager.getApplicationInfo(packageName, 0)
        packageManager.getApplicationLabel(info).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun showActionPicker(state: FoldState, taps: Int) {
        val apps = launchableApps()
        val specialActions = listOf(
            "(not set)" to null,
            "Speech-to-text dictation" to ACTION_DICTATION,
            "Google search" to ACTION_GOOGLE_SEARCH,
            "Voice recorder" to ACTION_RECORD
        )
        val entries = specialActions.map { it.first } + apps.map { it.label }
        val stateName = state.name.lowercase()

        AlertDialog.Builder(this)
            .setTitle("Action for ${gestureName(taps)} ($stateName)")
            .setItems(entries.toTypedArray()) { _, which ->
                val action = if (which < specialActions.size) {
                    specialActions[which].second
                } else {
                    apps[which - specialActions.size].packageName
                }
                Prefs.setAction(this, state, taps, action)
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
