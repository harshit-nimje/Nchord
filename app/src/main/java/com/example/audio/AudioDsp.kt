package com.example.audio

import androidx.media3.common.util.UnstableApi

/**
 * The one equaliser every NChord player shares.
 *
 * Media3 calls [equalizer] on the audio thread; [applyEq] swaps the tuning in from
 * the UI thread and the processor glides to it instead of cutting the curve out.
 */
@UnstableApi
object AudioDsp {
    val equalizer = EqualizerProcessor()

    @Volatile private var enabled: Boolean = false
    @Volatile private var bands: List<Float> = List(EqLayout.MANUAL_COUNT) { 0f }
    @Volatile private var balance: Float = 0f

    /** [bandsDb] is one gain per band, in [EqLayout.MANUAL_BANDS_HZ] order. */
    fun applyEq(enabled: Boolean, bandsDb: List<Float>, balance: Float = 0f) {
        this.enabled = enabled
        this.bands = bandsDb
        this.balance = balance
        equalizer.setTuning(enabled, manualCurve(bandsDb), balance)
    }

    val eqEnabled: Boolean get() = enabled
    val eqBands: List<Float> get() = bands
    val eqBalance: Float get() = balance
}
