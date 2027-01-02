package com.example

import com.example.data.local.ScrobbleEntity
import com.example.data.model.TrackItem
import com.example.domain.SwipeModel
import com.example.domain.TasteAndSearchRankingEngine
import com.example.domain.TasteBoard
import com.example.domain.TasteGraph
import com.example.domain.UserTasteProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TasteEngineTest {
    private val now = 1_800_000_000_000L

    private fun play(artist: String, minutesAgo: Long, heard: Long = 200_000L) = ScrobbleEntity(
        trackId = "$artist$minutesAgo", title = "t", artist = artist, album = "", artworkUrl = "",
        audioStreamUrl = "", durationMs = 200_000L, sourceTypeName = "YTM_ADFREE",
        playedAt = now - minutesAgo * 60_000L, listenedMs = heard
    )

    private fun profile(plays: List<ScrobbleEntity>) =
        TasteAndSearchRankingEngine.buildTasteProfile(emptyList(), plays, nowMs = now)

    @Test
    fun artistsPlayedInOneSittingAreStrungTogether() {
        val g = TasteGraph.build(
            TasteGraph.sessions(listOf("a" to 0L, "b" to 60_000L, "c" to 10 * TasteGraph.SESSION_GAP_MS))
        )
        assertTrue(g.strength("a", "b") > 0f)
        assertEquals(0f, g.strength("a", "c"), 0f)
    }

    @Test
    fun skippingAnArtistLowersThemBelowOneYouFinish() {
        val p = profile((1L..4L).map { play("Kept", it * 100) } + (1L..4L).map { play("Skipped", it * 100 + 50, 5_000L) })
        assertTrue(p.artistWeights.getValue("kept") > 0f)
        assertTrue(p.artistWeights.getValue("skipped") < 0f)
        assertEquals(4, p.evidence.getValue("skipped").skips)
    }

    @Test
    fun aPlayedArtistOutranksAStrangerAndJoinsTheBoard() {
        val p = profile((1L..5L).flatMap { listOf(play("Core", it * 300), play("Friend", it * 300 - 5)) })
        fun track(artist: String) = TrackItem("x$artist", "new", artist, "", "", null, 200_000L)
        assertTrue(
            TasteAndSearchRankingEngine.scoreTrackForTaste(track("Friend"), p) >
                TasteAndSearchRankingEngine.scoreTrackForTaste(track("Stranger"), p)
        )
        val board = TasteBoard.from(p)
        assertEquals(2, board.nodes.size)
        assertEquals(1, board.strings.size)
        assertTrue(board.nodes.all { it.x in 0f..1f && it.y in 0f..1f })
    }

    /** A made-up listener who likes three artists of ten: the model has to work that out from swipes. */
    @Test
    fun swipingTeachesTheModelAndSamplingFollows() {
        val model = SwipeModel()
        val tracks = (0 until 10).map { TrackItem("$it", "t", "artist$it", "", "", null, 200_000L) }
        val random = java.util.Random(7)
        repeat(200) {
            val t = tracks[random.nextInt(10)]
            model.learn(t, t.id.toInt() < 3, 1f, 12, 0L)
        }
        val none = UserTasteProfile()
        val picks = (0 until 100).map { tracks.maxBy { t -> model.sample(t, 12, none, random) }.id.toInt() }
        assertTrue(picks.count { it < 3 } > 80)
        assertTrue(model.artistWeights().getValue("artist0") > 0f)
    }
}
