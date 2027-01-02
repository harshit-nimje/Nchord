package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Headphone stage: bass stays mono and untouched, real stereo content is pushed well out, mono
 * content gets a decorrelated copy so it has width too, and a few sub-30 ms reflections put the
 * band outside your head. Mono downmix of the dry signal is unchanged by the widening, since it
 * all goes into the side. A linked limiter catches the overs.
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

    private class Delay(size: Int) {
        private val buffer = FloatArray(size.coerceAtLeast(1))
        private var at = 0
        /** The sample written [size] calls ago. */
        fun run(x: Float): Float {
            val y = buffer[at]
            buffer[at] = x
            if (++at == buffer.size) at = 0
            return y
        }
    }

    private class AllPass(size: Int) {
        private val buffer = FloatArray(size.coerceAtLeast(1))
        private var at = 0
        fun run(x: Float): Float {
            val held = buffer[at]
            val y = held - 0.6f * x
            buffer[at] = x + 0.6f * y
            if (++at == buffer.size) at = 0
            return y
        }
    }

    private val rate = sampleRate.coerceAtLeast(8000).toFloat()
    // Two in series: nothing below ~220 Hz leaks into the side.
    private val sideHighPass = highPass(220f)
    private val sideHighPass2 = highPass(220f)
    private val sideAir = shelf(5000f, 3f, high = true)
    private val centreHighPass = highPass(350f)
    private val spread1 = AllPass(samples(4.3f))
    private val spread2 = AllPass(samples(7.9f))
    private val roomHighPassL = highPass(300f)
    private val roomHighPassR = highPass(300f)
    // Different times per ear, so the two sides never sum into one echo.
    private val crossToL = Delay(samples(11.3f))
    private val crossToR = Delay(samples(14.9f))
    private val lateL = Delay(samples(23.5f))
    private val lateR = Delay(samples(28.1f))
    private val roomDamp = onePole(5500f)
    private var roomL = 0f
    private var roomR = 0f
    private val clarity = peak(2800f, 1.5f, 0.8f)
    private val air = shelf(9500f, 2.5f, high = true)
    private var gain = 1f
    private val limiterRelease = timeCoeff(90f)

    var outLeft = 0f
        private set
    var outRight = 0f
        private set

    fun process(left: Float, right: Float, speaker: Boolean) {
        var mid = (left + right) * 0.5f
        val highSide = sideHighPass2.run(sideHighPass.run((left - right) * 0.5f))
        val spread = spread2.run(spread1.run(centreHighPass.run(mid)))
        // A phone speaker is too narrow for a room, so it only gets width.
        val side = sideAir.run(highSide) * (if (speaker) 1.8f else 2.4f) + spread * (if (speaker) 0.15f else 0.32f)

        val hpL = roomHighPassL.run(left)
        val hpR = roomHighPassR.run(right)
        val earlyL = crossToL.run(hpR) * 0.24f + lateL.run(hpL) * 0.14f
        val earlyR = crossToR.run(hpL) * 0.24f - lateR.run(hpR) * 0.14f
        roomL += roomDamp * (earlyL - roomL)
        roomR += roomDamp * (earlyR - roomR)
        val room = if (speaker) 0f else 1f

        // Centre sits slightly back so the sides read as separate, with clarity instead of bass.
        mid = air.run(clarity.run(mid)) * 0.95f

        val l = (mid + side + roomL * room) * PREAMP
        val r = (mid - side + roomR * room) * PREAMP
        val top = maxOf(abs(l), abs(r))
        val target = if (top > CEILING) CEILING / top else 1f
        gain = if (target < gain) target else gain + limiterRelease * (target - gain)
        outLeft = l * gain
        outRight = r * gain
    }

    private fun samples(ms: Float) = (rate * ms / 1000f).toInt()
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
        const val PREAMP = 0.8f // -2 dB of headroom for width and reflections
        const val CEILING = 0.97f
    }
}
