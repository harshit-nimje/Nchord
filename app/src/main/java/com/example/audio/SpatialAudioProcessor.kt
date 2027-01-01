// Ported from Auris (OreoMuncher45/Auris, GPL-3.0).
// NChord is GPL-3.0; see LICENSE and NOTICE.
package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.audio.AudioBlock
import com.example.audio.FloatAudioProcessor
import com.example.audio.PcmBoundary
import java.nio.ByteOrder

/**
 * Media3 wrapper around [SpatialDsp]. Runs inside ExoPlayer's own pipeline, so it behaves the
 * same on every phone, with or without a vendor surround engine.
 */
@UnstableApi
class SpatialAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var enabled: Boolean = false

    private var dsp: SpatialDsp? = null

    fun configure(sampleRate: Int, channelCount: Int) {
        dsp = if (sampleRate > 0 && channelCount >= 2) SpatialDsp(sampleRate) else null
    }

    /** Processes the front L/R pair of interleaved Float32 audio in place. */
    fun process(block: AudioBlock) {
        val engine = dsp ?: return
        if (!enabled || block.frameCount == 0 || block.channelCount < 2) return
        for (frame in 0 until block.frameCount) {
            val base = frame * block.channelCount
            engine.process(block.samples[base], block.samples[base + 1], speakerOutput)
            block.samples[base] = engine.outLeft
            block.samples[base + 1] = engine.outRight
        }
    }

    /** NOT_SET, never a throw: a throwing processor kills the whole sink for mono and 5.1 files. */
    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
        return inputAudioFormat
    }

    override fun onFlush() {
        if (inputAudioFormat.sampleRate > 0) configure(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
    }

    override fun onReset() {
        dsp = null
    }

    override fun queueInput(inputBuffer: java.nio.ByteBuffer) {
        val frameCount = inputBuffer.remaining() / BYTES_PER_FRAME
        if (frameCount == 0) return
        val outputBuffer = replaceOutputBuffer(frameCount * BYTES_PER_FRAME)
        val engine = dsp
        if (!enabled || engine == null) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        outputBuffer.order(ByteOrder.nativeOrder())
        val invScale = 1.0f / 32768.0f
        repeat(frameCount) {
            val left = inputBuffer.short.toFloat() * invScale
            val right = inputBuffer.short.toFloat() * invScale
            engine.process(left, right, speakerOutput)
            outputBuffer.putShort(PcmBoundary.clamp16FromFloat(engine.outLeft))
            outputBuffer.putShort(PcmBoundary.clamp16FromFloat(engine.outRight))
        }
        outputBuffer.flip()
    }

    companion object {
        /** Set by the player when a track starts; shared by both chains of a crossfade. */
        @Volatile
        var speakerOutput: Boolean = false
        private const val BYTES_PER_FRAME = 4 // stereo, 16-bit
    }
}
