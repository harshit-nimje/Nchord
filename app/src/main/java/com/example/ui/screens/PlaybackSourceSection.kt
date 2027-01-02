package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.PlaybackSources
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PlaybackSourcePicker(
    spotifyOnly: Boolean,
    spotifyConnected: Boolean,
    onSelect: (Boolean) -> Unit,
    onConnect: () -> Unit
) {
    SegmentedControl(
        options = listOf("Best quality", "Spotify"),
        selected = if (spotifyOnly) 1 else 0,
        onSelect = { onSelect(it == 1) },
        tag = { if (it == 0) "source_best" else "source_spotify" }
    )
    Text(
        text = when {
            !spotifyOnly -> "Downloads first, then lossless, then built-in sources."
            spotifyConnected -> "Songs stream from Spotify inside NChord. Needs Premium."
            else -> "Connect your Spotify account to use this."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (spotifyOnly && !spotifyConnected) SettingsButton("Connect Spotify", onConnect)
}

/** The lossless add-on and relay node, folded away: most people never need them. */
@Composable
fun AdvancedSources(relay: String, onSaveRelay: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var addon by remember { mutableStateOf(PlaybackSources.useAddon) }
    var addonName by remember { mutableStateOf(PlaybackSources.addonName) }
    var input by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var relayDraft by remember(relay) { mutableStateOf(relay) }
    val scope = rememberCoroutineScope()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))
        Row(
            Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp).testTag("advanced_sources"),
            Arrangement.SpaceBetween,
            Alignment.CenterVertically
        ) {
            Text("ADVANCED SOURCES", style = MaterialTheme.typography.labelSmall, color = muted)
            Text(if (open) "Hide" else "Show", style = MaterialTheme.typography.labelLarge, color = muted)
        }
        AnimatedVisibility(visible = open) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lossless add-on", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
                        Text(addonName ?: "None installed", style = MaterialTheme.typography.bodySmall, color = muted)
                    }
                    Switch(addon, { addon = it; PlaybackSources.useAddon = it }, enabled = addonName != null)
                }
                OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Link (https://x.vercel.app) or manifest") }, shape = RoundedCornerShape(14.dp))
                SettingsButton("Test and add", {
                    status = "Testing…"
                    scope.launch {
                        status = withContext(Dispatchers.IO) { PlaybackSources.install(input) }
                        addonName = PlaybackSources.addonName
                        addon = PlaybackSources.useAddon
                    }
                }, enabled = input.isNotBlank())
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall, color = muted)
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Lossless extension", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onBackground)
                        Text(
                            "Echo Music's free add-on — deploy it, then paste the URL above. Works with NChord as-is.",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                    SettingsButton("Open", {
                        runCatching {
                            ctx.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse("https://lossless.echomusic.fun")
                                ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    })
                }
                OutlinedTextField(relayDraft, { relayDraft = it }, Modifier.fillMaxWidth(), label = { Text("Piped relay") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                SettingsButton("Save relay", { onSaveRelay(relayDraft) }, enabled = relayDraft.isNotBlank() && relayDraft != relay)
            }
        }
    }
}
