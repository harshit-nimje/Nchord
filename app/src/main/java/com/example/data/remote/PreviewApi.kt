package com.example.data.remote

import com.example.data.model.TrackItem
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import org.json.JSONObject

data class PreviewCard(val track: TrackItem, val previewUrl: String, val genre: String, val year: String)

/** Lyrics open on a swipe card. [synced] means the player is on the full song, so times match. */
data class SwipeLyrics(
    val id: String,
    val lines: List<com.example.data.model.LyricLine> = emptyList(),
    val synced: Boolean = false,
    val loading: Boolean = true
)

/** iTunes Search: 30 s highlight clips, no key. Blocking; call on IO. */
object PreviewApi {
    fun search(term: String, offset: Int): List<PreviewCard> = runCatching {
        val country = Locale.getDefault().country.ifBlank { "US" }
        val url = URL("https://itunes.apple.com/search?media=music&entity=song&limit=15&offset=$offset&country=$country&term=" + URLEncoder.encode(term, "UTF-8"))
        val conn = url.openConnection() as HttpURLConnection
        conn.connectTimeout = 5_000
        conn.readTimeout = 5_000
        val results = JSONObject(conn.inputStream.bufferedReader().use { it.readText() }).getJSONArray("results")
        (0 until results.length()).mapNotNull { i ->
            val o = results.getJSONObject(i)
            val preview = o.optString("previewUrl")
            if (preview.isBlank()) return@mapNotNull null
            // audioStreamUrl stays null so a liked song resolves to the full track, not the clip.
            val track = TrackItem(
                "itunes_" + o.optLong("trackId"), o.optString("trackName"), o.optString("artistName"),
                o.optString("collectionName"), o.optString("artworkUrl100").replace("100x100", "600x600"),
                null, o.optLong("trackTimeMillis")
            )
            PreviewCard(track, preview, o.optString("primaryGenreName").lowercase(), o.optString("releaseDate").take(3))
        }
    }.getOrDefault(emptyList())
}
