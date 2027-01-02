package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.example.domain.BeatMap
import kotlin.math.abs
import kotlin.random.Random
import kotlin.math.sin
import kotlin.math.sqrt

private const val RIPPLE_MS = 1_800L
private const val PULSE_MS = 160L
private const val GOO_BLOBS = 6

/**
 * A quiet dot ocean. Slow swells all the time; each real drum hit sends one ripple off the cover's edge.
 * Everything is a function of song position, so seek and pause need no special handling.
 */
@Composable
fun NothingParticleMatrixBackdrop(
    isPlaying: Boolean,
    visible: Boolean,
    beatMap: BeatMap?,
    positionMs: Long,
    playbackSpeed: Float = 1f,
    accentColor: Color,
    artCenterYPx: Float = Float.NaN,
    staticCutoffYPx: Float = Float.MAX_VALUE,
    onFrameRendered: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    artHalfPx: Float = 0f,
    artCornerPx: Float = 0f,
    artPulse: MutableFloatState? = null,
    /** No audio to analyse (Spotify): slow blobs drift through the dots instead of beat ripples. */
    gooey: Boolean = false
) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "ocean")
    var songMs by remember { mutableLongStateOf(positionMs) }
    val position by rememberUpdatedState(positionMs)
    val speed by rememberUpdatedState(playbackSpeed)
    val onFrame by rememberUpdatedState(onFrameRendered)
    val map by rememberUpdatedState(beatMap)

    // Its own clock, so seeks and track changes never make the blobs jump; pause holds the shape.
    var gooSeconds by remember { mutableFloatStateOf(0f) }
    val phase = remember { FloatArray(GOO_BLOBS * 3) { Random.nextFloat() * 6.283f } }

    LaunchedEffect(isPlaying, visible, gooey) {
        if (!gooey || !isPlaying || !visible) return@LaunchedEffect
        var last = -1L
        var frames = 0
        while (true) {
            withFrameMillis { now ->
                if (last >= 0L) gooSeconds += (now - last).coerceAtMost(100L) / 1000f
                last = now
                if (++frames % 3 == 0) onFrame?.invoke()
            }
        }
    }

    LaunchedEffect(isPlaying, visible, gooey) {
        songMs = position
        artPulse?.floatValue = 0f
        if (gooey || !isPlaying || !visible) return@LaunchedEffect
        var anchorPosition = position
        var anchorFrame = -1L
        var frames = 0
        while (true) {
            withFrameMillis { now ->
                // The engine reports position ~20x a second; interpolate between reports.
                if (anchorFrame < 0L || position != anchorPosition) {
                    anchorPosition = position
                    anchorFrame = now
                }
                songMs = anchorPosition + ((now - anchorFrame).coerceAtMost(250L) * speed).toLong()
                // The cover kicks on the same hit the ripple leaves it.
                artPulse?.floatValue = map?.let { m ->
                    val last = m.firstBeatFrom(songMs + 1) - 1
                    val age = if (last >= 0) songMs - m.beatMs[last] else PULSE_MS
                    if (age < PULSE_MS) m.strength[last] * (1f - age / PULSE_MS.toFloat()) else 0f
                } ?: 0f
                if (++frames % 3 == 0) onFrame?.invoke()
            }
        }
    }

    if (alpha <= 0.005f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val now = songMs
        val gap = 22f * density
        val band = 30f * density
        val centreX = size.width / 2f
        val centreY = if (artCenterYPx.isNaN()) size.height * 0.4f else artCenterYPx
        val cutoff = if (staticCutoffYPx < Float.MAX_VALUE / 2f) staticCutoffYPx else size.height * 0.68f
        val first = beatMap?.firstBeatFrom(now - RIPPLE_MS) ?: 0
        val end = beatMap?.firstBeatFrom(now + 1) ?: 0
        val t = now / 1000f
        // The swell grows and settles with the music itself (~250 ms average).
        var loud = 0f
        for (k in 0 until 6) {
            val l = beatMap?.levelsAt((now - k * 50L).coerceAtLeast(0L)) ?: continue
            loud += (l[0] + l[1] + l[2]) / 18f
        }

        // x, y, radius squared per blob. Unrelated speeds, so the pattern never visibly repeats.
        val blobs = if (!gooey) null else FloatArray(GOO_BLOBS * 3).also { b ->
            val g = gooSeconds
            for (i in 0 until GOO_BLOBS) {
                val j = i * 3
                val sp = 0.055f + i * 0.011f
                // Two frequencies per axis: a drifting curve with no visible loop, never a
                // straight sweep, and each blob moves at its own speed.
                b[j] = size.width * (0.5f + 0.34f * sin(g * sp + phase[j]) + 0.12f * sin(g * sp * 1.7f + phase[j + 1]))
                b[j + 1] = cutoff * (0.5f + 0.34f * sin(g * sp * 0.8f + phase[j + 1]) + 0.12f * sin(g * sp * 1.3f + phase[j]))
                // Breathing radius: large, but only briefly — never parked at full size.
                val breath = 0.5f + 0.5f * sin(g * 0.12f + phase[j + 2])
                val r = (34f + 44f * breath * breath) * density
                b[j + 2] = r * r
            }
        }

        var y = gap / 2f
        while (y < size.height) {
            val fade = ((cutoff - y) / (60f * density)).coerceIn(0f, 1f)
            var x = gap / 2f
            while (x < size.width) {
                val swell = (sin(x / (70f * density) + t * 0.9f) +
                    sin(y / (95f * density) - t * 0.6f + x / (210f * density)) + 2f) / 4f
                var ripple = 0f
                if (beatMap != null && fade > 0f) {
                    // Signed distance from the cover's rounded outline (a circle when corner == half),
                    // so a ripple is born on its edge, on the beat.
                    val qx = abs(x - centreX) - (artHalfPx - artCornerPx)
                    val qy = abs(y - centreY) - (artHalfPx - artCornerPx)
                    val ox = maxOf(qx, 0f)
                    val oy = maxOf(qy, 0f)
                    val distance = sqrt(ox * ox + oy * oy) + minOf(maxOf(qx, qy), 0f) - artCornerPx
                    for (i in first until end) {
                        val age = (now - beatMap.beatMs[i]) / 1000f
                        val off = abs(distance - age * 300f * density)
                        if (off < band) {
                            val life = 1f - age * 1000f / RIPPLE_MS
                            ripple += beatMap.strength[i] * life * life * (1f - off / band)
                        }
                    }
                    ripple = ripple.coerceAtMost(1f)
                }
                if (blobs != null) {
                    // Metaball field: neighbouring blobs merge and stretch apart like liquid.
                    var field = 0f
                    for (j in blobs.indices step 3) {
                        val dx = x - blobs[j]
                        val dy = y - blobs[j + 1]
                        field += blobs[j + 2] / (dx * dx + dy * dy + 1f)
                    }
                    val edge = ((field - 0.75f) / 0.8f).coerceIn(0f, 1f)
                    // Every dot keeps a little light, so the whole field moves instead of only
                    // the blob cores; the rest blooms wide and soft.
                    val goo = maxOf(edge * edge * (3f - 2f * edge), 0.16f) * fade
                    drawCircle(
                        color = accentColor,
                        radius = (1.4f + goo * 4.4f) * density,
                        center = Offset(x, y),
                        alpha = alpha * (0.10f + goo * 0.55f)
                    )
                } else drawCircle(
                    color = accentColor,
                    radius = (1.4f + swell * (0.5f + loud * 1.1f) * fade + ripple * 2.4f * fade) * density,
                    center = Offset(x, y),
                    alpha = alpha * (0.11f + swell * (0.08f + loud * 0.18f) * fade + ripple * 0.5f * fade)
                )
                x += gap
            }
            y += gap
        }
    }
}
