package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Deterministic per-song geometric & rhythmic wave signature so each track has its own
 * recognizable wave choreography, wavelength density, and tempo-locked pulse cadence.
 */
data class SongGrooveProfile(
    val signatureKey: String,
    val bpm: Float,
    val choreographyMode: Int, // 0 = Radial Shockwave, 1 = Twin-Driver Interference, 2 = Chladni Cymatics, 3 = Spiral Strobe
    val ringFrequency: Float,
    val lobeCount: Int,
    val latticeFreqX: Float,
    val latticeFreqY: Float,
    val spiralTwist: Float
) {
    companion object {
        private const val TWO_PI_F = (PI * 2.0).toFloat()

        fun fromTrack(trackKey: String, titleHint: String = ""): SongGrooveProfile {
            val cleanKey = trackKey.ifBlank { "default_nchord_groove" }
            val seed = (cleanKey.hashCode() * 31) xor titleHint.hashCode()
            val absSeed = abs(seed.toLong()).toInt()
            val lower = titleHint.lowercase()

            val bpm = when {
                lower.contains("slow") || lower.contains("acoustic") || lower.contains("nocturn") ||
                    lower.contains("lullaby") || lower.contains("ballad") -> 84f + (absSeed % 14)
                lower.contains("club") || lower.contains("techno") || lower.contains("house") ||
                    lower.contains("synth") || lower.contains("dance") || lower.contains("upbeat") -> 120f + (absSeed % 18)
                else -> 92f + (absSeed % 40)
            }

            val mode = (absSeed shr 2) and 3
            val ringFreq = 13.5f + ((absSeed shr 4) % 9) * 1.15f // 13.5 .. 22.7
            val lobes = 2 + ((absSeed shr 7) % 4) // 2..5 harmonic lobes
            val latX = 9.4f + ((absSeed shr 9) % 7) * 1.35f
            val latY = 10.2f + ((absSeed shr 11) % 7) * 1.30f
            val twist = (if ((absSeed and 1) == 0) 1f else -1f) * (6.8f + ((absSeed shr 13) % 6) * 1.25f)

            return SongGrooveProfile(
                signatureKey = "$cleanKey|$titleHint",
                bpm = bpm,
                choreographyMode = mode,
                ringFrequency = ringFreq,
                lobeCount = lobes,
                latticeFreqX = latX,
                latticeFreqY = latY,
                spiralTwist = twist + TWO_PI_F * 0f
            )
        }
    }
}

/**
 * Dot matrix driven by a real 2D wave simulation (damped wave equation on a grid twice as fine as
 * the dots). Dots never move; their size and brightness show the water height.
 *
 * - Tone wave: a continuous emitter on a screen edge. Pitch sets its height and frequency,
 *   loudness sets its amplitude.
 * - Beat wave: each kick drops a ring behind the cover art.
 * The wave equation is linear, so the two fields interfere naturally; they are kept apart only to
 * tint each with its own artwork colour.
 */
class ParticleSystem(val cols: Int = 19, val rows: Int = 33) {
    val count: Int = cols * rows
    val restNx = FloatArray(count)
    val restNy = FloatArray(count)
    val energy = FloatArray(count)
    val grooveRelief = FloatArray(count) // signed water height, -1..1
    val beatMix = FloatArray(count) // 0 = tone colour .. 1 = beat colour
    internal val topEdgeFadeLut = FloatArray(count)

    private val simW = (cols - 1) * 2 + 1
    private val simH = (rows - 1) * 2 + 1
    private var tone = FloatArray(simW * simH)
    private var tonePrev = FloatArray(simW * simH)
    private var beat = FloatArray(simW * simH)
    private var beatPrev = FloatArray(simW * simH)
    private val damp = FloatArray(simW * simH)

    private val cachedPx = FloatArray(count)
    private val cachedPy = FloatArray(count)
    private var lastUsableW = Float.NaN
    private var lastUsableH = Float.NaN
    private var cellAspect = 1.2f // cell height / width

    var activeProfile: SongGrooveProfile = SongGrooveProfile.fromTrack("default_nchord_groove")
        private set
    var liveBlend: Float = 0f
        private set
    private var liveBlendVel = 0f
    private var prevLow = 0f
    private var sinceKick = 10f
    private var pitch = 0.4f
    private var loudness = 0f
    private var phase = 0f
    private var accumulator = 0f

    init {
        for (r in 0 until rows) {
            val ny = r.toFloat() / (rows - 1)
            val fade = if (ny < 0.07f) (ny / 0.07f).coerceIn(0.32f, 1f) else 1f
            for (c in 0 until cols) {
                val i = r * cols + c
                restNx[i] = c.toFloat() / (cols - 1)
                restNy[i] = ny
                topEdgeFadeLut[i] = fade
            }
        }
        for (y in 0 until simH) for (x in 0 until simW) {
            val edge = minOf(x, simW - 1 - x, y, simH - 1 - y)
            // Sponge border: soaks up most of the reflection.
            damp[y * simW + x] = if (edge < 3) 0.93f + edge * 0.018f else 0.987f
        }
    }

