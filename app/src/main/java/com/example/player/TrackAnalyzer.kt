package com.example.player

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.core.net.toUri
import com.example.audio.LoudnessMeter
import com.example.domain.BeatAnalyzer
import com.example.domain.BeatMap
import java.io.File
import java.io.FileInputStream
import java.nio.ByteOrder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch

/**
 * Decodes the playing song faster than real time and builds its [BeatMap].
 * No microphone permission. Streams are read a second time, so it uses extra data.
 */
internal class TrackAnalyzer(private val context: Context, private val scope: CoroutineScope) {
    @Volatile
    var current: BeatMap? = null
        private set
    @Volatile
    private var key: String? = null

    /** The map only for [trackKey], so a previous song's beats never land on a new one. */
    fun mapFor(trackKey: String): BeatMap? = if (key == trackKey) current else null
    private var job: Job? = null
    /** False for a Spotify-mode pass: the map lands once, whole, with no partial publishes. */
    private var progressive = true
    private val done = object : LinkedHashMap<String, BeatMap>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, BeatMap>) = size > 6
    }

    @Synchronized
    fun start(trackKey: String, url: String, headers: Map<String, String>, progressive: Boolean = true) {
        if (trackKey == key && (job?.isActive == true || current != null)) return
        stop()
        key = trackKey
        this.progressive = progressive
        synchronized(done) { done[trackKey] }?.let { current = it; return }
        job = scope.launch(Dispatchers.Default) {
            try {
                decode(trackKey, url, headers)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("TrackAnalyzer", "Beat analysis failed: ${e.message}")
            }
        }
    }

    @Synchronized
    fun stop() {
        job?.cancel()
        job = null
        key = null
        current = null
    }

    private suspend fun CoroutineScope.decode(trackKey: String, url: String, headers: Map<String, String>) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            when {
                url.startsWith("/") || url.startsWith("file://") ->
                    FileInputStream(File(url.removePrefix("file://"))).use { extractor.setDataSource(it.fd) }
                url.startsWith("content://") -> extractor.setDataSource(context, url.toUri(), null)
                else -> extractor.setDataSource(url, headers)
            }
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return
            val format = extractor.getTrackFormat(track)
            extractor.selectTrack(track)
            val decoder = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var isFloat = false
            var analyzer: BeatAnalyzer? = null
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var nextPublishUs = 4_000_000L
            var buffers = 0
            // RMS over the decoded samples: what the loudness stage levels the track to.
            var sumSquares = 0.0
            var sampleCount = 0L
            while (true) {
                ensureActive()
                if (!inputDone) {
                    val index = decoder.dequeueInputBuffer(5_000)
                    if (index >= 0) {
                        val size = extractor.readSampleData(decoder.getInputBuffer(index)!!, 0)
                        if (size < 0) {
                            decoder.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val out = decoder.dequeueOutputBuffer(info, 5_000)
                if (out == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = decoder.outputFormat
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    isFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (out >= 0) {
                    val sink = analyzer ?: BeatAnalyzer(rate).also { analyzer = it }
                    val buffer = decoder.getOutputBuffer(out)!!.order(ByteOrder.nativeOrder())
                    buffer.position(info.offset)
                    buffer.limit(info.offset + info.size)
                    if (isFloat) {
                        val samples = buffer.asFloatBuffer()
                        while (samples.remaining() >= channels) {
                            var mono = 0f
                            repeat(channels) { mono += samples.get() }
                            val sample = mono / channels
                            sink.add(sample)
                            sumSquares += (sample * sample).toDouble()
                            sampleCount++
                        }
                    } else {
                        val samples = buffer.asShortBuffer()
                        while (samples.remaining() >= channels) {
                            var mono = 0f
                            repeat(channels) { mono += samples.get() / 32768f }
                            val sample = mono / channels
                            sink.add(sample)
                            sumSquares += (sample * sample).toDouble()
                            sampleCount++
                        }
                    }
                    decoder.releaseOutputBuffer(out, false)
                    // Decoding a whole file flat out starves the frame thread: breathe a little.
                    if (++buffers % 128 == 0) delay(2L)
                    val end = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    if (end || (progressive && info.presentationTimeUs >= nextPublishUs)) {
                        nextPublishUs += 15_000_000L
                        val map = sink.build()
                        ensureActive()
                        current = map
                        if (end) synchronized(done) { done[trackKey] = map }
                    }
                    if (end) {
                        if (sampleCount > 0L) {
                            val rms = kotlin.math.sqrt(sumSquares / sampleCount)
                            LoudnessMeter.put(
                                trackKey,
                                (20.0 * kotlin.math.log10(rms.coerceAtLeast(1e-6))).toFloat(),
                            )
                        }
                        return
                    }
                }
            }
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }
}
