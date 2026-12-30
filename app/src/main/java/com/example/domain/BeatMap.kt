package com.example.domain

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Attacks (drum hits, or struck notes in drumless music) and loudness of one song, in song time. */
class BeatMap(
    val beatMs: LongArray,
    val strength: FloatArray,
    private val levels: Array<FloatArray>,
    private val hopMs: Double
) {
    /** Low, mid, high level (0..1) at [positionMs], or null if that part isn't analysed yet. */
    fun levelsAt(positionMs: Long): FloatArray? = levels.getOrNull((positionMs / hopMs).toInt())

    /** Index of the first beat at or after [ms]. */
    fun firstBeatFrom(ms: Long): Int {
        val i = beatMs.binarySearch(ms)
        return if (i >= 0) i else -i - 1
    }
}

/**
 * Offline onset engine. No tempo is assumed, so slow piano and fast drumming work the same way.
 * Spectrum is compared with its own recent neighbourhood (SuperFlux), so held notes and vibrato
 * cancel out and only new attacks remain. Feed mono samples, [build] at any point.
 */
class BeatAnalyzer(inputRate: Int) {
    private val decimate = max(1, inputRate / 22_050)
    private val rate = inputRate.toDouble() / decimate
    private val hopMs = HOP * 1000.0 / rate
    private var carry = 0f
    private var carried = 0
    private val ring = FloatArray(SIZE)
    private var written = 0
    private val window = FloatArray(SIZE) { (0.5 - 0.5 * cos(2 * PI * it / SIZE)).toFloat() }
    private val re = FloatArray(SIZE)
    private val im = FloatArray(SIZE)
    private val history = Array(3) { FloatArray(SIZE / 2) }
    private var frame = 0
    private val lowEnd = max(2, (160 * SIZE / rate).toInt())
    private val midEnd = (2_000 * SIZE / rate).toInt()

    private val onset = ArrayList<Float>(4096)
    private val levels = ArrayList<FloatArray>(4096)

    fun add(sample: Float) {
        carry += sample
        if (++carried < decimate) return
        ring[written % SIZE] = carry / decimate
        carry = 0f
        carried = 0
        written++
        if (written >= SIZE && (written - SIZE) % HOP == 0) analyseFrame()
    }

    private fun analyseFrame() {
        for (i in 0 until SIZE) {
            re[i] = ring[(written + i) % SIZE] * window[i]
            im[i] = 0f
        }
        fft(re, im)
        val now = history[frame % 3]
        val before = history[(frame + 1) % 3] // two frames ago
        val energy = FloatArray(3)
        val flux = FloatArray(3)
        for (k in 1 until SIZE / 2) {
            val magnitude = sqrt(re[k] * re[k] + im[k] * im[k]) / (SIZE / 4)
            now[k] = ln(1f + 100f * magnitude)
        }
        for (k in 1 until SIZE / 2) {
            val band = if (k <= lowEnd) 0 else if (k <= midEnd) 1 else 2
            energy[band] += now[k] * now[k]
            if (frame >= 2) {
                val reference = max(before[k], max(before[k - 1], before[min(k + 1, SIZE / 2 - 1)]))
                flux[band] += max(0f, now[k] - reference)
            }
        }
        val counts = intArrayOf(lowEnd, midEnd - lowEnd, SIZE / 2 - 1 - midEnd)
        // Kick weighs most; hi-hats least, so they don't drown the pulse.
        onset.add(3f * flux[0] / counts[0] + 2f * flux[1] / counts[1] + 0.7f * flux[2] / counts[2])
        levels.add(FloatArray(3) { sqrt(energy[it] / counts[it]) })
        frame++
    }

    fun build(): BeatMap {
        val size = onset.size
        val values = onset.toFloatArray()
        val times = ArrayList<Long>()
        val power = ArrayList<Float>()
        val around = (1_500 / hopMs).toInt()
        val near = max(1, (60 / hopMs).toInt())
        val minGap = (120 / hopMs).toInt()
        var last = -minGap
        for (i in 0 until size) {
            val v = values[i]
            if (v < FLOOR || i - last < minGap) continue
            if ((max(0, i - near)..min(size - 1, i + near)).any { values[it] > v }) continue
            var sum = 0f
            var peak = 0f
            val from = max(0, i - around)
            val to = min(size - 1, i + around)
            for (k in from..to) {
                sum += values[k]
                peak = max(peak, values[k])
            }
            // Stand out from the background, and not be tiny next to the main hits nearby.
            if (v < 2f * sum / (to - from + 1) || v < 0.3f * peak) continue
            last = i
            // The attack sits near the end of the analysis window that first sees it rise.
            times.add((i * hopMs + LEAD * 1000.0 / rate).toLong())
            power.add((v / peak).coerceIn(0.3f, 1f))
        }
        val top = FloatArray(3) { 1f }
        for (l in levels) for (b in 0 until 3) top[b] = max(top[b], l[b])
        val scaled = Array(levels.size) { i -> FloatArray(3) { levels[i][it] / top[it] } }
        return BeatMap(times.toLongArray(), power.toFloatArray(), scaled, hopMs)
    }

    private fun fft(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j or bit
            if (i < j) {
                re[i] = re[j].also { re[j] = re[i] }
                im[i] = im[j].also { im[j] = im[i] }
            }
        }
        var length = 2
        while (length <= n) {
            val angle = -2 * PI / length
            val stepRe = cos(angle).toFloat()
            val stepIm = sin(angle).toFloat()
            var start = 0
            while (start < n) {
                var wr = 1f
                var wi = 0f
                for (k in 0 until length / 2) {
                    val a = start + k
                    val b = a + length / 2
                    val tr = re[b] * wr - im[b] * wi
                    val ti = re[b] * wi + im[b] * wr
                    re[b] = re[a] - tr
                    im[b] = im[a] - ti
                    re[a] += tr
                    im[a] += ti
                    val next = wr * stepRe - wi * stepIm
                    wi = wr * stepIm + wi * stepRe
                    wr = next
                }
                start += length
            }
            length = length shl 1
        }
    }

    private companion object {
        const val SIZE = 1024
        const val HOP = 256
        const val LEAD = 700
        const val FLOOR = 0.15f
    }
}
