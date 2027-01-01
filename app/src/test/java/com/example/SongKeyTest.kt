package com.example

import com.example.domain.songKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SongKeyTest {
    @Test fun mergesSourcesButKeepsRemixes() {
        assertEquals(songKey("Stay (feat. X)", "A, B"), songKey("stay", "A"))
        assertNotEquals(songKey("Stay (Remix)", "A"), songKey("Stay", "A"))
    }
}
