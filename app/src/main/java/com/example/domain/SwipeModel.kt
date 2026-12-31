package com.example.domain

import com.example.data.model.TrackItem
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.pow
import kotlin.math.sqrt

/** Online logistic model: long-term weights plus a fast, fading "phase" layer. */
class SwipeModel {
    val long = HashMap<String, Float>()
    val phase = HashMap<String, Float>()
    val count = HashMap<String, Int>()
    val seen = LinkedHashSet<String>()
    var updatedAt = 0L
    /** How well recent swipes matched what the model predicted, 0..1. */
    var confidence = 0.5f
    /** Genre and era per card id, for this session. */
    val traits = HashMap<String, List<String>>()
    var onChange: () -> Unit = {}

    private fun keys(t: TrackItem, hour: Int): List<String> {
        val a = t.artist.substringBefore(",").trim().lowercase()
        return listOf("a:$a", "h${hour / 6}:$a", "d:${t.durationMs / 60_000}") + traits[t.id].orEmpty()
    }

    private fun logit(t: TrackItem, hour: Int): Double =
        keys(t, hour).sumOf { ((long[it] ?: 0f) + (phase[it] ?: 0f)).toDouble() }

    private fun sigmoid(z: Double) = (1.0 / (1.0 + exp(-z))).toFloat()

    @Synchronized
    fun probability(t: TrackItem, hour: Int): Float = sigmoid(logit(t, hour))

    /** [known] is false when nothing has been heard or swiped from this artist yet. */
    data class Match(val percent: Int, val known: Boolean)

    /** Swipe learning plus what the library says about the artist. Never claims 0 or 100. */
    @Synchronized
    fun match(t: TrackItem, hour: Int, profile: UserTasteProfile): Match {
        val artist = t.artist.split(",", "&", " feat.", " ft.").first().trim()
        val w = profile.artistWeights[TasteAndSearchRankingEngine.normalizeText(artist)] ?: 0f
        val library = if (w > 0f) (0.6 * ln(1.0 + w)).coerceAtMost(2.4) else (0.5 * w).coerceAtLeast(-1.5)
        val percent = (sigmoid(logit(t, hour) + library) * 100).roundToInt().coerceIn(1, 99)
        return Match(percent, w != 0f || (count[keys(t, hour)[0]] ?: 0) > 0)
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

    /** Call before [learn]: a right call raises confidence, a wrong one lowers it. liked = null is mid. */
    @Synchronized
    fun judge(t: TrackItem, liked: Boolean?, hour: Int) {
        val p = probability(t, hour)
        val lean = when (liked) {
            true -> p - 0.5f
            false -> 0.5f - p
            null -> 0.1f - kotlin.math.abs(p - 0.5f)
        }
        // A coin-flip guess counts as slightly unsure.
        val score = (0.45f + 3f * lean).coerceIn(0f, 1f)
        confidence += 0.15f * (score - confidence)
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
        val l = HashMap(long); val p = HashMap(phase); val c = HashMap(count); val s = LinkedHashSet(seen); val at = updatedAt; val conf = confidence
        return {
            synchronized(this) {
                long.clear(); long.putAll(l); phase.clear(); phase.putAll(p)
                count.clear(); count.putAll(c); seen.clear(); seen.addAll(s); updatedAt = at; confidence = conf
                onChange()
            }
        }
    }

    companion object { val shared = SwipeModel() }
}
