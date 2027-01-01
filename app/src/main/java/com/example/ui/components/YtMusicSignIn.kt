package com.example.ui.components

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.remote.YtMusicAccount
import kotlinx.coroutines.launch

/** Google's sign-in inside YouTube Music, then a confirmation of which profile to use. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YtMusicSignInDialog(onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var cookie by remember { mutableStateOf<String?>(null) }
    var profile by remember { mutableStateOf<YtMusicAccount.Profile?>(null) }
    var failed by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).systemBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TextButton(onDismiss, Modifier.align(Alignment.End)) { Text("Close") }
            if (cookie == null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { context ->
                        WebView(context).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView, url: String) {
                                    if (cookie != null || Uri.parse(url).host != "music.youtube.com") return
                                    val found = CookieManager.getInstance().getCookie(YtMusicAccount.ORIGIN)
                                    if (!YtMusicAccount.hasSession(found)) return
                                    cookie = found
                                    scope.launch {
                                        profile = YtMusicAccount.lookUp(found)
                                        failed = profile == null
                                    }
                                }
                            }
                            // Start clean so a different account can be chosen.
                            CookieManager.getInstance().removeAllCookies { loadUrl(YtMusicAccount.SIGN_IN_URL) }
                        }
                    },
                    onRelease = { it.destroy() }
                )
            } else {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val found = profile
                    if (found != null) {
                        AsyncImage(found.avatarUrl, null, Modifier.size(96.dp).clip(CircleShape))
                        Text(found.name, style = MaterialTheme.typography.headlineSmall)
                        Text(found.handle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button({ YtMusicAccount.use(cookie!!, found); onDismiss() }) { Text("Use this profile") }
                        TextButton({ profile = null; cookie = null }) { Text("Use another account") }
                    } else if (failed) {
                        Text("Signed in, but YouTube Music would not return the profile.")
                        Button({ failed = false; cookie = null }) { Text("Try again") }
                    } else {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }
}
