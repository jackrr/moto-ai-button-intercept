package com.jackratner.aikey

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File

data class Recording(val uri: Uri, val name: String, val dateAdded: Long)

object RecordingStore {
    private const val TAG = "AiKeyRecordingStore"
    private const val EXTENSION = ".wav"
    private val RELATIVE_PATH = Environment.DIRECTORY_RECORDINGS + "/"
    private val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    fun sanitize(name: String?): String? =
        name?.replace(Regex("[/\\\\:*?\"<>|]"), "_")?.trim()?.trimEnd('.', ',', '!')?.take(100)?.ifEmpty { null }

    fun save(context: Context, source: File, name: String): Boolean {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name + EXTENSION)
            put(MediaStore.Audio.Media.TITLE, name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
            put(MediaStore.Audio.Media.RELATIVE_PATH, RELATIVE_PATH)
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return false
        return try {
            resolver.openOutputStream(uri)!!.use { out -> source.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            source.delete()
            true
        } catch (e: Exception) {
            Log.w(TAG, "failed to save recording", e)
            resolver.delete(uri, null, null)
            false
        }
    }

    fun list(context: Context): List<Recording> {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Audio.Media.OWNER_PACKAGE_NAME} = ? AND " +
            "${MediaStore.Audio.Media.RELATIVE_PATH} = ?"
        val args = arrayOf(context.packageName, RELATIVE_PATH)
        val order = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        val recordings = mutableListOf<Recording>()
        context.contentResolver.query(collection, projection, selection, args, order)?.use { c ->
            while (c.moveToNext()) {
                recordings += Recording(
                    ContentUris.withAppendedId(collection, c.getLong(0)),
                    c.getString(1).removeSuffix(EXTENSION),
                    c.getLong(2)
                )
            }
        }
        return recordings
    }

    fun rename(context: Context, recording: Recording, name: String): Boolean {
        val values = ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, name + EXTENSION)
            put(MediaStore.Audio.Media.TITLE, name)
        }
        return try {
            context.contentResolver.update(recording.uri, values, null, null) > 0
        } catch (e: Exception) {
            Log.w(TAG, "failed to rename ${recording.uri}", e)
            false
        }
    }

    fun delete(context: Context, recording: Recording): Boolean = try {
        context.contentResolver.delete(recording.uri, null, null) > 0
    } catch (e: Exception) {
        Log.w(TAG, "failed to delete ${recording.uri}", e)
        false
    }
}
