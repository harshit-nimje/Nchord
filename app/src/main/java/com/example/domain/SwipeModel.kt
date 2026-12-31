package com.example.domain

import com.example.data.model.TrackItem
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/** Online logistic model: long-term weights plus a fast, fading "phase" layer. */
class SwipeModel {
    val long = HashMap<String, Float>()
    val phase = HashMap<String, Float>()
    val count = HashMap<String, Int>()
    val seen = LinkedHashSet<String>()
    var updatedAt = 0L
    /** Genre and era per card id, for this session. */
    val traits = HashMap<String, List<String>>()
    var onChange: () -> Unit = {}

    private fun keys(t: TrackItem, hour: Int): List<String> {
        val a = t.artist.substringBefore(",").trim().lowercase()
        return listOf("a:$a", "h${hour / 6}:$a", "d:${t.durationMs / 60_000}") + traits[t.id].orEmpty()
    }

    @Synchronized
    fun probability(t: TrackItem, hour: Int): Float {
        val z = keys(t, hour).sumOf { ((long[it] ?: 0f) + (phase[it] ?: 0f)).toDouble() }
        return (1.0 / (1.0 + exp(-z))).toFloat()
    }

    /** UCB-style: unsure artists get tested; bonus shrinks as evidence grows. */
    fun deckScore(t: TrackItem, hour: Int): Float =
        probability(t, hour) + 0.35f / sqrt(1f + (count[keys(t, hour)[0]] ?: 0))

    @Synchronized
    fun learn(t: TrackItem, liked: Boolean, weight: Float, hour: Int, now: Long = System.currentTimeMillis()) {
        // Phase half-life: 5 days.
        val fade = 0.5f.pow((now - updatedAt).coerceAtLeast(0L) / 432_000_000f)
        phase.keys.toList().forEach { phase[it] = phase.getValue(it) * fade }
        updatedAt = now
        val err = ((if (liked) 1f else 0f) - probability(t, hour)) * weight
        keys(t, hour).forEach {
            long[it] = (long[it] ?: 0f) + 0.15f * err
            phase[it] = (phase[it] ?: 0f) + 0.35f * err
            count[it] = (count[it] ?: 0) + 1
        }
        onChange()
    }

    @Synchronized
    fun markSeen(id: String) {
        seen.add(id)
        while (seen.size > 1500) seen.remove(seen.first())
        onChange()
    }

    @Synchronized
    fun tally(liked: Boolean?) {
        val k = "#" + liked
        count[k] = (count[k] ?: 0) + 1
    }

    class Stats(val likes: Int, val mids: Int, val hates: Int, val allTime: List<Pair<String, Float>>, val phaseNow: List<Pair<String, Float>>, val peakHours: String)

    @Synchronized
    fun stats(): Stats {
        fun top(m: Map<String, Float>) = m.filter { it.key.startsWith("a:") && it.value > 0f }
            .entries.sortedByDescending { it.value }.take(5).map { it.key.drop(2) to it.value }
        // Hour block with most positive weight.
        val block = long.entries.filter { it.key.startsWith("h") && it.value > 0f }
            .groupBy({ it.key.substringBefore(":").drop(1).toInt() }, { it.value })
            .maxByOrNull { it.value.sum() }?.key
        return Stats(
            count["#true"] ?: 0, count["#null"] ?: 0, count["#false"] ?: 0, top(long), top(phase),
            block?.let { "${it * 6}:00 – ${it * 6 + 6}:00" } ?: "—"
        )
    }

    /** Returns a function that puts the model back as it is now. */
    @Synchronized
    fun checkpoint(): () -> Unit {
        val l = HashMap(long); val p = HashMap(phase); val c = HashMap(count); val s = LinkedHashSet(seen); val at = updatedAt
        return {
            synchronized(this) {
                long.clear(); long.putAll(l); phase.clear(); phase.putAll(p)
                count.clear(); count.putAll(c); seen.clear(); seen.addAll(s); updatedAt = at
                onChange()
            }
        }
    }

    companion object { val shared = SwipeModel() }
}
