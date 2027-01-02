package com.example.domain

import kotlin.math.sqrt

/**
 * Which artists this listener plays together. Built only from their own sessions and playlists:
 * two artists are linked by the cosine of their co-occurrence, shrunk while the evidence is thin.
 */
data class TasteGraph(val links: Map<String, Map<String, Float>> = emptyMap()) {

    fun strength(a: String, b: String): Float = links[a]?.get(b) ?: 0f

    /** Closest first. */
    fun neighbours(a: String, limit: Int = 4): List<String> =
        links[a].orEmpty().entries.sortedByDescending { it.value }.take(limit).map { it.key }

    companion object {
        /** A pause longer than this starts a new listening session. */
        const val SESSION_GAP_MS = 30 * 60_000L
        private const val MAX_GROUP = 25
        private const val MAX_LINKS = 12

        /** [plays] are (artist, time) pairs in any order; one session becomes one group. */
        fun sessions(plays: List<Pair<String, Long>>): List<Set<String>> {
            val out = ArrayList<Set<String>>()
            var group = LinkedHashSet<String>()
            var last = Long.MIN_VALUE
            plays.sortedBy { it.second }.forEach { (artist, at) ->
                if (last != Long.MIN_VALUE && at - last > SESSION_GAP_MS) {
                    out.add(group)
                    group = LinkedHashSet()
                }
                group.add(artist)
                last = at
            }
            out.add(group)
            return out.filter { it.size > 1 }
        }

        fun build(groups: List<Set<String>>): TasteGraph {
            val seen = HashMap<String, Int>()
            val together = HashMap<String, HashMap<String, Int>>()
            groups.forEach { full ->
                // A huge playlist says little about any one pair.
                val group = full.take(MAX_GROUP)
                group.forEach { a -> seen[a] = (seen[a] ?: 0) + 1 }
                group.forEach { a ->
                    group.forEach { b ->
                        if (a != b) together.getOrPut(a) { HashMap() }.merge(b, 1, Int::plus)
                    }
                }
            }
            return TasteGraph(together.mapValues { (a, others) ->
                others.map { (b, n) ->
                    val cosine = n / sqrt(seen.getValue(a).toFloat() * seen.getValue(b))
                    b to cosine * n / (n + 1f)
                }.sortedByDescending { it.second }.take(MAX_LINKS).toMap()
            })
        }
    }
}
