package com.example

import com.example.data.model.LyricLine
import com.example.domain.chorusStartMs
import org.junit.Assert.assertEquals
import org.junit.Test

class ChorusTest {
    @Test fun findsRepeatedBlock() {
        val words = listOf("intro line", "verse one", "sing it loud", "all night long", "verse two", "sing it loud", "all night long")
        val lines = words.mapIndexed { i, w -> LyricLine(i * 10_000L, w) }
        assertEquals(19_500L, chorusStartMs(lines, 70_000L))
    }
}
