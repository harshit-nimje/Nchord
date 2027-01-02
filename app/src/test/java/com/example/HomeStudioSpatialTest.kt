package com.example

import com.example.audio.SpatialDsp
import com.example.domain.HomeShelves
import com.example.domain.Play
import com.example.domain.studioStats
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStudioSpatialTest {
    @Test
    fun spatialKeepsBassMonoWidensHighsAndNeverClips() {
        fun run(hz: Double, left: Float, right: Float): Pair<Float, Float> {
            val dsp = SpatialDsp(48_000)
            var side = 0f
            var peak = 0f
            for (n in 0 until 48_000) {
                val x = sin(2 * PI * hz * n / 48_000).toFloat()
                dsp.process(x * left, x * right, false)
                if (n > 24_000) {
                    side = maxOf(side, abs(dsp.outLeft - dsp.outRight) / 2)
                    peak = maxOf(peak, abs(dsp.outLeft), abs(dsp.outRight))
                }
            }
            return side to peak
        }
        assertTrue(run(50.0, 0.5f, -0.5f).first < 0.05f)
        assertTrue(run(2000.0, 0.3f, -0.3f).first > 0.3f)
        assertTrue(run(90.0, 1f, 1f).second <= 0.971f)
        // A centred (mono) source must still get some width.
        assertTrue(run(1000.0, 0.3f, 0.3f).first > 0.03f)
    }

    @Test
    fun studioStatsRespectsRangeAndNewArtists() {
        val day = 86_400_000L
        val plays = listOf(
            Play(day, 60_000, "a", "A", "Old"),
            Play(10 * day, 120_000, "a", "A", "Old"),
            Play(11 * day, 180_000, "b", "B", "New, Guest")
        )
        val s = studioStats(plays, 10 * day, Long.MAX_VALUE)
        assertEquals(2, s.plays)
        assertEquals(300_000L, s.ms)
        assertEquals(1, s.newArtists)
        assertEquals("New", s.artists.first().label)
        assertEquals(2, s.bestStreak)
    }

    @Test
    fun homeShelvesHaveUniqueIdsAtEveryHour() {
        for (hour in 0..23) for (month in 0..11) {
            val ids = HomeShelves.build(hour, 1 + hour % 7, month, listOf("X", "Y")).flatMap { it.playlists }.map { it.id }
            assertEquals(ids.size, ids.toSet().size)
        }
    }
}
