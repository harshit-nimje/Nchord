package com.example.domain

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The pin-board view of a taste profile: artists as cards, strings where they are played together. */
data class TasteBoard(val nodes: List<Node>, val strings: List<Link>) {

    /** [x] and [y] are 0..1 across the board; [size] is 0..1 next to the favourite artist. */
    data class Node(val key: String, val name: String, val size: Float, val x: Float, val y: Float, val facts: List<String>)

    data class Link(val a: Int, val b: Int, val strength: Float)

    companion object {
        private val DAY_PARTS = listOf("late at night", "in the morning", "in the afternoon", "in the evening")

        fun from(profile: UserTasteProfile, limit: Int = 10): TasteBoard {
            val top = profile.artistWeights.entries.filter { it.value > 0f }
                .sortedByDescending { it.value }.take(limit)
            if (top.isEmpty()) return TasteBoard(emptyList(), emptyList())
            val keys = top.map { it.key }
            val best = top.first().value
            val strings = keys.indices.flatMap { a ->
                (a + 1 until keys.size).mapNotNull { b ->
                    profile.graph.strength(keys[a], keys[b]).takeIf { it > 0f }?.let { Link(a, b, it) }
                }
            }
            val spots = layout(keys.size, strings)
            val nodes = top.mapIndexed { i, (key, weight) ->
                Node(key, profile.nameOf(key), sqrt(weight / best), spots[i].first, spots[i].second, facts(profile, key))
            }
            return TasteBoard(nodes, strings)
        }

        private fun facts(profile: UserTasteProfile, key: String): List<String> = buildList {
            val e = profile.evidence[key]
            if (e != null) {
                if (e.plays > 0) add("${e.plays} full ${if (e.plays == 1) "play" else "plays"}")
                if (e.skips > 0) add("${e.skips} ${if (e.skips == 1) "skip" else "skips"}")
                if (e.likes > 0) add("${e.likes} liked")
                if (e.downloads > 0) add("${e.downloads} offline")
                val timed = e.hours.sum()
                val peak = e.hours.indices.maxByOrNull { e.hours[it] }
                if (peak != null && timed >= 3 && e.hours[peak] * 2 >= timed) add("mostly ${DAY_PARTS[peak]}")
            }
            if (key in profile.risingArtists) add("rising lately")
            val with = profile.graph.neighbours(key, 3).map(profile::nameOf)
            if (with.isNotEmpty()) add("goes with ${with.joinToString()}")
        }

        /** Start on a ring, then let strings pull and cards push apart. Same input, same board. */
        private fun layout(n: Int, strings: List<Link>): List<Pair<Float, Float>> {
            val x = FloatArray(n) { 0.5f + 0.36f * cos(it * 6.2832f / n) }
            val y = FloatArray(n) { 0.5f + 0.36f * sin(it * 6.2832f / n) }
            repeat(80) {
                val dx = FloatArray(n)
                val dy = FloatArray(n)
                for (a in 0 until n) for (b in a + 1 until n) {
                    val vx = x[a] - x[b]
                    val vy = y[a] - y[b]
                    val push = 0.0016f / (vx * vx + vy * vy + 0.002f)
                    dx[a] += vx * push; dy[a] += vy * push
                    dx[b] -= vx * push; dy[b] -= vy * push
                }
                strings.forEach { s ->
                    val vx = x[s.a] - x[s.b]
                    val vy = y[s.a] - y[s.b]
                    val pull = 0.06f * s.strength
                    dx[s.a] -= vx * pull; dy[s.a] -= vy * pull
                    dx[s.b] += vx * pull; dy[s.b] += vy * pull
                }
                for (i in 0 until n) {
                    x[i] = (x[i] + dx[i].coerceIn(-0.03f, 0.03f)).coerceIn(0.08f, 0.92f)
                    y[i] = (y[i] + dy[i].coerceIn(-0.03f, 0.03f)).coerceIn(0.08f, 0.92f)
                }
            }
            return List(n) { x[it] to y[it] }
        }
    }
}
