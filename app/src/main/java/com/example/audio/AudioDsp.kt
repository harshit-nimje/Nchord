package com.example.audio

import androidx.media3.common.util.UnstableApi
import kotlin.math.pow

/**
 * The one DSP chain every NChord player shares: equaliser, spatial widening and loudness
 * normalisation, in that order. Media3 calls the processors on the audio thread; the
 * settings below are swapped in from the UI thread and the stages glide to them.
 */
@UnstableApi
object AudioDsp {
    val equalizer = EqualizerProcessor()
    val spatial = SpatialAudioProcessor()
    val loudness = LoudnessAudioProcessor()

    @Volatile private var eqEnabled: Boolean = false
    @Volatile private var bands: List<Float> = List(EqLayout.MANUAL_COUNT) { 0f }
    @Volatile private var balance: Float = 0f
    @Volatile private var spatialEnabled: Boolean = false
    @Volatile private var loudnessEnabled: Boolean = false

    init {
        loudness.loudness.gainFor = { id -> if (loudnessEnabled) LoudnessMeter.gainFor(id) else 1f }
    }

    /** [bandsDb] is one gain per band, in [EqLayout.MANUAL_BANDS_HZ] order. */
    fun applyEq(enabled: Boolean, bandsDb: List<Float>, balance: Float = 0f) {
        eqEnabled = enabled
        bands = bandsDb
        this.balance = balance
        equalizer.setTuning(enabled, manualCurve(bandsDb), balance)
    }

    fun applySpatial(enabled: Boolean) {
        spatialEnabled = enabled
        spatial.enabled = enabled
    }

    fun applyLoudness(enabled: Boolean) {
        loudnessEnabled = enabled
        loudness.loudness.track(if (enabled) currentTrackId else null, null)
    }

    /** The media id the loudness stage levels; set by the player when a track starts. */
    @Volatile var currentTrackId: String? = null
        set(value) {
            field = value
            loudness.loudness.track(if (loudnessEnabled) value else null, null)
        }

    val eqEnabledNow: Boolean get() = eqEnabled
    val spatialEnabledNow: Boolean get() = spatialEnabled
    val loudnessEnabledNow: Boolean get() = loudnessEnabled

    /** The 0-100 fidelity score for the path the phone is actually on. */
    fun fidelity(routeKind: AudioRouting.Kind): AudioFidelity.Assessment =
        AudioFidelity.assess(
            AudioFidelity.Inputs(
                routeKind = routeKind,
                // NChord's sink does not probe the encoding trip yet; assume it carries the
                // decoder's samples until there is something that can say otherwise.
                outputExact = true,
                equalizerActive = eqEnabled,
                spatialActive = spatialEnabled,
                loudnessActive = loudnessEnabled,
            )
        )
}

/**
 * RMS loudness measured while a track is analysed (see TrackAnalyzer), turned into the
 * linear gain the loudness stage applies to bring the track to the target level.
 */
object LoudnessMeter {
    private const val TARGET_RMS_DB = -18f
    private val measured = java.util.concurrent.ConcurrentHashMap<String, Float>()

    fun put(trackId: String, rmsDb: Float) {
        measured[trackId] = rmsDb
    }

    /** 1.0 until the track has been measured, so an unanalysed track plays untouched. */
    fun gainFor(trackId: String): Float {
        val db = measured[trackId] ?: return 1f
        val delta = (TARGET_RMS_DB - db).coerceIn(-12f, 12f)
        return 10f.pow(delta / 20f)
    }
}
