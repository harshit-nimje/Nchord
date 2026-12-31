package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Media3 wrapper around the ported [LoudnessProcessor]: turns the sink's 16-bit PCM into
 * Float32 blocks, runs the loudness stage (per-track gain plus its peak limiter) and writes
 * the result back.
 */
@UnstableApi
class LoudnessAudioProcessor : BaseAudioProcessor() {

    val loudness = LoudnessProcessor()

    private var channels = 0
    private var block: AudioBlock? = null

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount < 1) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        block = AudioBlock(channels, MAX_FRAMES)
        loudness.configure(inputAudioFormat.sampleRate, channels)
        return inputAudioFormat
    }

    override fun onFlush() {
        loudness.flush()
        block?.clear()
    }

    override fun onReset() {
        loudness.reset()
        block = null
        channels = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytesPerFrame = BYTES_PER_SAMPLE * channels
        if (bytesPerFrame == 0) return
        val frames = inputBuffer.remaining() / bytesPerFrame
        if (frames == 0) return
        val outputBuffer = replaceOutputBuffer(frames * bytesPerFrame)
        val blk = block ?: return

        var remaining = frames
        while (remaining > 0) {
            val decoded = PcmBoundary.decode(inputBuffer, PcmEncoding.PCM_16BIT, blk, minOf(remaining, MAX_FRAMES))
            if (decoded == 0) break
            loudness.process(blk)
            PcmBoundary.encode(blk, PcmEncoding.PCM_16BIT, outputBuffer, 0, decoded)
            remaining -= decoded
        }
        outputBuffer.flip()
    }

    private companion object {
        const val BYTES_PER_SAMPLE = 2
        const val MAX_FRAMES = 4096
    }
}
