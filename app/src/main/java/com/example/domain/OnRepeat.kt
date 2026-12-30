package com.example.domain

/** Track ids ordered by play count (ties: most recent first). [plays] must be newest first. */
internal fun <T> rankByPlayCount(plays: List<T>, id: (T) -> String, limit: Int = 30): List<T> =
    plays.groupBy(id).values
        .sortedByDescending { it.size } // stable: groups already ordered by latest play
        .take(limit)
        .map { it.first() }
