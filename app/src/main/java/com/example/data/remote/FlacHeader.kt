package com.example.data.remote

import java.util.Locale

/** What a FLAC file's own STREAMINFO block says it contains. */
data class FlacInfo(
    val sampleRateHz: Int,
    val channels: Int,
    val bitsPerSample: Int,
    val totalSamples: Long,
)

/**
 * Reads the first metadata block of a FLAC stream, so the lossless badge reports the
 * sample rate and bit depth the file actually carries instead of a guessed 16/44.1.
 */
object FlacHeader {

    /** Null unless [bytes] starts with "fLaC" and its first metadata block is STREAMINFO. */
    fun parse(bytes: ByteArray): FlacInfo? {
        if (bytes.size < 42) return null
        if (bytes[0] != 'f'.code.toByte() || bytes[1] != 'L'.code.toByte() ||
            bytes[2] != 'a'.code.toByte() || bytes[3] != 'C'.code.toByte()
        ) return null
        // Metadata block header: bit 7 is the last-block flag, the low 7 bits the type (0 = STREAMINFO).
        if ((bytes[4].toInt() and 0x7F) != 0) return null

        fun b(i: Int): Int = bytes[i].toInt() and 0xFF

        // STREAMINFO data starts at byte 8: 16-bit min/max block size, 24-bit min/max frame size,
        // then a 64-bit field split 20 | 3 | 5 | 36.
        val rate = (b(18) shl 12) or (b(19) shl 4) or (b(20) shr 4)
        val channels = ((b(20) shr 1) and 0x07) + 1
        val bits = (((b(20) and 0x01) shl 4) or (b(21) shr 4)) + 1
        val total = ((b(21) and 0x0F).toLong() shl 32) or
            (b(22).toLong() shl 24) or (b(23).toLong() shl 16) or
            (b(24).toLong() shl 8) or b(25).toLong()
        if (rate <= 0 || bits <= 0) return null
        return FlacInfo(sampleRateHz = rate, channels = channels, bitsPerSample = bits, totalSamples = total)
    }

    fun rateLabel(hz: Int): String =
        if (hz % 1000 == 0) "${hz / 1000} kHz"
        else String.format(Locale.ROOT, "%.1f kHz", hz / 1000.0)
}
