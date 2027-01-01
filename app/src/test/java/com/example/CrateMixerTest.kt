package com.example

import com.example.data.model.AudioSourceType
import com.example.data.model.TrackItem
import com.example.domain.CrateMixer
import com.example.domain.SwipeModel
import com.example.domain.UserTasteProfile
import com.example.domain.spotifyProfileError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrateMixerTest {
    private fun track(id: String, artist: String, art: String = id) = TrackItem(
        id = id, title = "Song $id", artist = artist, album = "", artworkUrl = art,
        audioStreamUrl = null, durationMs = 200_000L, sourceType = AudioSourceType.YTM_ADFREE
    )

    @Test fun blendsCapsArtistsAndPicksAnUnusedCover() {
        val themed = listOf(track("1", "A", "used"), track("2", "A", "used"), track("3", "A", "used"), track("4", "B"))
        val out = CrateMixer.mix(themed, listOf(track("5", "Mine")), SwipeModel(), UserTasteProfile(), 12, setOf("used"))
        assertEquals(2, out.count { it.artist == "A" })
        assertTrue(out.any { it.artist == "Mine" })
        assertTrue(out.first().artworkUrl != "used")
    }

    @Test fun calmCratesStayOnTheme() = assertTrue(CrateMixer.artistsFor("Sleep Ambient", listOf("X")).isEmpty())

    @Test fun spotifyReasonsAreActionable() {
        assertTrue("User Management" in spotifyProfileError(403, "User not registered in the Developer Dashboard"))
        assertTrue("Premium" in spotifyProfileError(403, """{"error":{"message":"Active premium subscription required"}}"""))
    }
}