    fun configureTrackSignature(trackKey: String, titleHint: String = "") {
        val key = "${trackKey.ifBlank { "default_nchord_groove" }}|$titleHint"
        if (key != activeProfile.signatureKey) activeProfile = SongGrooveProfile.fromTrack(trackKey, titleHint)
    }

    internal fun ensurePixelGrid(padX: Float, padY: Float, usableW: Float, usableH: Float) {
        if (usableW == lastUsableW && usableH == lastUsableH) return
        lastUsableW = usableW
        lastUsableH = usableH
        cellAspect = (usableH / (simH - 1)) / (usableW / (simW - 1))
        for (i in 0 until count) {
            cachedPx[i] = padX + restNx[i] * usableW
            cachedPy[i] = padY + restNy[i] * usableH
        }
    }

    internal fun pxAt(index: Int): Float = cachedPx[index]
    internal fun pyAt(index: Int): Float = cachedPy[index]

    /** Kick: a ring at the rim of the cover art, so it surfaces from behind it. */
    private fun dropBeat(power: Float, centerNy: Float) {
        val cx = (simW - 1) * 0.5f
        val cy = (simH - 1) * centerNy
        val radius = (simW - 1) * 0.38f
        for (y in 0 until simH) {
            val dy = (y - cy) * cellAspect
            for (x in 0 until simW) {
                val dx = x - cx
                val off = sqrt(dx * dx + dy * dy) - radius
                if (abs(off) < 3f) {
                    val bump = power * exp(-off * off / 2.5f)
                    val i = y * simW + x
                    beat[i] += bump
                    beatPrev[i] += bump // zero start velocity
                }
            }
        }
    }

    private fun propagate(cur: FloatArray, prev: FloatArray, extraDamp: Float) {
        // Writes the next state into prev; caller swaps.
        for (y in 0 until simH) {
            val row = y * simW
            for (x in 0 until simW) {
                val i = row + x
                val u = cur[i]
                val left = if (x > 0) cur[i - 1] else u
                val right = if (x < simW - 1) cur[i + 1] else u
                val up = if (y > 0) cur[i - simW] else u
                val down = if (y < simH - 1) cur[i + simW] else u
                val next = u + (u - prev[i]) * damp[i] * extraDamp + 0.2f * (left + right + up + down - 4f * u)
                prev[i] = next * 0.998f * extraDamp
            }
        }
    }

    /** Continuous emitter on a side edge: low notes start low on screen, high notes high. */
    private fun driveTone(centerNy: Float) {
        if (loudness < 0.02f) return
        val x = if (activeProfile.choreographyMode % 2 == 0) 0 else simW - 1
        val mid = ((simH - 1) * ((centerNy + 0.28f) - pitch * 0.62f)).toInt().coerceIn(4, simH - 5)
        val value = sin(phase) * loudness
        for (k in -4..4) tone[(mid + k) * simW + x] = value * (1f - abs(k) / 6f)
    }

