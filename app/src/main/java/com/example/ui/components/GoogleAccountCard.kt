package com.example.ui.components

import androidx.compose.material3.Button
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import coil.compose.AsyncImage
import com.example.data.remote.YtMusicAccount
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.remote.GoogleAccount

/** Optional YouTube sign-in, shared by onboarding and Settings. */
@Composable
fun GoogleAccountCard() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { GoogleAccount.init(context) }
    val status by GoogleAccount.status.collectAsState()
    var id by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { id = GoogleAccount.clientId }
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }

    LaunchedEffect(Unit) { YtMusicAccount.init(context) }
    val profile by YtMusicAccount.profile.collectAsState()
    var signingIn by remember { mutableStateOf(false) }
    var backup by remember { mutableStateOf(GoogleAccount.signedIn) }
    if (signingIn) YtMusicSignInDialog { signingIn = false }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val me = profile
        if (me == null) {
            Text(
                "Sign in to YouTube Music with Google to bring in your likes and playlists.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button({ signingIn = true }) { Text("Sign in with Google") }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(me.avatarUrl, null, Modifier.size(40.dp).clip(CircleShape))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(me.name, style = MaterialTheme.typography.titleMedium)
                    Text(me.handle, style = MaterialTheme.typography.bodySmall)
                }
                TextButton({ YtMusicAccount.signOut() }) { Text("Sign out") }
            }
        }
        TextButton({ backup = !backup }) { Text(if (backup) "Hide cloud backup" else "Cloud backup") }
        if (backup) {
        Text(
            "Backs your library up to Google Drive. Needs your own OAuth client ID.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (GoogleAccount.signedIn) {
            Row {
                TextButton({ GoogleAccount.syncInBackground() }) { Text("Back up now") }
                TextButton({ GoogleAccount.signOut() }) { Text("Sign out") }
            }
        } else {
            OutlinedTextField(
                value = id, onValueChange = { id = it }, singleLine = true,
                label = { Text("Google OAuth client ID") }, modifier = Modifier.fillMaxWidth()
            )
            Row {
                TextButton({ GoogleAccount.signIn(context, id) }) { Text("Turn on backup") }
                TextButton({ open("https://accounts.google.com/signup") }) { Text("Create account") }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
        }
    }
}
