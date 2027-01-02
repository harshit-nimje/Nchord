package com.example.domain

import com.example.data.model.TrackItem
import kotlinx.coroutines.flow.MutableStateFlow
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
    /** Bumps whenever something is learned, so the rest of the app can re-read the taste. */
    val revision = MutableStateFlow(0)

    /** Long-term plus current liking per artist, for artists with enough evidence to mean something. */
    @Synchronized
    fun artistWeights(): Map<String, Float> = (long.keys + phase.keys)
        .filter { it.startsWith("a:") && (count[it] ?: 0) >= 2 }
        .associate { it.removePrefix("a:") to (long[it] ?: 0f) + (phase[it] ?: 0f) }
        .filterValues { kotlin.math.abs(it) >= 0.05f }

    private fun keys(t: TrackItem, hour: Int): List<String> {
        val a = t.artist.substringBefore(",").trim().lowercase()
        val tr = traits[t.id].orEmpty()
        val combo = if (tr.size > 1) listOf("x:" + tr.joinToString("|")) else emptyList()
        return listOf("a:$a", "h${hour / 6}:$a", "d:${t.durationMs / 60_000}") + tr + combo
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
        val w = (profile.libraryWeights ?: profile.artistWeights)[TasteAndSearchRankingEngine.normalizeText(artist)] ?: 0f
        val library = if (w > 0f) (0.6 * ln(1.0 + w)).coerceAtMost(2.4) else (0.5 * w).coerceAtLeast(-1.5)
        val percent = (sigmoid(logit(t, hour) + library) * 100).roundToInt().coerceIn(1, 99)
        return Match(percent, w != 0f || (count[keys(t, hour)[0]] ?: 0) > 0)
    }

    /** Swipes plus library taste; unsure artists and genres get tested, less as evidence grows. */
    @Synchronized
    fun deckScore(t: TrackItem, hour: Int, profile: UserTasteProfile = UserTasteProfile()): Float {
        val genre = traits[t.id]?.firstOrNull()
        return match(t, hour, profile).percent / 100f +
            0.25f / sqrt(1f + (count[keys(t, hour)[0]] ?: 0)) +
            0.10f / sqrt(1f + (genre?.let { count[it] } ?: 0))
    }

    /**
     * Thompson sampling: draw a plausible liking from what is still uncertain about the artist and
     * genre. Well-known ones barely move; new ones sometimes come out on top and get tried.
     */
    @Synchronized
    fun sample(t: TrackItem, hour: Int, profile: UserTasteProfile, random: java.util.Random): Float {
        val p = match(t, hour, profile).percent / 100.0
        val genre = traits[t.id]?.firstOrNull()
        val variance = 1.0 / (1 + (count[keys(t, hour)[0]] ?: 0)) + 0.25 / (1 + (genre?.let { count[it] } ?: 0))
        return sigmoid(ln(p / (1 - p)) + random.nextGaussian() * 0.8 * sqrt(variance))
    }

    @Synchronized
    fun learn(t: TrackItem, liked: Boolean, weight: Float, hour: Int, now: Long = System.currentTimeMillis()) {
        // Phase half-life: 5 days.
        val fade = 0.5f.pow((now - updatedAt).coerceAtLeast(0L) / 432_000_000f)
        phase.keys.toList().forEach { phase[it] = phase.getValue(it) * fade }
        updatedAt = now
        val err = ((if (liked) 1f else 0f) - probability(t, hour)) * weight
        keys(t, hour).forEach {
            // New keys learn fast, well-known ones stay steady.
            val rate = (1f / sqrt(1f + 0.25f * (count[it] ?: 0))).coerceAtLeast(0.35f)
            long[it] = (long[it] ?: 0f) + 0.18f * rate * err
            phase[it] = (phase[it] ?: 0f) + 0.40f * rate * err
            count[it] = (count[it] ?: 0) + 1
        }
        revision.value++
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

    class Stats(
        val likes: Int, val mids: Int, val hates: Int,
        val allTime: List<Pair<String, Float>>, val phaseNow: List<Pair<String, Float>>,
        val genres: List<Pair<String, Float>>, val decades: List<Pair<String, Float>>,
        val avoided: List<String>,
        /** Liking per 6-hour block, midnight first. */
        val dayParts: List<Float>,
        /** The song length, in whole minutes, that gets liked most. */
        val bestMinutes: Int?,
        val confidence: Float, val heard: Int
    )

    @Synchronized
    fun stats(): Stats {
        fun top(m: Map<String, Float>, prefix: String) = m.filter { it.key.startsWith(prefix) && it.value > 0f }
            .entries.sortedByDescending { it.value }.take(5).map { it.key.removePrefix(prefix) to it.value }
        val dayParts = List(4) { block ->
            long.entries.filter { it.key.startsWith("h$block:") && it.value > 0f }.fold(0f) { sum, e -> sum + e.value }
        }
        return Stats(
            likes = count["#true"] ?: 0, mids = count["#null"] ?: 0, hates = count["#false"] ?: 0,
            allTime = top(long, "a:"), phaseNow = top(phase, "a:"),
            genres = top(long, "g:").filter { it.first.isNotBlank() },
            // Era keys are the first three digits of the release year.
            decades = top(long, "e:").filter { it.first.length == 3 }.map { "${it.first}0s" to it.second },
            avoided = long.filter { it.key.startsWith("a:") && it.value < 0f }
                .entries.sortedBy { it.value }.take(5).map { it.key.removePrefix("a:") },
            dayParts = dayParts,
            bestMinutes = top(long, "d:").firstOrNull()?.first?.toIntOrNull(),
            confidence = confidence, heard = seen.size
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
                revision.value++
                onChange()
            }
        }
    }

    companion object { val shared = SwipeModel() }
}
