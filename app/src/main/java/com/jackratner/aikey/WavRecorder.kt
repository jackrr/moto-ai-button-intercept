package com.jackratner.aikey

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "AiKeyRecorder"
private const val SAMPLE_RATE = 48000
private const val HEADER_SIZE = 44
private const val MAX_BYTES = 2L * 60 * 60 * SAMPLE_RATE * 2

class WavRecorder(private val file: File, private val onAutoStop: () -> Unit) {

    @Volatile
    private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize * 2
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            error("microphone unavailable")
        }
        running = true
        thread = Thread {
            try {
                RandomAccessFile(file, "rw").use { out ->
                    out.setLength(0)
                    out.write(ByteArray(HEADER_SIZE))
                    var written = 0L
                    try {
                        val buffer = ByteArray(bufferSize)
                        record.startRecording()
                        while (running && written < MAX_BYTES) {
                            val n = record.read(buffer, 0, minOf(buffer.size.toLong(), MAX_BYTES - written).toInt())
                            if (n < 0) break
                            out.write(buffer, 0, n)
                            written += n
                        }
                    } finally {
                        record.release()
                        out.seek(0)
                        out.write(wavHeader(written))
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "recording failed", e)
            }
            Handler(Looper.getMainLooper()).post { if (running) onAutoStop() }
        }.apply { start() }
    }

    fun stop() {
        running = false
        thread?.join()
        thread = null
    }

    private fun wavHeader(dataSize: Long): ByteArray =
        ByteBuffer.allocate(HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt((36 + dataSize).toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16)
            putShort(1)
            putShort(1)
            putInt(SAMPLE_RATE)
            putInt(SAMPLE_RATE * 2)
            putShort(2)
            putShort(16)
            put("data".toByteArray())
            putInt(dataSize.toInt())
        }.array()
}
