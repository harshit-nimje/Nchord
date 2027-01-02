package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.example.data.model.AudioSourceType
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Playback source choice plus one user-supplied add-on. No add-ons are bundled. */
object PlaybackSources {
    @Volatile var app: Context? = null
    private val prefs get() = app?.getSharedPreferences("playback_sources", Context.MODE_PRIVATE)
    fun init(context: Context) { app = context.applicationContext }

    var spotifyOnly: Boolean
        get() = prefs?.getBoolean("spotify_only", false) ?: false
        set(v) { prefs?.edit()?.putBoolean("spotify_only", v)?.apply() }
    var useAddon: Boolean
        get() = prefs?.getBoolean("use_addon", false) ?: false
        set(v) { prefs?.edit()?.putBoolean("use_addon", v)?.apply() }
    val addonName: String? get() = prefs?.getString("addon_name", null)
    val addonBase: String? get() = prefs?.getString("addon_base", null)
    val addonInstalled: Boolean get() = prefs?.getString("addon_search", null) != null

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 7000
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun query(template: String, q: String) = JSONObject(get(template.replace("{query}", Uri.encode(q))))

    /** Accepts a deployed base URL, a {query} search URL, a manifest URL or raw manifest JSON. Blocking. */
    fun install(input: String): String {
        return try {
            val text = input.trim().trimEnd('/')
            val manifest = when {
                text.startsWith("{") -> JSONObject(text)
                "{query}" in text -> null
                else -> runCatching { JSONObject(get(text)).takeIf { it.has("search") } }.getOrNull()
                    ?: runCatching { JSONObject(get("$text/manifest.json")).takeIf { it.has("search") } }.getOrNull()
            }
            val candidates = when {
                manifest != null -> listOf(manifest.getString("search"))
                "{query}" in text -> listOf(text)
                else -> listOf("$text/search?q={query}", "$text/api/search?q={query}")
            }
            val search = candidates.firstOrNull {
                it.startsWith("http") && "{query}" in it && runCatching { query(it, "test") }.isSuccess
            } ?: error("no JSON search endpoint")
            val name = manifest?.optString("name")?.ifBlank { null } ?: Uri.parse(search).host ?: "Add-on"
            // Echo / BitChord add-ons answer /search with {"tracks":[…]} and take /stream/<id>;
            // the base is what sits in front of that /search path.
            val base = if ("/search" in search) search.substringBeforeLast("/search") else null
            val edit = prefs?.edit()
            edit?.putString("addon_name", name)
            edit?.putString("addon_search", search)
            edit?.putBoolean("use_addon", true)
            if (base != null) edit?.putString("addon_base", base)
            edit?.apply()
            "$name works"
        } catch (e: Exception) {
            "Failed: ${e.message}. Link must reply {\"url\":..,\"format\":\"flac\"} or {\"tracks\":[…]} at /search?q="
        }
    }

    /**
     * Both add-on shapes are understood:
     *  - one-shot: {"url":"https://..","format":"flac"}
     *  - Echo / BitChord: {"tracks":[…]} then GET <base>/stream/<id>?quality=LOSSLESS
     * Null drops to the next rung. Blocking.
     */
    fun lossless(q: String, durationMs: Long, title: String = "", artist: String = ""): ResolvedStreamResult? {
        if (!useAddon) return null
        val search = prefs?.getString("addon_search", null) ?: return null
        return try {
            val reply = query(search, q)
            val url = reply.optString("url")
            if (url.startsWith("http")) {
                direct(url, reply.optString("format"), durationMs)
            } else {
                val tracks = reply.optJSONArray("tracks")
                val best = tracks?.let { pickTrack(it, title, artist, durationMs) }
                val id = best?.optString("id").orEmpty()
                val base = addonBase
                if (id.isBlank() || base == null) null
                else stream("$base/stream/${Uri.encode(id)}?quality=LOSSLESS", durationMs)
            }
        } catch (e: Exception) { null }
    }

