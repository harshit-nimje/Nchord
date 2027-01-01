package com.example.data.remote

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.data.local.CloudBackup
import com.example.data.local.NothingPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/**
 * Optional Google sign-in (PKCE, no secret). It reads YouTube likes to seed recommendations and
 * keeps a backup of the listening data in the account's hidden Drive app folder, so a fresh
 * install signed into the same account gets it back.
 */
object GoogleAccount {
    private const val BACKUP = "nchord-backup.json"
    private const val SCOPES = "openid email https://www.googleapis.com/auth/youtube.readonly " +
        "https://www.googleapis.com/auth/drive.appdata"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private var app: Context? = null
    private val prefs get() = app?.getSharedPreferences("google_account", Context.MODE_PRIVATE)
    private val _status = MutableStateFlow("")
    val status = _status.asStateFlow()

    fun init(context: Context) {
        app = context.applicationContext
        if (signedIn) _status.value = "Signed in"
    }

    val signedIn: Boolean get() = prefs?.getString("refresh", null) != null

    val clientId: String
        get() = prefs?.getString("client_id", null)
            ?: BuildConfig.GOOGLE_CLIENT_ID.takeUnless { it.startsWith("YOUR_") }.orEmpty()

    private fun redirect(context: Context) = "${context.packageName}:/oauth2redirect"

    fun signIn(context: Context, id: String) {
        init(context)
        val client = id.trim()
        if (!client.endsWith(".apps.googleusercontent.com")) {
            _status.value = "That is not a Google OAuth client ID"
            return
        }
        val verifier = SpotifyPkceHelper.generateCodeVerifier()
        val state = SpotifyPkceHelper.generateStateNonce()
        prefs?.edit()?.putString("client_id", client)?.putString("verifier", verifier)?.putString("state", state)?.apply()
        val uri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
            .appendQueryParameter("client_id", client)
            .appendQueryParameter("redirect_uri", redirect(context))
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", SpotifyPkceHelper.generateCodeChallenge(verifier))
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("state", state)
            .build()
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            .onFailure { _status.value = "No browser available" }
    }

    fun handleRedirect(context: Context, uri: Uri) {
        init(context)
        val code = uri.getQueryParameter("code")
        val verifier = prefs?.getString("verifier", null)
        if (code == null || verifier == null || uri.getQueryParameter("state") != prefs?.getString("state", null)) {
            _status.value = "Google sign-in cancelled"
            return
        }
        prefs?.edit()?.remove("verifier")?.remove("state")?.apply()
        _status.value = "Signing in…"
        scope.launch {
            runCatching {
                val reply = token(
                    "grant_type" to "authorization_code", "code" to code,
                    "code_verifier" to verifier, "redirect_uri" to redirect(context)
                )
                prefs?.edit()?.putString("refresh", reply.getString("refresh_token"))
                    ?.putBoolean("restored", false)?.apply()
                sync()
                learnFromLikes()
            }.onFailure {
                Log.w("GoogleAccount", "sign-in failed", it)
                _status.value = "Google sign-in failed"
            }
        }
    }

    fun signOut() {
        prefs?.edit()?.remove("refresh")?.remove("restored")?.apply()
        _status.value = ""
    }

    fun syncInBackground() {
        if (signedIn) scope.launch { sync() }
    }

    /**
     * First run after sign-in pulls the cloud copy in; every run then pushes this phone's data.
     * Nothing is pushed until the pull has worked, so a fresh install cannot blank the backup.
     */
    private suspend fun sync() = lock.withLock {
        val context = app ?: return@withLock
        runCatching {
            val bearer = bearer()
            val list = call(
                Request.Builder().url(
                    "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id)" +
                        "&q=" + Uri.encode("name='$BACKUP'")
                ), bearer
            )
            val id = JSONObject(list).getJSONArray("files").optJSONObject(0)?.getString("id")
            if (prefs?.getBoolean("restored", false) != true) {
                if (id != null) {
                    CloudBackup.merge(
                        context,
                        call(Request.Builder().url("https://www.googleapis.com/drive/v3/files/$id?alt=media"), bearer)
                    )
                }
                prefs?.edit()?.putBoolean("restored", true)?.apply()
            }
            val json = "application/json; charset=utf-8".toMediaType()
            val data = CloudBackup.export(context)
            val target = id ?: JSONObject(
                call(
                    Request.Builder().url("https://www.googleapis.com/drive/v3/files").post(
                        JSONObject().put("name", BACKUP)
                            .put("parents", org.json.JSONArray().put("appDataFolder"))
                            .toString().toRequestBody(json)
                    ), bearer
                )
            ).getString("id")
            call(
                Request.Builder().url("https://www.googleapis.com/upload/drive/v3/files/$target?uploadType=media")
                    .patch(data.toRequestBody(json)), bearer
            )
            _status.value = "Backed up to your Google account"
        }.onFailure {
            Log.w("GoogleAccount", "backup failed", it)
            _status.value = "Backup failed. It will retry later"
        }
        Unit
    }

    /** Artists behind the account's liked music become seeds for Home and Swipe. */
    private suspend fun learnFromLikes() {
        val context = app ?: return
        runCatching {
            val items = JSONObject(
                call(
                    Request.Builder().url(
                        "https://www.googleapis.com/youtube/v3/videos?part=snippet&myRating=like&maxResults=50"
                    ), bearer()
                )
            ).getJSONArray("items")
            val artists = (0 until items.length())
                .map { items.getJSONObject(it).getJSONObject("snippet") }
                .filter { it.optString("categoryId") == "10" } // Music
                .map { it.optString("channelTitle").removeSuffix(" - Topic").removeSuffix("VEVO").trim() }
                .filter { it.isNotBlank() }
                .groupingBy { it }.eachCount().entries
                .sortedByDescending { it.value }.take(8).map { it.key }
            val store = NothingPreferencesStore(context)
            if (artists.isNotEmpty()) {
                store.setFavoriteArtists((store.glyphSettingsFlow.first().favoriteArtists + artists).distinct())
            }
        }.onFailure { Log.w("GoogleAccount", "likes unavailable", it) }
    }

    private fun bearer(): String =
        "Bearer " + token(
            "grant_type" to "refresh_token",
            "refresh_token" to (prefs?.getString("refresh", null) ?: error("signed out"))
        ).getString("access_token")

    private fun token(vararg fields: Pair<String, String>): JSONObject {
        val form = FormBody.Builder().add("client_id", clientId)
        fields.forEach { form.add(it.first, it.second) }
        return JSONObject(call(Request.Builder().url("https://oauth2.googleapis.com/token").post(form.build()), null))
    }

    private fun call(request: Request.Builder, bearer: String?): String {
        bearer?.let { request.header("Authorization", it) }
        request.cacheControl(okhttp3.CacheControl.FORCE_NETWORK)
        return NetworkModule.fastHttpClient.newCall(request.build()).execute().use {
            check(it.isSuccessful) { "HTTP ${it.code}" }
            it.body?.string().orEmpty()
        }
    }
}