    fun step(
        rawDtSeconds: Float,
        isPlaying: Boolean,
        bass: Float,
        mid: Float,
        treble: Float,
        activeNyCutoff: Float = 1f,
        subBass: Float = bass,
        lowMid: Float = (bass + mid) * 0.5f,
        upperMid: Float = (mid + treble) * 0.5f,
        songPositionSeconds: Float = -1f,
        playbackSpeed: Float = 1f,
        centerNy: Float = 0.43f
    ): Boolean {
        val dt = rawDtSeconds.coerceIn(0.001f, 0.050f)
        val speed = playbackSpeed.coerceIn(0.5f, 2.0f)

        if (isPlaying) {
            val bands = floatArrayOf(subBass, bass, lowMid, mid, upperMid, treble)
            var weight = 0f
            var moment = 0f
            var peak = 0f
            var sum = 0f
            for (b in bands.indices) {
                val v = bands[b].coerceIn(0f, 1f)
                weight += v * v
                moment += v * v * b
                sum += v
                if (v > peak) peak = v
            }
            // Spectral centroid = perceived pitch/brightness.
            val targetPitch = if (weight > 0f) ((moment / weight) / 5f - 0.1f) * 1.4f else pitch
            pitch += (targetPitch.coerceIn(0f, 1f) - pitch) * (dt * 4f)
            val targetLoud = ((peak * 0.6f + sum / 6f * 0.6f - 0.08f) * 1.15f).coerceIn(0f, 1f)
            loudness += (targetLoud - loudness) * (dt * if (targetLoud > loudness) 18f else 6f)

            sinceKick += dt
            val low = subBass * 0.6f + bass * 0.4f
            val rise = low - prevLow
            prevLow += (low - prevLow) * (dt * 14f).coerceAtMost(1f)
            if (rise > 0.07f && sinceKick > 0.22f) {
                sinceKick = 0f
                dropBeat((0.5f + rise * 2.5f).coerceAtMost(1.4f), centerNy)
            }
        } else {
            loudness = 0f
            prevLow = 0f
        }

        accumulator = (accumulator + dt * speed).coerceAtMost(6f / 120f)
        val extraDamp = if (isPlaying) 1f else 0.985f
        while (accumulator >= 1f / 120f) {
            accumulator -= 1f / 120f
            if (isPlaying) {
                phase += (1.6f + pitch * 3.6f) * (2f * PI.toFloat() / 120f)
                driveTone(centerNy)
            }
            propagate(tone, tonePrev, extraDamp)
            tone = tonePrev.also { tonePrev = tone }
            propagate(beat, beatPrev, extraDamp)
            beat = beatPrev.also { beatPrev = beat }
        }

        val targetBlend = if (isPlaying) 1f else 0f
        liveBlendVel += ((targetBlend - liveBlend) * 36f - 11.5f * liveBlendVel) * dt
        liveBlend = (liveBlend + liveBlendVel * dt).coerceIn(0f, 1f)

        var residual = 0f
        for (i in 0 until count) {
            if (restNy[i] > activeNyCutoff) {
                energy[i] = 0f
                grooveRelief[i] = 0f
                beatMix[i] = 0f
                continue
            }
            val s = (i / cols) * 2 * simW + (i % cols) * 2
            val a = tone[s]
            val b = beat[s]
            val h = (a + b) * 1.7f
            val floorGlow = if (isPlaying) 0.02f + loudness * 0.04f else 0f
            grooveRelief[i] = h.coerceIn(-1f, 1f)
            energy[i] = (abs(h) + floorGlow).coerceIn(0f, 1f)
            beatMix[i] = abs(b) / (abs(a) + abs(b) + 0.0001f)
            if (abs(h) > residual) residual = abs(h)
        }

        if (!isPlaying && residual < 0.012f) {
            tone.fill(0f); tonePrev.fill(0f); beat.fill(0f); beatPrev.fill(0f)
            energy.fill(0f); grooveRelief.fill(0f); beatMix.fill(0f)
            liveBlend = 0f
            liveBlendVel = 0f
            return false
        }
        return true
    }

    fun maxAbsDisplacement(): Float = 0f
    fun maxEnergy(): Float = energy.maxOrNull() ?: 0f
    fun reliefSpan(): Float =
        ((grooveRelief.maxOrNull() ?: 0f) - (grooveRelief.minOrNull() ?: 0f)).coerceAtLeast(0f)

    companion object {
        /** Cheap approximation of `x.pow(1.06f)` on `[0, 1]`. */
        internal fun fastCrestPower(x: Float): Float {
            val c = x.coerceIn(0f, 1f)
            return c * (0.94f + 0.06f * c)
        }
    }
}

private class CutoffRatioHolder(var activeNyCutoff: Float = 1f, var centerNy: Float = 0.43f)

