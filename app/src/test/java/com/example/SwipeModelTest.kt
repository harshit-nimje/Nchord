package com.example

import com.example.data.model.TrackItem
import com.example.domain.SwipeModel
import com.example.domain.UserTasteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeModelTest {
    @Test fun learnsBothWays() {
        val m = SwipeModel()
        val a = TrackItem("1", "t", "A", "", "", null, 200_000L)
        val b = a.copy(id = "2", artist = "B")
        repeat(3) { m.learn(a, true, 1f, 12, 0L); m.learn(b, false, 1f, 12, 0L) }
        assertTrue(m.probability(a, 12) > 0.5f && m.probability(b, 12) < m.probability(a, 12))
    }

    @Test fun matchUsesLibraryAndSwipes() {
        val m = SwipeModel()
        val a = TrackItem("1", "t", "Coldplay", "", "", null, 200_000L)
        val none = UserTasteProfile()
        val loved = UserTasteProfile(artistWeights = mapOf("coldplay" to 8f))
        assertEquals(SwipeModel.Match(50, false), m.match(a, 12, none))
        assertTrue(m.match(a, 12, loved).percent > 70)
        repeat(50) { m.learn(a, true, 1f, 12, 0L) }
        assertTrue(m.match(a, 12, loved).percent <= 99)
    }
}

class ListenWeightTest {
    @Test fun shortPlaysCountAgainst() {
        val f = com.example.domain.TasteAndSearchRankingEngine::listenWeight
        assertTrue(f(5_000L, 200_000L) < 0f)
        assertTrue(f(100_000L, 200_000L) == 0.5f)
        assertTrue(f(190_000L, 200_000L) == 1f && f(-1L, 200_000L) == 1f)
    }
}
