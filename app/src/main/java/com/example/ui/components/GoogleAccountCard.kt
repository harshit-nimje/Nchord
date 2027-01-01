package com.example.ui.components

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

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Sign in with YouTube to seed your mixes from your likes and carry your library to any phone.",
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
                TextButton({ GoogleAccount.signIn(context, id) }) { Text("Sign in with YouTube") }
                TextButton({ open("https://accounts.google.com/signup") }) { Text("Create account") }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
    }
}