@Composable
fun NothingParticleMatrixBackdrop(
    isPlaying: Boolean,
    visible: Boolean,
    spectrum: List<Float>,
    sixBandSpectrum: List<Float> = emptyList(),
    trackSignatureKey: String = "",
    trackTitleHint: String = "",
    playbackSpeed: Float = 1f,
    accentColor: Color,
    secondaryColor: Color = accentColor,
    artCenterYPx: Float = Float.NaN,
    staticCutoffYPx: Float = Float.MAX_VALUE,
    onFrameRendered: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val particleSystem = remember { ParticleSystem(cols = 19, rows = 33) }
    val cutoffHolder = remember { CutoffRatioHolder() }

    LaunchedEffect(trackSignatureKey, trackTitleHint) {
        particleSystem.configureTrackSignature(trackSignatureKey, trackTitleHint)
    }

    val lowPowerMode = LocalLowPowerAnimationMode.current
    val currentLowPower by rememberUpdatedState(lowPowerMode)
    val currentPlaying by rememberUpdatedState(isPlaying)
    val currentSpectrum by rememberUpdatedState(spectrum)
    val currentSixBands by rememberUpdatedState(sixBandSpectrum)
    val currentSpeed by rememberUpdatedState(playbackSpeed)
    val currentOnFrameRendered by rememberUpdatedState(onFrameRendered)

    val stageAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "particle_stage_alpha"
    )

    var frameTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(isPlaying, visible) {
        if (!visible && !isPlaying && particleSystem.liveBlend <= 0.005f) return@LaunchedEffect
        var lastFrameNanos = 0L
        var keepStepping = true
        while (keepStepping) {
            withFrameNanos { nowNanos ->
                if (lastFrameNanos != 0L && currentLowPower && (nowNanos - lastFrameNanos) in 0L until 32_000_000L) {
                    return@withFrameNanos
                }
                val dtSec = if (lastFrameNanos == 0L) {
                    1f / 60f
                } else {
                    ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.050f)
                }
                lastFrameNanos = nowNanos

                val six = currentSixBands
                val spec = currentSpectrum
                val subBass: Float
                val bass: Float
                val lowMid: Float
                val mid: Float
                val upperMid: Float
                val treble: Float
                if (six.size >= 6) {
                    subBass = six[0]
                    bass = six[1]
                    lowMid = six[2]
                    mid = six[3]
                    upperMid = six[4]
                    treble = six[5]
                } else {
                    subBass = if (spec.size >= 2) spec[0] * 0.65f + spec[1] * 0.35f else 0.22f
                    bass = if (spec.size >= 4) spec[2] * 0.55f + spec[3] * 0.45f else 0.22f
                    lowMid = if (spec.size >= 6) (spec[4] + spec[5]) * 0.5f else 0.20f
                    mid = if (spec.size >= 8) (spec[6] + spec[7]) * 0.5f else 0.20f
                    upperMid = if (spec.size >= 10) (spec[8] + spec[9]) * 0.5f else 0.18f
                    treble = if (spec.size >= 12) (spec[10] + spec[11]) * 0.5f else 0.16f
                }

                val playingNow = currentPlaying && visible
                val activeMotion = particleSystem.step(
                    rawDtSeconds = dtSec,
                    isPlaying = playingNow,
                    bass = bass,
                    mid = mid,
                    treble = treble,
                    activeNyCutoff = cutoffHolder.activeNyCutoff,
                    subBass = subBass,
                    lowMid = lowMid,
                    upperMid = upperMid,
                    playbackSpeed = currentSpeed,
                    centerNy = cutoffHolder.centerNy
                )
                frameTick++
                // Refresh 46dp frosted button refraction on alternating frames while keeping Canvas at native 144Hz
                if ((frameTick and 1) == 0 || !playingNow) {
                    currentOnFrameRendered?.invoke()
                }
                keepStepping = playingNow || activeMotion
            }
        }
    }

    if (stageAlpha <= 0.005f) return

    val idleDotColor = Color(0xFF8C9099)

    Canvas(modifier = modifier.fillMaxSize()) {
        if (frameTick < 0) return@Canvas
        val padX = 20f * density
        val padY = 24f * density
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        particleSystem.ensurePixelGrid(padX, padY, usableW, usableH)

        val cutoffY = if (staticCutoffYPx < Float.MAX_VALUE * 0.5f) staticCutoffYPx else size.height * 0.68f
        cutoffHolder.activeNyCutoff = (((cutoffY - padY) / usableH) + (1f / particleSystem.rows)).coerceIn(0f, 1.05f)
        if (!artCenterYPx.isNaN()) {
            cutoffHolder.centerNy = ((artCenterYPx - padY) / usableH).coerceIn(0.2f, 0.7f)
        }

        val baseRadius = 1.25f * density
        val feather = 1f / (22f * density)
        val blend = particleSystem.liveBlend
        val rest = idleDotColor.copy(alpha = 0.165f * stageAlpha)

        for (i in 0 until particleSystem.count) {
            val center = Offset(particleSystem.pxAt(i), particleSystem.pyAt(i))
            val zone = ((cutoffY - center.y) * feather).coerceIn(0f, 1f) * blend
            if (zone <= 0.002f) {
                drawCircle(color = rest, radius = baseRadius, center = center)
                continue
            }
            val e = ParticleSystem.fastCrestPower(particleSystem.energy[i])
            val relief = particleSystem.grooveRelief[i]
            // Crests swell and glow; troughs shrink and dim.
            val radius = baseRadius + zone * density *
                if (relief >= 0f) e * 4.6f else e * 1.4f + relief * 0.8f
            val tint = lerp(accentColor, secondaryColor, particleSystem.beatMix[i])
            val color = lerp(idleDotColor, tint, (zone * (0.25f + e * 2f)).coerceIn(0f, 1f))
            val glow = if (relief >= 0f) e * 0.85f else e * 0.35f
            val alpha = ((0.165f + zone * glow) * particleSystem.topEdgeFadeLut[i] * stageAlpha).coerceIn(0f, 0.97f)
            drawCircle(color = color.copy(alpha = alpha), radius = radius.coerceAtLeast(0.5f * density), center = center)
        }
    }
}
