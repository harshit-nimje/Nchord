package com.example.domain

import kotlin.math.sqrt

/**
 * Onset detector for kicks: fires when low-band energy jumps well above its own recent jumps.
 * The threshold adapts per song, so quiet and compressed mixes both work.
 */
internal class BeatDetector {
    private val history = FloatArray(32)
    private var filled = 0
    private var cursor = 0
    private var previous = Float.NaN
    private var lastBeatMs = -1_000L

    /** Returns beat strength 0.5..1 on an onset, else 0. [lowEnergy] is log-scaled. */
    fun onFrame(lowEnergy: Float, nowMs: Long): Float {
        val flux = if (previous.isNaN()) 0f else (lowEnergy - previous).coerceAtLeast(0f)
        previous = lowEnergy

        var mean = 0f
        for (i in 0 until filled) mean += history[i]
        if (filled > 0) mean /= filled
        var variance = 0f
        for (i in 0 until filled) variance += (history[i] - mean) * (history[i] - mean)
        val deviation = if (filled > 0) sqrt(variance / filled) else 0f

        history[cursor] = flux
        cursor = (cursor + 1) % history.size
        if (filled < history.size) filled++

        val threshold = maxOf(MIN_FLUX, mean + 1.3f * deviation)
        if (flux <= threshold || nowMs - lastBeatMs < REFRACTORY_MS) return 0f
        lastBeatMs = nowMs
        return (0.5f + (flux - threshold) * 0.8f).coerceAtMost(1f)
    }

    private companion object {
        const val MIN_FLUX = 0.12f
        const val REFRACTORY_MS = 240L
    }
}
