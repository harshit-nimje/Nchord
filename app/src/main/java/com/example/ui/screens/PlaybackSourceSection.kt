package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.PlaybackSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlaybackSourceSection() {
    var spotify by remember { mutableStateOf(PlaybackSources.spotifyOnly) }
    var addon by remember { mutableStateOf(PlaybackSources.useAddon) }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(PlaybackSources.addonName ?: "No add-on installed") }
    val scope = rememberCoroutineScope()
    val ink = MaterialTheme.colorScheme.onBackground
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(ink.copy(alpha = 0.04f))
            .border(0.75.dp, ink.copy(alpha = 0.10f), RoundedCornerShape(22.dp)).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Playback source", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!spotify, { spotify = false; PlaybackSources.spotifyOnly = false }, { Text("Best quality") })
            FilterChip(spotify, { spotify = true; PlaybackSources.spotifyOnly = true }, { Text("Spotify only") })
        }
        if (spotify) Text("Plays on your Spotify app. Needs Premium and a connected account.")
        else {
            Text("Downloaded file, then lossless add-on, then built-in sources, with YouTube as fallback.")
            OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Manifest URL or JSON") })
            Button(enabled = input.isNotBlank(), onClick = {
                status = "Testing…"
                scope.launch { status = withContext(Dispatchers.IO) { PlaybackSources.install(input) } }
            }) { Text("Test and add") }
            Text(status)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Switch(addon, { addon = it; PlaybackSources.useAddon = it }, enabled = PlaybackSources.addonName != null)
                Text("Use add-on for lossless")
            }
        }
    }
}
