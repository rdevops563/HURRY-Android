
package com.arya.jarvic

import android.content.res.AssetManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class WakeWordEngine(
    private val assets: AssetManager
) {
    companion object {
        private const val TAG = "HURRY_WAKE"
        private const val SAMPLE_RATE = 16000
    }

    private val running = AtomicBoolean(false)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var recorder: AudioRecord? = null

    @Volatile
    private var spotter: KeywordSpotter? = null

    @Volatile
    private var stream: com.k2fsa.sherpa.onnx.OnlineStream? = null

    @Volatile
    private var worker: Thread? = null

    @Volatile
    var onWake: (() -> Unit)? = null

    fun start() {
        if (!running.compareAndSet(false, true)) return

        worker = thread(name = "HURRY-WakeWord") {
            try {
                val config = KeywordSpotterConfig(
                    featConfig = FeatureConfig(
                        sampleRate = SAMPLE_RATE,
                        featureDim = 80
                    ),
                    modelConfig = OnlineModelConfig(
                        transducer = OnlineTransducerModelConfig(
                            encoder = "kws/encoder-epoch-13-avg-2-chunk-16-left-64.int8.onnx",
                            decoder = "kws/decoder-epoch-13-avg-2-chunk-16-left-64.onnx",
                            joiner = "kws/joiner-epoch-13-avg-2-chunk-16-left-64.int8.onnx"
                        ),
                        tokens = "kws/tokens.txt",
                        numThreads = 2,
                        provider = "cpu",
                        modelType = "zipformer2"
                    ),
                    keywordsFile = "kws/keywords.txt",
                    keywordsScore = 1.5f,
                    keywordsThreshold = 0.25f
                )

                val kws = KeywordSpotter(
                    assetManager = assets,
                    config = config
                )
                spotter = kws

                val bufferSize = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )

                check(bufferSize > 0) {
                    "Invalid microphone buffer size: $bufferSize"
                }

                val audio = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(bufferSize * 2, SAMPLE_RATE)
                )

                check(audio.state == AudioRecord.STATE_INITIALIZED) {
                    "Microphone initialization failed"
                }

                recorder = audio

                val kwsStream = kws.createStream()
                stream = kwsStream

                audio.startRecording()

                val buffer = ShortArray(1600)

                Log.i(TAG, "Wake-word listening started")

                while (running.get()) {
                    val count = audio.read(
                        buffer,
                        0,
                        buffer.size
                    )

                    if (count <= 0) continue

                    val samples = FloatArray(count) {
                        buffer[it] / 32768.0f
                    }

                    kwsStream.acceptWaveform(
                        samples,
                        SAMPLE_RATE
                    )

                    while (kws.isReady(kwsStream)) {
                        kws.decode(kwsStream)

                        val result = kws.getResult(kwsStream)

                        if (result.keyword.isNotBlank()) {
                            Log.i(
                                TAG,
                                "Wake word detected: ${result.keyword}"
                            )

                            kws.reset(kwsStream)
                            running.set(false)

                            mainHandler.post {
                                onWake?.invoke()
                            }

                            return@thread
                        }
                    }
                }

            } catch (error: Exception) {
                Log.e(TAG, "Wake-word engine error", error)

            } finally {
                running.set(false)

                try {
                    recorder?.let { audio ->
                        if (
                            audio.recordingState ==
                            AudioRecord.RECORDSTATE_RECORDING
                        ) {
                            audio.stop()
                        }
                        audio.release()
                    }
                } catch (error: Exception) {
                    Log.w(TAG, "AudioRecord release error", error)
                }

                recorder = null

                try {
                    stream?.release()
                } catch (error: Exception) {
                    Log.w(TAG, "Stream release error", error)
                }

                stream = null

                try {
                    spotter?.release()
                } catch (error: Exception) {
                    Log.w(TAG, "KeywordSpotter release error", error)
                }

                spotter = null

                Log.i(TAG, "Wake-word listening stopped")
            }
        }
    }

    fun stop() {
        running.set(false)

        try {
            recorder?.let { audio ->
                if (
                    audio.recordingState ==
                    AudioRecord.RECORDSTATE_RECORDING
                ) {
                    audio.stop()
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Microphone stop error", error)
        }
    }

    fun isRunning(): Boolean = running.get()
}
