package com.example.domain

import com.example.data.model.TrackItem

/** Blends a crate's theme with the listener's taste, as the swipe deck has learned it. */
object CrateMixer {
    private val CALM = Regex("sleep|ambient|piano|raga|instrumental|focus|jazz|ghazal|lo-?fi|acoustic", RegexOption.IGNORE_CASE)

    /** Two of the top artists, different per crate; none for calm crates, where they would clash. */
    fun artistsFor(title: String, top: List<String>): List<String> =
        if (top.isEmpty() || CALM.containsMatchIn(title)) emptyList()
        else List(minOf(2, top.size)) { top[Math.floorMod(title.hashCode() + it, top.size)] }

    /**
     * Two theme songs for every personal one, each pool ranked by taste, at most two per artist.
     * The first song doubles as the cover, so it avoids art other crates already [taken].
     */
    fun mix(
        themed: List<TrackItem>,
        yours: List<TrackItem>,
        model: SwipeModel,
        profile: UserTasteProfile,
        hour: Int,
        taken: Set<String> = emptySet(),
        size: Int = 20
    ): List<TrackItem> {
        fun ranked(pool: List<TrackItem>) = pool
            .filter { val m = model.match(it, hour, profile); !m.known || m.percent >= 30 }
            .sortedByDescending { model.deckScore(it, hour, profile) }

        val a = ArrayDeque(ranked(themed))
        val b = ArrayDeque(ranked(yours))
        val songs = HashSet<String>()
        val perArtist = HashMap<String, Int>()
        val out = ArrayList<TrackItem>(size)
        fun takeFrom(pool: ArrayDeque<TrackItem>) {
            while (pool.isNotEmpty() && out.size < size) {
                val t = pool.removeFirst()
                val artist = artistNames(t.artist).first()
                if ((perArtist[artist] ?: 0) >= 2 || !songs.add(songKey(t.title, t.artist))) continue
                perArtist[artist] = (perArtist[artist] ?: 0) + 1
                out.add(t)
                return
            }
        }
        while ((a.isNotEmpty() || b.isNotEmpty()) && out.size < size) {
            takeFrom(a); takeFrom(a); takeFrom(b)
        }
        val cover = out.indexOfFirst { it.artworkUrl.isNotBlank() && it.artworkUrl !in taken }
            .takeIf { it >= 0 } ?: out.indexOfFirst { it.artworkUrl.isNotBlank() }
        if (cover > 0) out.add(0, out.removeAt(cover))
        return out
    }
}
