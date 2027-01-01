package com.example.domain

import java.util.Calendar

internal data class Play(
    val at: Long,
    val ms: Long,
    val trackId: String,
    val title: String,
    val artist: String
)

internal data class Ranked(val key: String, val label: String, val plays: Int, val ms: Long)

internal data class StudioStats(
    val plays: Int,
    val ms: Long,
    val first: Long?,
    val last: Long?,
    val artists: List<Ranked>,
    val tracks: List<Ranked>,
    val artistCount: Int,
    val activeDays: Int,
    val bestStreak: Int,
    val biggestDay: Pair<Long, Long>?,
    val favouriteWeekday: Int?,
    val hours: List<Int>,
    val newArtists: Int,
    val longestSittingMs: Long
)

/** Midnight of the day holding [at], in the phone's time zone. */
internal fun dayStart(at: Long): Long = Calendar.getInstance().run {
    timeInMillis = at
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    timeInMillis
}

internal fun monthStart(at: Long): Long = Calendar.getInstance().run {
    timeInMillis = dayStart(at)
    set(Calendar.DAY_OF_MONTH, 1)
    timeInMillis
}

private fun primary(artist: String) = artist.substringBefore(",").trim().ifBlank { "Unknown" }

/** Stats for plays in [from, until). [all] is the whole history, used to spot first-time artists. */
internal fun studioStats(all: List<Play>, from: Long, until: Long): StudioStats {
    val plays = all.filter { it.at >= from && it.at < until }.sortedBy { it.at }
    val cal = Calendar.getInstance()
    val days = plays.groupBy { dayStart(it.at) }
    val weekdayMs = HashMap<Int, Long>()
    val hours = IntArray(24)
    plays.forEach {
        cal.timeInMillis = it.at
        hours[cal.get(Calendar.HOUR_OF_DAY)]++
        val d = cal.get(Calendar.DAY_OF_WEEK)
        weekdayMs[d] = (weekdayMs[d] ?: 0L) + it.ms
    }
    var streak = 0
    var best = 0
    var previous: Long? = null
    days.keys.sorted().forEach { day ->
        // 36 h of slack so a daylight-saving day still counts as the next one.
        streak = if (previous != null && day - previous!! < 36 * 3_600_000L) streak + 1 else 1
        best = maxOf(best, streak)
        previous = day
    }
    // A sitting is a run of songs with less than 10 minutes of quiet between them.
    var sitting = 0L
    var longest = 0L
    var end = Long.MIN_VALUE
    plays.forEach {
        sitting = if (end != Long.MIN_VALUE && it.at - end < 600_000L) sitting + it.ms else it.ms
        longest = maxOf(longest, sitting)
        end = it.at + it.ms
    }
    fun rank(key: (Play) -> String, label: (Play) -> String) = plays.groupBy(key)
        .map { (k, v) -> Ranked(k, label(v.first()), v.size, v.sumOf { it.ms }) }
        .sortedWith(compareByDescending<Ranked> { it.ms }.thenByDescending { it.plays })
    val artists = rank({ primary(it.artist) }, { primary(it.artist) })
    val heardBefore = all.asSequence().filter { it.at < from }.map { primary(it.artist) }.toHashSet()
    return StudioStats(
        plays = plays.size,
        ms = plays.sumOf { it.ms },
        first = plays.firstOrNull()?.at,
        last = plays.lastOrNull()?.at,
        artists = artists.take(5),
        tracks = rank({ it.trackId }, { "${it.title} · ${primary(it.artist)}" }).take(5),
        artistCount = artists.size,
        activeDays = days.size,
        bestStreak = best,
        biggestDay = days.map { (d, v) -> d to v.sumOf { it.ms } }.maxByOrNull { it.second },
        favouriteWeekday = weekdayMs.maxByOrNull { it.value }?.key,
        hours = hours.toList(),
        newArtists = artists.count { it.key !in heardBefore },
        longestSittingMs = longest
    )
}

internal fun spoken(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
}
