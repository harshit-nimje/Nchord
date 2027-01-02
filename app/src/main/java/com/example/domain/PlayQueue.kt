package com.example.domain

/**
 * The play order. [tracks] is the running playlist, and the [queued] entries right after [index]
 * are the ones the listener asked for, so they play before the playlist carries on.
 */
data class PlayQueue<T>(
    val tracks: List<T>,
    val index: Int,
    val queued: Int,
    val id: (T) -> String
) {
    private val pending: List<T> get() = tracks.drop(index + 1).take(queued)

    /** Behind everything already queued. */
    fun addToQueue(track: T) = insert(index + 1 + pending.size, track)

    /** Ahead of everything already queued. */
    fun playNext(track: T) = insert(index + 1, track)

    /** A whole list, in order, ahead of everything already queued. */
    fun playNextAll(list: List<T>) = insertAll(index + 1, list)

    /** A whole list, in order, behind everything already queued. */
    fun addAllToQueue(list: List<T>) = insertAll(index + 1 + pending.size, list)

    private fun insertAll(at: Int, list: List<T>) = copy(
        tracks = tracks.toMutableList().apply { addAll(at.coerceIn(0, size), list) },
        queued = pending.size + list.size
    )

    private fun insert(at: Int, track: T) = copy(
        tracks = tracks.toMutableList().apply { add(at.coerceIn(0, size), track) },
        queued = pending.size + 1
    )

    /** Start [context] at [target]. Queued songs that have not played yet stay next in line. */
    fun jumpTo(context: List<T>, target: Int): PlayQueue<T> {
        val waiting = pending
        val samePlaylist = context.size >= tracks.size && context.take(tracks.size).map(id) == tracks.map(id)
        if (samePlaylist) {
            if (target == index) return copy(tracks = context)
            // Landing inside the queued block uses up everything before the target.
            if (target in index + 1..index + waiting.size) {
                return copy(tracks = context, index = target, queued = index + waiting.size - target)
            }
            val rest = context.filterIndexed { i, _ -> i <= index || i > index + waiting.size }
            val at = if (target > index) target - waiting.size else target
            return copy(tracks = rest.take(at + 1) + waiting + rest.drop(at + 1), index = at, queued = waiting.size)
        }
        val targetId = context.getOrNull(target)?.let(id)
        val carried = waiting.filter { id(it) != targetId }
        return copy(
            tracks = context.take(target + 1) + carried + context.drop(target + 1),
            index = target,
            queued = carried.size
        )
    }

    /** Step back to [previous]; the song being left is next again. */
    fun backTo(previous: T): PlayQueue<T> {
        val list = tracks.toMutableList()
        var at = index
        if (list.getOrNull(at - 1)?.let(id) == id(previous)) {
            at -= 1
        } else {
            val old = list.indices.firstOrNull { it != index && id(list[it]) == id(previous) }
            // A queued copy stays where it is; anything else moves, so the list gets no duplicates.
            if (old != null && (old < index || old > index + pending.size)) {
                list.removeAt(old)
                if (old < at) at -= 1
            }
            list.add(at, previous)
        }
        return copy(tracks = list, index = at, queued = pending.size + 1)
    }
}
