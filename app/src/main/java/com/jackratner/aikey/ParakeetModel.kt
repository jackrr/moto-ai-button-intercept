package com.jackratner.aikey

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.File
import java.net.URL

const val SAMPLE_RATE_HZ = 16000

private const val TAG = "AiKeyModel"
private const val MODEL_NAME = "sherpa-onnx-nemo-parakeet-tdt-0.6b-v2-int8"
private const val BASE_URL = "https://huggingface.co/csukuangfj/$MODEL_NAME/resolve/main"
private val FILES = listOf("encoder.int8.onnx", "decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt")

private const val CHUNK_MAX_S = 30
private const val CHUNK_SEARCH_S = 5
private const val FRAME_S = 0.1
private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000

object ParakeetModel {

    var downloadedMb: Long? = null
        private set
    var downloadFailed = false
        private set
    var onDownloadUpdate: (() -> Unit)? = null

    private fun dir(context: Context) = File(context.filesDir, MODEL_NAME)

    fun isDownloaded(context: Context) = FILES.all { File(dir(context), it).exists() }

    fun startDownload(context: Context) {
        if (downloadedMb != null) return
        downloadedMb = 0
        downloadFailed = false
        val app = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        Thread {
            var shownMb = 0L
            val ok = try {
                download(app) { bytes ->
                    val mb = bytes shr 20
                    if (mb != shownMb) {
                        shownMb = mb
                        main.post {
                            downloadedMb = mb
                            onDownloadUpdate?.invoke()
                        }
                    }
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "download failed", e)
                false
            }
            main.post {
                downloadedMb = null
                downloadFailed = !ok
                onDownloadUpdate?.invoke()
            }
        }.start()
    }

    private fun download(context: Context, onProgress: (Long) -> Unit) {
        val dir = dir(context).apply { mkdirs() }
        var total = 0L
        for (name in FILES) {
            val target = File(dir, name)
            if (target.exists()) continue
            val part = File(dir, "$name.part")
            val connection = URL("$BASE_URL/$name").openConnection().apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
            }
            connection.getInputStream().use { input ->
                part.outputStream().use { output ->
                    val buffer = ByteArray(1 shl 16)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        total += n
                        onProgress(total)
                    }
                }
            }
            part.renameTo(target)
        }
    }

    fun load(context: Context): OfflineRecognizer {
        val dir = dir(context)
        val config = OfflineRecognizerConfig(
            modelConfig = OfflineModelConfig(
                transducer = OfflineTransducerModelConfig(
                    encoder = File(dir, FILES[0]).path,
                    decoder = File(dir, FILES[1]).path,
                    joiner = File(dir, FILES[2]).path,
                ),
                tokens = File(dir, FILES[3]).path,
                modelType = "nemo_transducer",
                numThreads = 4,
            ),
        )
        return OfflineRecognizer(config = config)
    }

    fun transcribe(recognizer: OfflineRecognizer, samples: ShortArray, size: Int): String =
        chunks(samples, size).joinToString(" ") { chunk ->
            val stream = recognizer.createStream()
            try {
                stream.acceptWaveform(chunk, SAMPLE_RATE_HZ)
                recognizer.decode(stream)
                recognizer.getResult(stream).text.trim()
            } finally {
                stream.release()
            }
        }.trim()

    // Long audio blows up encoder memory, so cut at the quietest frame near each 30s mark.
    private fun chunks(samples: ShortArray, size: Int) = sequence {
        val maxLen = CHUNK_MAX_S * SAMPLE_RATE_HZ
        val frame = (FRAME_S * SAMPLE_RATE_HZ).toInt()
        var start = 0
        while (size - start > maxLen) {
            var cut = start + maxLen
            var quietest = Double.MAX_VALUE
            var pos = start + maxLen - CHUNK_SEARCH_S * SAMPLE_RATE_HZ
            while (pos + frame <= start + maxLen) {
                var energy = 0.0
                for (i in pos until pos + frame) energy += samples[i].toDouble() * samples[i]
                if (energy < quietest) {
                    quietest = energy
                    cut = pos + frame / 2
                }
                pos += frame
            }
            yield(toFloat(samples, start, cut))
            start = cut
        }
        yield(toFloat(samples, start, size))
    }

    private fun toFloat(samples: ShortArray, from: Int, to: Int) =
        FloatArray(to - from) { samples[from + it] / 32768f }
}
