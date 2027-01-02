package com.example

import com.example.domain.LikeRef
import com.example.domain.planLikedSync
import org.junit.Assert.assertEquals
import org.junit.Test

class LikedSyncTest {
    private fun like(name: String) = LikeRef("id_$name", name)

    @Test
    fun newLikesCopyAcrossAndUnlikesFollow() {
        val synced = listOf(like("kept"), like("droppedHere"), like("droppedThere"))
        val local = listOf(like("kept"), like("droppedThere"), like("newHere"))
        val remote = listOf(like("kept"), like("droppedHere"), like("newThere"))
        val plan = planLikedSync(local, remote, synced)
        assertEquals(listOf(2), plan.addLocal)
        assertEquals(listOf(1), plan.removeLocal)
        assertEquals(listOf(2), plan.addRemote)
        assertEquals(listOf(1), plan.removeRemote)
    }

    @Test
    fun nothingLocalIsRemovedOnAPartialOrEmptyAnswer() {
        val songs = listOf(like("a"), like("b"))
        assertEquals(emptyList<Int>(), planLikedSync(songs, listOf(like("a")), songs, complete = false).removeLocal)
        assertEquals(emptyList<Int>(), planLikedSync(songs, emptyList(), songs).removeLocal)
    }
}
