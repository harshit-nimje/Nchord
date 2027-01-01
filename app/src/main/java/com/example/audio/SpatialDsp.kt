package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reverb-free stage and punch: bass stays mono, only the side signal above 220 Hz is widened,
 * the centre (vocals, kick) is kept solid, low-end attacks get a lift and a linked limiter
 * catches the overs. No delay lines on the main path, so nothing smears or echoes.
 */
internal class SpatialDsp(sampleRate: Int) {

    private class Biquad(
        private val b0: Float, private val b1: Float, private val b2: Float,
        private val a1: Float, private val a2: Float
    ) {
        private var z1 = 0f
        private var z2 = 0f
        fun run(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    private val rate = sampleRate.coerceAtLeast(8000).toFloat()
    private val sideHighPass = highPass(220f)
    private val sideAir = shelf(6000f, 2f, high = true)
    private val thump = shelf(95f, 4f, high = false)
    private val speakerBody = shelf(220f, 2f, high = false)
    private val presence = peak(3200f, 1.5f, 0.9f)
    private val air = shelf(9500f, 2f, high = true)

    private val lowCoeff = onePole(150f)
    private var low = 0f
    private var fast = 0f
    private var slow = 0f
    private val fastAttack = timeCoeff(2f)
    private val fastRelease = timeCoeff(60f)
    private val slowAttack = timeCoeff(40f)
    private val slowRelease = timeCoeff(200f)
    private var gain = 1f
    private val limiterRelease = timeCoeff(90f)

    var outLeft = 0f
        private set
    var outRight = 0f
        private set

    fun process(left: Float, right: Float, speaker: Boolean) {
        var mid = (left + right) * 0.5f
        val rawSide = (left - right) * 0.5f
        val highSide = sideHighPass.run(rawSide)
        // A phone speaker has no real bass or width to give, so it gets gentler settings.
        val width = if (speaker) 1.15f else 1.4f
        val side = sideAir.run(highSide) * width

        low += lowCoeff * (mid - low)
        val level = abs(low)
        fast += (if (level > fast) fastAttack else fastRelease) * (level - fast)
        slow += (if (level > slow) slowAttack else slowRelease) * (level - slow)
        val attack = ((fast - slow) / (slow + 0.02f)).coerceIn(0f, 1f)

        mid = if (speaker) speakerBody.run(mid) else thump.run(mid)
        mid += low * attack * (if (speaker) 0.15f else 0.4f)
        mid = air.run(presence.run(mid))

        val l = (mid + side) * PREAMP
        val r = (mid - side) * PREAMP
        val top = maxOf(abs(l), abs(r))
        val target = if (top > CEILING) CEILING / top else 1f
        gain = if (target < gain) target else gain + limiterRelease * (target - gain)
        outLeft = l * gain
        outRight = r * gain
    }

    private fun timeCoeff(ms: Float) = 1f - exp(-1f / (rate * ms / 1000f))
    private fun onePole(hz: Float) = 1f - exp((-2.0 * PI * hz / rate).toFloat())

    private fun highPass(hz: Float): Biquad {
        val w = 2 * PI * hz / rate
        val alpha = sin(w) / (2 * 0.707)
        val c = cos(w)
        return biquad((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    private fun peak(hz: Float, db: Float, q: Float): Biquad {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * hz.coerceAtMost(rate * 0.45f) / rate
        val alpha = sin(w) / (2 * q)
        val c = cos(w)
        return biquad(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    private fun shelf(hz: Float, db: Float, high: Boolean): Biquad {
        val a = 10.0.pow(db / 40.0)
        val w = 2 * PI * hz.coerceAtMost(rate * 0.45f) / rate
        val c = cos(w)
        val s = 2 * sqrt(a) * sin(w) / sqrt(2.0)
        val k = if (high) -1.0 else 1.0
        return biquad(
            a * ((a + 1) - k * (a - 1) * c + s),
            k * 2 * a * ((a - 1) - k * (a + 1) * c),
            a * ((a + 1) - k * (a - 1) * c - s),
            (a + 1) + k * (a - 1) * c + s,
            k * -2 * ((a - 1) + k * (a + 1) * c),
            (a + 1) + k * (a - 1) * c - s
        )
    }

    private fun biquad(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) =
        Biquad((b0 / a0).toFloat(), (b1 / a0).toFloat(), (b2 / a0).toFloat(), (a1 / a0).toFloat(), (a2 / a0).toFloat())

    private companion object {
        const val PREAMP = 0.79f // -2 dB of headroom for the boosts
        const val CEILING = 0.97f
    }
}
