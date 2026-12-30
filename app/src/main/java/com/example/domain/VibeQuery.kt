package com.example.domain

/**
 * Tells a mood/genre request ("sad hindi songs") from a title or artist lookup, which plain word
 * matching can't. Deliberately strict: any unknown word means it's treated as a normal search.
 */
internal object VibeQuery {
    private val VIBES = setOf(
        "sad", "happy", "chill", "lofi", "romantic", "love", "party", "workout", "gym", "study",
        "focus", "sleep", "relax", "relaxing", "calm", "night", "latenight", "drive", "driving",
        "rain", "rainy", "morning", "breakup", "heartbreak", "dance", "energetic", "hype", "soft",
        "acoustic", "indie", "rock", "pop", "rap", "hiphop", "jazz", "classical", "edm", "techno",
        "house", "phonk", "devotional", "sufi", "melancholy", "nostalgic", "summer", "monsoon"
    )
    private val LANGUAGES = setOf(
        "hindi", "english", "punjabi", "tamil", "telugu", "marathi", "bengali", "kannada",
        "malayalam", "gujarati", "korean", "japanese", "spanish", "bollywood"
    )
    private val CONTAINERS = setOf("songs", "song", "music", "playlist", "mix", "vibes", "vibe", "tracks", "hits", "beats")
    private val FILLER = setOf("and", "for", "the", "a", "of", "to", "some", "old", "new", "best", "late", "lo", "fi", "hip", "hop", "r", "b")
    private val SIMILAR = Regex("^(?:songs |music |something )?(?:like|similar to) (.+)$")

    sealed interface Result {
        data class Mood(val query: String) : Result
        data class SimilarTo(val seed: String) : Result
    }

    fun parse(raw: String): Result? {
        val q = foldText(raw).replace(Regex("\\s+"), " ").trim()
        // "Like a Prayer" is a title, so a bare leading "like" needs "songs"/"something" before it.
        if (!q.startsWith("like ")) {
            SIMILAR.find(q)?.let { return Result.SimilarTo(it.groupValues[1]) }
        }
        val words = q.split(" ").filter { it.isNotBlank() }
        val known = words.all { it in VIBES || it in LANGUAGES || it in CONTAINERS || it in FILLER }
        val moods = words.count { it in VIBES || it in LANGUAGES }
        val isMood = known && moods >= 1 && (moods >= 2 || words.any { it in CONTAINERS })
        return if (isMood) Result.Mood(q) else null
    }
}
