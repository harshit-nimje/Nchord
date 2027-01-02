package com.example

import com.example.domain.PlayQueue
import org.junit.Assert.assertEquals
import org.junit.Test

class PlayQueueTest {
    private fun queue(vararg t: String, index: Int = 0, queued: Int = 0) =
        PlayQueue(t.toList(), index, queued) { it }

    private fun PlayQueue<String>.next() = jumpTo(tracks, index + 1)

    @Test
    fun queuedSongsPlayFirstInOrderThenPlaylistContinues() {
        var q = queue("a", "b", "c").addToQueue("x").addToQueue("y")
        assertEquals(listOf("a", "x", "y", "b", "c"), q.tracks)
        q = q.next()
        assertEquals(1, q.queued)
        q = q.addToQueue("z")
        assertEquals(listOf("a", "x", "y", "z", "b", "c"), q.tracks)
        q = q.next().next().next()
        assertEquals("b", q.tracks[q.index])
        assertEquals(0, q.queued)
    }

    @Test
    fun playNextGoesAheadOfQueue() {
        val q = queue("a", "b").addToQueue("x").playNext("y")
        assertEquals(listOf("a", "y", "x", "b"), q.tracks)
    }

    @Test
    fun queueSurvivesJumpingInPlaylistAndStartingAnother() {
        val q = queue("a", "b", "c").addToQueue("x")
        val jumped = q.jumpTo(q.tracks, 3)
        assertEquals(listOf("a", "b", "c", "x"), jumped.tracks)
        assertEquals("c", jumped.tracks[jumped.index])
        val other = q.jumpTo(listOf("p", "q"), 0)
        assertEquals(listOf("p", "x", "q"), other.tracks)
        assertEquals(1, other.queued)
    }

    @Test
    fun tappingBehindCurrentKeepsQueueNext() {
        val q = queue("a", "b", "c", index = 2).addToQueue("x")
        val back = q.jumpTo(q.tracks, 0)
        assertEquals(listOf("a", "x", "b", "c"), back.tracks)
        assertEquals(1, back.queued)
    }

    @Test
    fun appendingToThePlaylistDoesNotDuplicateTheQueue() {
        val q = queue("a").addToQueue("x")
        val grown = q.jumpTo(q.tracks + "n", 1)
        assertEquals(listOf("a", "x", "n"), grown.tracks)
        assertEquals(0, grown.queued)
    }

    @Test
    fun goingBackThenForwardReturnsToWhereYouWere() {
        // Heard "a", then jumped to "d": back is "a", not "c".
        var q = queue("a", "b", "c", "d", index = 3).backTo("a")
        assertEquals(listOf("b", "c", "a", "d"), q.tracks)
        assertEquals("a", q.tracks[q.index])
        q = q.next()
        assertEquals("d", q.tracks[q.index])
        assertEquals(0, q.queued)
    }

    @Test
    fun goingBackToASongFromAnotherPlaylist() {
        val q = queue("p", "q").addToQueue("x").backTo("a")
        assertEquals(listOf("a", "p", "x", "q"), q.tracks)
        assertEquals(2, q.queued)
    }

    @Test
    fun aWholeListPlaysNextOrJoinsTheEndOfTheQueue() {
        val q = queue("a", "b").addToQueue("x")
        assertEquals(listOf("a", "p", "q", "x", "b"), q.playNextAll(listOf("p", "q")).tracks)
        val queued = q.addAllToQueue(listOf("p", "q"))
        assertEquals(listOf("a", "x", "p", "q", "b"), queued.tracks)
        assertEquals(3, queued.queued)
    }
}
