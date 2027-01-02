package com.example.player

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Spotify's Web Playback SDK in an invisible WebView: NChord itself becomes the Spotify Connect
 * device, so the Spotify app is never launched. Needs Premium and the "streaming" scope. Audio is
 * DRM protected and comes straight out of the WebView, so NChord's EQ and spatial cannot touch it.
 */
object SpotifyWebPlayer {
    private var web: WebView? = null
    private var device = CompletableDeferred<String?>()

    class State(val uri: String, val paused: Boolean, val positionMs: Long, val durationMs: Long, val ended: Boolean)

    /** Pushed by the SDK on every change, on the bridge thread. */
    @Volatile var onState: ((State) -> Unit)? = null

    /** "pause", "resume" or "seek". Handled by the SDK on the device, no Web API round trip. Main thread only. */
    fun command(name: String, ms: Long = 0L) {
        web?.evaluateJavascript("window.nc && window.nc('$name', $ms)", null)
    }

    @Volatile private var token: suspend () -> String? = { null }

    /** The in-app device id, starting the player on first use. Null when Spotify refuses it. */
    suspend fun deviceId(context: Context, accessToken: suspend () -> String?): String? {
        token = accessToken
        withContext(Dispatchers.Main) { if (web == null) start(context.applicationContext) }
        val id = withTimeoutOrNull(12_000) { device.await() }
        if (id == null) withContext(Dispatchers.Main) { reset() }
        return id
    }

    fun reset() {
        web?.destroy()
        web = null
        device = CompletableDeferred()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun start(context: Context) {
        device = CompletableDeferred()
        web = runCatching {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                // The SDK turns away the WebView marker in the user agent.
                settings.userAgentString = settings.userAgentString.replace("; wv", "").replace("Version/4.0 ", "")
                webChromeClient = object : WebChromeClient() {
                    override fun onPermissionRequest(request: PermissionRequest) {
                        val drm = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                        if (drm in request.resources) request.grant(arrayOf(drm)) else request.deny()
                    }
                }
                addJavascriptInterface(Bridge(), "NChord")
                loadDataWithBaseURL("https://nchord.localhost/", PAGE, "text/html", "utf-8", null)
            }
        }.getOrNull()
        if (web == null) device.complete(null)
    }

    private class Bridge {
        /** Called on the WebView's bridge thread, so blocking here is safe. */
        @JavascriptInterface
        fun token(): String = runBlocking { SpotifyWebPlayer.token().orEmpty().removePrefix("Bearer ") }

        @JavascriptInterface
        fun ready(id: String) { device.complete(id) }

        @JavascriptInterface
        fun state(uri: String, paused: Boolean, position: Double, duration: Double, ended: Boolean) {
            onState?.invoke(State(uri, paused, position.toLong(), duration.toLong(), ended))
        }

        /** The device dropped: forget it so the next play connects again. */
        @JavascriptInterface
        fun lost() { android.os.Handler(android.os.Looper.getMainLooper()).post { reset() } }

        @JavascriptInterface
        fun failed(reason: String) {
            android.util.Log.w("SpotifyWebPlayer", reason)
            device.complete(null)
        }
    }

    private const val PAGE = """<!doctype html><html><body><script>
window.onSpotifyWebPlaybackSDKReady = function () {
  var p = new Spotify.Player({ name: 'NChord', getOAuthToken: function (cb) { cb(NChord.token()); }, volume: 1.0 });
  p.addListener('ready', function (e) { NChord.ready(e.device_id); });
  ['initialization_error', 'authentication_error', 'account_error'].forEach(function (n) {
    p.addListener(n, function (e) { NChord.failed(n + ': ' + e.message); });
  });
  p.addListener('not_ready', function () { NChord.lost(); });
  p.addListener('player_state_changed', function (s) {
    if (!s) return;
    var t = s.track_window.current_track;
    var ended = s.paused && s.position === 0 && s.track_window.previous_tracks.some(function (x) { return x.uri === t.uri; });
    NChord.state((t.linked_from && t.linked_from.uri) || t.uri, s.paused, s.position, s.duration, ended);
  });
  window.nc = function (name, ms) {
    if (name === 'pause') p.pause();
    if (name === 'resume') p.resume();
    if (name === 'seek') p.seek(ms);
  };
  p.activateElement();
  p.connect();
};
</script><script src="https://sdk.scdn.co/spotify-player.js"></script></body></html>"""
}
