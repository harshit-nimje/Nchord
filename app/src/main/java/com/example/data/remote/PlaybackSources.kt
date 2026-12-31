package com.example.data.remote

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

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

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 4000
        c.readTimeout = 4000
        try {
            check(c.responseCode == 200) { "HTTP ${c.responseCode}" }
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally { c.disconnect() }
    }

    private fun query(template: String, q: String) = JSONObject(get(template.replace("{query}", Uri.encode(q))))

    /** Accepts a manifest URL or raw JSON: {"name":"..","search":"https://host/find?q={query}"}. Blocking. */
    fun install(input: String): String = try {
        val text = input.trim()
        val m = JSONObject(if (text.startsWith("{")) text else get(text))
        val search = m.getString("search")
        require(search.startsWith("http") && "{query}" in search) { "search must be a URL containing {query}" }
        query(search, "test") // must answer with JSON
        val name = m.optString("name", "Add-on")
        prefs?.edit()?.putString("addon_name", name)?.putString("addon_search", search)?.apply()
        "$name works"
    } catch (e: Exception) {
        "Failed: ${e.message}. Needs {\"name\":\"..\",\"search\":\"https://host/find?q={query}\"} replying {\"url\":..,\"format\":\"flac\"}. Other apps' add-on manifests don't work."
    }

    /** Search reply: {"url":"https://..","format":"flac"}. Null drops to the next rung. Blocking. */
    fun lossless(q: String, durationMs: Long): ResolvedStreamResult? {
        if (!useAddon) return null
        val search = prefs?.getString("addon_search", null) ?: return null
        return try {
            val r = query(search, q)
            val url = r.getString("url")
            if (!url.startsWith("http") || !r.optString("format").equals("flac", true)) null
            else ResolvedStreamResult(url = url, durationMs = durationMs, codecLabel = "FLAC", containerLabel = "ADD-ON", bitrateKbps = 1411)
        } catch (e: Exception) { null }
    }
}
