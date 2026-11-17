package com.jackratner.aikey

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.text.format.DateUtils
import android.util.Log
import android.view.Gravity
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class RecordingsActivity : Activity() {

    private val tag = "AiKeyRecordings"
    private lateinit var list: LinearLayout
    private lateinit var iconTint: ColorStateList
    private val playButtons = mutableMapOf<Uri, ImageButton>()
    private var player: MediaPlayer? = null
    private var playing: Recording? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        iconTint = theme.obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary))
            .use { it.getColorStateList(0)!! }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setContentView(ScrollView(this).apply {
            padForSystemBars(48)
            addView(list)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onStop() {
        super.onStop()
        stopPlayback()
    }

    private fun refresh() {
        list.removeAllViews()
        playButtons.clear()
        val recordings = RecordingStore.list(this)
        if (recordings.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "No recordings yet"
                textSize = 16f
            })
        }
        for (recording in recordings) list.addView(row(recording))
    }

    private fun row(recording: Recording): LinearLayout {
        val date = DateUtils.formatDateTime(
            this, recording.dateAdded * 1000,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = recording.name
                textSize = 18f
            })
            addView(TextView(context).apply {
                text = date
                textSize = 14f
            })
        }
        val isPlaying = playing?.uri == recording.uri && player?.isPlaying == true
        val play = iconButton(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            "Play"
        ) { togglePlayback(recording) }
        playButtons[recording.uri] = play

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 24, 0, 24)
            addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            addView(play)
            addView(iconButton(android.R.drawable.ic_menu_edit, "Rename") { showRename(recording) })
            addView(iconButton(android.R.drawable.ic_menu_delete, "Delete") { confirmDelete(recording) })
        }
    }

    private fun iconButton(icon: Int, description: String, onClick: () -> Unit) =
        ImageButton(this).apply {
            setImageResource(icon)
            imageTintList = iconTint
            background = null
            contentDescription = description
            setPadding(24, 24, 24, 24)
            setOnClickListener { onClick() }
        }

    private fun togglePlayback(recording: Recording) {
        val current = player
        if (current != null && playing?.uri == recording.uri) {
            if (current.isPlaying) {
                current.pause()
                setPlayIcon(recording, false)
            } else {
                current.start()
                setPlayIcon(recording, true)
            }
            return
        }
        stopPlayback()
        try {
            player = MediaPlayer().apply {
                setDataSource(this@RecordingsActivity, recording.uri)
                setOnCompletionListener { stopPlayback() }
                prepare()
                start()
            }
            playing = recording
            setPlayIcon(recording, true)
        } catch (e: Exception) {
            Log.w(tag, "failed to play ${recording.uri}", e)
            stopPlayback()
            Toast.makeText(this, "Playback failed", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopPlayback() {
        player?.release()
        player = null
        playing?.let { setPlayIcon(it, false) }
        playing = null
    }

    private fun setPlayIcon(recording: Recording, isPlaying: Boolean) {
        playButtons[recording.uri]?.setImageResource(
            if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        )
    }

    private fun showRename(recording: Recording) {
        val input = EditText(this).apply {
            setText(recording.name)
            selectAll()
        }
        AlertDialog.Builder(this)
            .setTitle("Rename")
            .setView(input)
            .setPositiveButton("Rename") { _, _ ->
                val name = RecordingStore.sanitize(input.text.toString())
                if (name == null || !RecordingStore.rename(this, recording, name)) {
                    Toast.makeText(this, "Rename failed", Toast.LENGTH_SHORT).show()
                }
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDelete(recording: Recording) {
        AlertDialog.Builder(this)
            .setTitle("Delete \"${recording.name}\"?")
            .setPositiveButton("Delete") { _, _ ->
                if (playing?.uri == recording.uri) stopPlayback()
                if (!RecordingStore.delete(this, recording)) {
                    Toast.makeText(this, "Delete failed", Toast.LENGTH_SHORT).show()
                }
                refresh()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
