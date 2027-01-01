package com.example.data.remote

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
import com.example.data.model.AudioSourceType
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/**
 * The YouTube Music session from Google's own sign-in page, shown inside the app. Only the
 * music.youtube.com cookie is kept, in a private file that is left out of device backups.
 */
object YtMusicAccount {
    const val ORIGIN = "https://music.youtube.com"
    const val SIGN_IN_URL =
        "https://accounts.google.com/ServiceLogin?continue=https%3A%2F%2Fmusic.youtube.com"

    data class Profile(val name: String, val handle: String, val avatarUrl: String)

    private var app: Context? = null
    private val prefs get() = app?.getSharedPreferences("ytm_session", Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow<Profile?>(null)
    /** The profile in use, or null when signed out. */
    val profile = _profile.asStateFlow()

    fun init(context: Context) {
        app = context.applicationContext
        val p = prefs ?: return
        if (p.getString("cookie", null) != null) {
            _profile.value = Profile(
                p.getString("name", "").orEmpty(), p.getString("handle", "").orEmpty(),
                p.getString("avatar", "").orEmpty()
            )
        }
    }

    fun hasSession(cookie: String?): Boolean = sapisid(cookie) != null

    private fun sapisid(cookie: String?): String? = cookie?.split(";")
        ?.map { it.trim() }
        ?.firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
        ?.substringAfter("=")

    fun authorization(cookie: String, seconds: Long): String? = sapisid(cookie)?.let { id ->
        val hash = MessageDigest.getInstance("SHA-1").digest("$seconds $id $ORIGIN".toByteArray())
            .joinToString("") { "%02x".format(it) }
        "SAPISIDHASH ${seconds}_$hash"
    }

    /** Who the cookie belongs to, or null if YouTube Music does not accept it. */
    suspend fun lookUp(cookie: String): Profile? = withContext(Dispatchers.IO) {
        runCatching {
            val header = find(post("account/account_menu", cookie, JSONObject()), "activeAccountHeaderRenderer")
                .first()
            Profile(
                name = text(header.optJSONObject("accountName")),
                handle = text(header.optJSONObject("channelHandle")).ifBlank { text(header.optJSONObject("email")) },
                avatarUrl = thumbnail(header.optJSONObject("accountPhoto"))
            )
        }.onFailure { Log.w("YtMusicAccount", "account lookup failed", it) }.getOrNull()
    }

    fun use(cookie: String, profile: Profile) {
        prefs?.edit()?.putString("cookie", cookie)?.putString("name", profile.name)
            ?.putString("handle", profile.handle)?.putString("avatar", profile.avatarUrl)?.apply()
        _profile.value = profile
    }

    fun signOut() {
        prefs?.edit()?.clear()?.apply()
        CookieManager.getInstance().removeAllCookies(null)
        _profile.value = null
    }

    /** "VLLM" is the liked-songs list; other ids come from [playlists]. */
    suspend fun tracks(browseId: String): List<TrackItem> = withContext(Dispatchers.IO) {
        val cookie = prefs?.getString("cookie", null) ?: return@withContext emptyList()
        runCatching { parseTracks(post("browse", cookie, JSONObject().put("browseId", browseId))) }
            .onFailure { Log.w("YtMusicAccount", "tracks unavailable", it) }
            .getOrDefault(emptyList())
    }

    suspend fun playlists(): List<SuggestedPlaylist> = withContext(Dispatchers.IO) {
        val cookie = prefs?.getString("cookie", null) ?: return@withContext emptyList()
        runCatching {
            parsePlaylists(post("browse", cookie, JSONObject().put("browseId", "FEmusic_liked_playlists")))
        }.onFailure { Log.w("YtMusicAccount", "playlists unavailable", it) }.getOrDefault(emptyList())
    }

    fun parseTracks(root: JSONObject): List<TrackItem> =
        find(root, "musicResponsiveListItemRenderer").mapNotNull { row ->
            val id = row.optJSONObject("playlistItemData")?.optString("videoId").orEmpty()
            val columns = row.optJSONArray("flexColumns") ?: return@mapNotNull null
            fun column(i: Int) = columns.optJSONObject(i)
                ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
                ?.optJSONObject("text")?.optJSONArray("runs")?.optJSONObject(0)?.optString("text").orEmpty()
            if (id.isBlank() || column(0).isBlank()) return@mapNotNull null
            TrackItem(
                id = "ytm_$id", title = column(0), artist = column(1), album = "",
                artworkUrl = thumbnail(row).ifBlank { "https://i.ytimg.com/vi/$id/hqdefault.jpg" },
                audioStreamUrl = null, durationMs = 210_000L,
                sourceType = AudioSourceType.YTM_ADFREE, youtubeVideoId = id
            )
        }

    private fun parsePlaylists(root: JSONObject): List<SuggestedPlaylist> =
        find(root, "musicTwoRowItemRenderer").mapNotNull { item ->
            val id = item.optJSONObject("navigationEndpoint")?.optJSONObject("browseEndpoint")
                ?.optString("browseId").orEmpty()
            val title = text(item.optJSONObject("title"))
            // "VLLM" is listed separately as liked songs.
            if (!id.startsWith("VL") || id == "VLLM" || title.isBlank()) return@mapNotNull null
            SuggestedPlaylist(
                id = "ytm_mine_$id", title = title, subtitle = text(item.optJSONObject("subtitle")),
                badge = "YTM", artworkUrl = thumbnail(item), trackCount = 0, isYoutubePlaylist = true
            )
        }

    private fun post(path: String, cookie: String, body: JSONObject): JSONObject {
        val client = JSONObject().put("clientName", "WEB_REMIX")
            .put("clientVersion", "1.20261201.01.00").put("hl", "en")
        body.put("context", JSONObject().put("client", client))
        val request = Request.Builder()
            .url("$ORIGIN/youtubei/v1/$path?prettyPrint=false")
            .header("Cookie", cookie)
            .header("Authorization", authorization(cookie, System.currentTimeMillis() / 1000) ?: error("no session"))
            .header("Origin", ORIGIN)
            .header("X-Origin", ORIGIN)
            .header("X-Goog-AuthUser", "0")
            .cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()
        return NetworkModule.okHttpClient.newCall(request).execute().use {
            check(it.isSuccessful) { "HTTP ${it.code}" }
            JSONObject(it.body?.string().orEmpty())
        }
    }

    /** Every object stored under [key], at any depth, in document order. */
    private fun find(node: Any?, key: String, out: MutableList<JSONObject> = ArrayList()): List<JSONObject> {
        if (node is JSONObject) {
            node.optJSONObject(key)?.let(out::add)
            node.keys().forEach { find(node.opt(it), key, out) }
        } else if (node is JSONArray) {
            for (i in 0 until node.length()) find(node.opt(i), key, out)
        }
        return out
    }

    private fun text(node: JSONObject?): String =
        node?.optJSONArray("runs")?.let { runs ->
            (0 until runs.length()).joinToString("") { runs.getJSONObject(it).optString("text") }
        }.orEmpty()

    /** The largest image anywhere under [node]. */
    private fun thumbnail(node: JSONObject?): String {
        if (node == null) return ""
        val lists = ArrayList<JSONArray>()
        fun walk(n: Any?) {
            if (n is JSONObject) {
                n.optJSONArray("thumbnails")?.let(lists::add)
                n.keys().forEach { walk(n.opt(it)) }
            } else if (n is JSONArray) for (i in 0 until n.length()) walk(n.opt(i))
        }
        walk(node)
        val list = lists.firstOrNull() ?: return ""
        return list.optJSONObject(list.length() - 1)?.optString("url").orEmpty()
    }
}