    /** The add-on's /stream reply: either the stream JSON or a redirect to the audio it relays. */
    private fun stream(url: String, durationMs: Long): ResolvedStreamResult? {
        return try {
            val req = Request.Builder().url(url).build()
            NetworkModule.okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body ?: return null
                val type = body.contentType()?.toString().orEmpty()
                if (type.contains("json")) {
                    val j = JSONObject(body.string())
                    val streamUrl = j.optString("url")
                    if (!streamUrl.startsWith("http")) return null
                    direct(streamUrl, j.optString("format"), durationMs)
                } else {
                    // The add-on relays the audio itself: where it redirected to is the stream.
                    direct(resp.request.url.toString(), "flac", durationMs)
                }
            }
        } catch (e: Exception) { null }
    }

    private fun direct(url: String, format: String, durationMs: Long): ResolvedStreamResult? {
        if (format.isNotEmpty() && !format.equals("flac", true)) return null
        // Only badge FLAC when the file's own header says so; else fall back to what the add-on declared.
        return measureFlac(url, durationMs)
            ?: ResolvedStreamResult(url = url, durationMs = durationMs, codecLabel = "FLAC", containerLabel = "ADD-ON", bitrateKbps = 1411)
    }

    /** Reads the file's own STREAMINFO so a lossless badge is measured, never guessed. */
    internal fun measureFlac(url: String, durationMs: Long, container: String = "ADD-ON"): ResolvedStreamResult? {
        return try {
            val req = Request.Builder().url(url).header("Range", "bytes=0-4095").build()
            NetworkModule.losslessProbeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val stream = resp.body?.byteStream() ?: return null
                val info = FlacHeader.parse(readUpTo(stream, 4096)) ?: return null
                val seconds = if (info.totalSamples > 0) info.totalSamples.toDouble() / info.sampleRateHz else 0.0
                val total = resp.header("Content-Range")?.substringAfterLast('/')?.toLongOrNull()
                val kbps = if (total != null && seconds > 0.0) (total * 8.0 / seconds / 1000.0).toInt() else 0
                ResolvedStreamResult(
                    url = url,
                    durationMs = (seconds * 1000.0).toLong().takeIf { it >= 30_000L } ?: durationMs.coerceAtLeast(60_000L),
                    codecLabel = "FLAC ${info.bitsPerSample}-bit / ${FlacHeader.rateLabel(info.sampleRateHz)}",
                    containerLabel = container,
                    bitrateKbps = kbps,
                    sampleRateHz = info.sampleRateHz,
                    bitDepth = info.bitsPerSample,
                    sourceType = AudioSourceType.LOSSLESS_FLAC
                )
            }
        } catch (e: Exception) { null }
    }

    private fun readUpTo(input: java.io.InputStream, max: Int): ByteArray {
        val buf = ByteArray(max)
        var n = 0
        while (n < max) {
            val r = input.read(buf, n, max - n)
            if (r < 0) break
            n += r
        }
        return buf.copyOf(n)
    }

    private fun pickTrack(tracks: JSONArray, title: String, artist: String, durationMs: Long): JSONObject? {
        val wantTitle = norm(title)
        val wantArtist = norm(artist)
        var best: JSONObject? = null
        var bestScore = 0
        for (i in 0 until minOf(tracks.length(), 8)) {
            val t = tracks.optJSONObject(i) ?: continue
            val candTitle = norm(t.optString("title"))
            if (candTitle.isEmpty()) continue
            var score = 0
            if (wantTitle.isNotEmpty()) {
                score += when {
                    candTitle == wantTitle -> 60
                    candTitle.contains(wantTitle) || wantTitle.contains(candTitle) -> 30
                    else -> 0
                }
            }
            val candArtist = norm(t.optString("artist"))
            if (wantArtist.isNotEmpty() && candArtist.isNotEmpty() &&
                (candArtist.contains(wantArtist) || wantArtist.contains(candArtist))) score += 30
            val seconds = t.optLong("duration", 0L).let { if (it > 100_000L) it / 1000 else it }
            if (seconds > 0 && durationMs > 0) {
                val diff = kotlin.math.abs(seconds * 1000 - durationMs)
                if (diff <= 4_000) score += 20 else if (diff <= 12_000) score += 8
            }
            if (score > bestScore) { bestScore = score; best = t }
        }
        return if (bestScore >= 45) best else null
    }

    private fun norm(raw: String): String =
        raw.lowercase(Locale.ROOT).map { if (it.isLetterOrDigit()) it else ' ' }.joinToString("")
            .replace(Regex("\\s+"), " ").trim()

    // ---- Is lossless worth trying right now? ----
    private const val FIRST_COOLDOWN_MS = 30 * 60_000L
    private const val DEAD_COOLDOWN_MS = 6 * 60 * 60_000L

    /** False while the built-in FLAC source sits in its failure cooldown. */
    fun builtInUsable(): Boolean {
        val p = prefs ?: return true
        val fails = p.getInt("builtin_fails", 0)
        if (fails < 2) return true
        val wait = if (fails < 4) FIRST_COOLDOWN_MS else DEAD_COOLDOWN_MS
        return System.currentTimeMillis() - p.getLong("builtin_failed_at", 0L) >= wait
    }

    fun noteBuiltIn(ok: Boolean) {
        val p = prefs ?: return
        if (ok) {
            p.edit().remove("builtin_fails").remove("builtin_failed_at").apply()
        } else {
            p.edit()
                .putInt("builtin_fails", p.getInt("builtin_fails", 0) + 1)
                .putLong("builtin_failed_at", System.currentTimeMillis())
                .apply()
        }
    }

    /** Whether a lossless stream can be resolved at all right now. */
    fun losslessAvailable(): Boolean = (useAddon && addonInstalled) || builtInUsable()

    /** One line for the settings screen; never claims lossless the app cannot get. */
    fun losslessStatus(): String = when {
        useAddon && addonInstalled -> "Lossless via add-on: ${addonName ?: "installed"}"
        builtInUsable() -> "Built-in FLAC source"
        else -> "No lossless source right now — songs play at 320k AAC. Add an add-on below."
    }
}
