package com.example.domain

import com.example.data.model.LyricLine

/** Best guess at the hook: first run of repeated lines, else about a third of the way in. */
fun chorusStartMs(lines: List<LyricLine>, durationMs: Long): Long {
    val text = lines.map { l -> l.text.lowercase().filter { it.isLetterOrDigit() } }
    val times = text.filter { it.length > 3 }.groupingBy { it }.eachCount()
    fun repeats(i: Int) = (times[text.getOrNull(i)] ?: 0) >= 2
    val at = lines.indices.firstOrNull { repeats(it) && repeats(it + 1) && lines[it].timestampMs > durationMs * 0.15 }
        ?: lines.indices.firstOrNull { lines[it].timestampMs >= durationMs * 0.3 }
        ?: 0
    return ((lines.getOrNull(at)?.timestampMs ?: 0L) - 500L).coerceAtLeast(0L)
}
