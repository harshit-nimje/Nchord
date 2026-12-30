package com.example.domain

import com.example.data.model.LyricLine
import com.example.data.model.LyricWord
import java.io.ByteArrayOutputStream
import java.util.zip.Inflater

/** KuGou KRC: "krc1" + XOR-scrambled zlib text with a real start time for every word. */
object Krc {
    private val KEY = intArrayOf(64, 71, 97, 119, 94, 50, 116, 71, 81, 54, 49, 45, 206, 210, 110, 105)
    private val LINE = Regex("""^\[(\d+),(\d+)](.*)$""")
    private val WORD = Regex("""<(\d+),(\d+),\d+>([^<]*)""")

    fun decode(file: ByteArray): String {
        val body = ByteArray((file.size - 4).coerceAtLeast(0)) {
            (file[it + 4].toInt() xor KEY[it % KEY.size]).toByte()
        }
        val inflater = Inflater()
        inflater.setInput(body)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (!inflater.finished()) {
            val n = inflater.inflate(buffer)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) break
            out.write(buffer, 0, n)
        }
        inflater.end()
        return out.toString("UTF-8")
    }

    fun parse(text: String): List<LyricLine> = text.lineSequence().mapNotNull { raw ->
        val line = LINE.find(raw.trim()) ?: return@mapNotNull null
        val start = line.groupValues[1].toLong()
        // Pieces without a leading space are syllables of the same word.
        val words = ArrayList<LyricWord>()
        var joinNext = false
        for (m in WORD.findAll(line.groupValues[3])) {
            val piece = m.groupValues[3]
            val clean = piece.trim()
            if (clean.isNotEmpty()) {
                if (joinNext && !piece.startsWith(" ")) {
                    val last = words.removeAt(words.lastIndex)
                    words.add(last.copy(text = last.text + clean))
                } else {
                    words.add(LyricWord(clean, start + m.groupValues[1].toLong()))
                }
            }
            joinNext = clean.isNotEmpty() && !piece.endsWith(" ")
        }
        if (words.isEmpty()) return@mapNotNull null
        // Credit rows ("Lyrics by：…") are not sung.
        val joined = words.joinToString(" ") { it.text }
        if (start < 30_000 && (joined.contains('：') || joined.contains(" by:"))) {
            return@mapNotNull null
        }
        LyricLine(start, joined, true, words)
    }.toList()
}
