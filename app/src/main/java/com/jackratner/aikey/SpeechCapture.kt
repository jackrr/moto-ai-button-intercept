package com.jackratner.aikey

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import java.util.concurrent.Executors
import kotlin.math.min

private const val TAG = "AiKeySpeech"

class SpeechCapture(context: Context, maxSeconds: Int, onAutoStop: () -> Unit) {

    companion object {
        private val worker = Executors.newSingleThreadExecutor()
    }

    private val app = context.applicationContext
    private val recorder = PcmRecorder(maxSeconds * SAMPLE_RATE_HZ, onAutoStop).also { it.start() }
    private val recognizer = worker.submit<OfflineRecognizer> { ParakeetModel.load(app) }

    fun stop(onResult: (String?) -> Unit) {
        val (samples, size) = recorder.stop()
        worker.execute {
            val text = try {
                val model = recognizer.get()
                try {
                    ParakeetModel.transcribe(model, samples, size)
                } finally {
                    model.release()
                }
            } catch (e: Throwable) {
                Log.e(TAG, "transcription failed", e)
                null
            }
            Handler(Looper.getMainLooper()).post { onResult(text) }
        }
    }

    fun cancel() {
        recorder.stop()
        worker.execute { runCatching { recognizer.get().release() } }
    }
}

private class PcmRecorder(private val maxSamples: Int, private val onAutoStop: () -> Unit) {

    @Volatile
    private var running = false
    private var thread: Thread? = null
    private var samples = ShortArray(min(SAMPLE_RATE_HZ * 60, maxSamples))
    private var size = 0

    @SuppressLint("MissingPermission")
    fun start() {
        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE_HZ, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE_HZ,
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
                val buffer = ShortArray(bufferSize / 2)
                record.startRecording()
                while (running && size < maxSamples) {
                    val n = record.read(buffer, 0, min(buffer.size, maxSamples - size))
                    if (n < 0) break
                    if (size + n > samples.size) samples = samples.copyOf(min(samples.size * 2, maxSamples))
                    buffer.copyInto(samples, size, 0, n)
                    size += n
                }
            } catch (e: Exception) {
                Log.e(TAG, "recording failed", e)
            } finally {
                record.release()
            }
            Handler(Looper.getMainLooper()).post { if (running) onAutoStop() }
        }.apply { start() }
    }

    fun stop(): Pair<ShortArray, Int> {
        running = false
        thread?.join()
        thread = null
        return samples to size
    }
}
