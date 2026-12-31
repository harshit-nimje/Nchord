package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.NdotFontFamily
import com.example.data.model.*
import com.example.data.remote.SpotifyLive
import kotlinx.coroutines.delay

private val Red = Color(0xFFD71921)

@Composable
@Suppress("UNUSED_PARAMETER")
fun StudioScreen(
    loadSpotify: suspend () -> SpotifyLive?,
    snapshot: InsightsSnapshot,
    scrobblerState: ScrobblerConfigAndState,
    spotifyProfile: SpotifyProfileState,
    isPlaying: Boolean,
    onOpenEqualizer: () -> Unit,
    onPlayTopTrack: (TrackItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onConnectLastFm: (String, String) -> Unit,
    onConnectListenBrainz: (String, String) -> Unit,
    onSyncScrobblerNow: () -> Unit,
    onDisconnectScrobbler: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sheet by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var live by remember { mutableStateOf<SpotifyLive?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var hour by remember(snapshot.peakHour) { mutableIntStateOf(snapshot.peakHour.coerceIn(0, 23)) }
    // Polls only while Studio is on screen.
    LaunchedEffect(refresh, spotifyProfile) {
        while (true) {
            live = loadSpotify() ?: live
            loaded = true
            delay(30_000)
        }
    }
    if (sheet) ScrobblerConnectionSheet(
        scrobblerState = scrobblerState,
        onDismiss = { sheet = false },
        onConnectLastFm = { u, p -> onConnectLastFm(u, p); sheet = false },
        onConnectListenBrainz = { u, t -> onConnectListenBrainz(u, t); sheet = false },
        onDisconnect = { onDisconnectScrobbler(); sheet = false }
    )

    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val minutes by animateIntAsState(
        if (shown) snapshot.totalMinutes.toInt() else 0, tween(900, easing = FastOutSlowInEasing), label = "min"
    )
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceVariant

    @Composable
    fun Tile(m: Modifier = Modifier.fillMaxWidth(), onClick: (() -> Unit)? = null, body: @Composable ColumnScope.() -> Unit) =
        Column(
            m.clip(RoundedCornerShape(18.dp)).background(card)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .animateContentSize().padding(16.dp),
            content = body
        )

    @Composable
    fun Line(text: String, color: Color = ink) =
        Text(text, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))

    @Composable
    fun Big(value: String, size: Int = 34) = Text(value, fontFamily = NdotFontFamily, fontSize = size.sp, color = ink)

    LazyColumn(
        modifier.fillMaxSize().testTag("studio_telemetry_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Studio", fontFamily = GeistFontFamily, fontSize = 40.sp, color = ink)
            Big("$minutes", 72)
            Text("minutes listened · ${snapshot.collectorArchetype.lowercase()}", color = muted)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("Plays" to snapshot.totalPlays, "Artists" to snapshot.uniqueArtistsCount, "Streak" to snapshot.streakDays)
                    .forEach { (name, v) -> Tile(Modifier.weight(1f)) { Text(name, color = muted); Big("$v") } }
            }
        }
        item {
            Tile {
                Text("Your day in dots", color = ink)
                Line("%02d:00 · %d plays".format(hour, snapshot.hourlyPlayCounts.getOrElse(hour) { 0 }), muted)
                val max = snapshot.hourlyPlayCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(90.dp)) {
                    repeat(24) { h ->
                        val lit = (snapshot.hourlyPlayCounts.getOrElse(h) { 0 } * 8 + max - 1) / max
                        val rise by animateFloatAsState(if (shown) lit.toFloat() else 0f, tween(500, h * 20), label = "bar")
                        Canvas(Modifier.weight(1f).fillMaxHeight().clickable { hour = h }) {
                            repeat(8) { d ->
                                drawCircle(
                                    if (d < rise) (if (h == hour) Red else ink) else muted.copy(alpha = 0.2f),
                                    radius = 2.5.dp.toPx(),
                                    center = Offset(size.width / 2, size.height - (d + 0.5f) * size.height / 8)
                                )
                            }
                        }
                    }
                }
            }
        }
        snapshot.topTrack?.let { t ->
            item {
                Tile(onClick = { onPlayTopTrack(t) }) {
                    Text("Most played · ${snapshot.topTrackPlays} spins  ▶", color = muted)
                    Text(t.title, fontFamily = GeistFontFamily, fontSize = 28.sp, color = ink, maxLines = 2)
                }
            }
        }
        if (snapshot.topArtists.isNotEmpty()) item {
            Tile {
                Text("Top artists on NChord", color = muted)
                snapshot.topArtists.take(5).forEach { a ->
                    Box(Modifier.fillMaxWidth().clickable { onOpenArtist(a.name) }) { Line(a.name) }
                }
            }
        }
        item {
            Tile(onClick = { refresh++ }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val blink by rememberInfiniteTransition(label = "live").animateFloat(
                        1f, 0.2f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "dot"
                    )
                    Canvas(Modifier.size(8.dp)) { drawCircle(Red, alpha = if (live?.nowPlaying != null) blink else 0.3f) }
                    Text("  Spotify · tap to refresh", color = muted)
                }
                val s = live
                if (s == null) Line(if (loaded) "Connect Spotify to see live stats" else "Loading…")
                else {
                    Line(s.nowPlaying ?: "Nothing playing right now")
                    s.device?.let { Line("on $it", muted) }
                    listOf("Top artists" to s.topArtists, "Top tracks" to s.topTracks, "Recently played" to s.recent)
                        .forEach { (title, rows) ->
                            Text(title, fontFamily = GeistFontFamily, fontSize = 22.sp, color = ink, modifier = Modifier.padding(top = 16.dp))
                            if (rows.isEmpty()) Line("Unavailable. Reconnect Spotify to grant access.", muted)
                            rows.forEach { Line(it) }
                        }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(Modifier.weight(1f), onOpenEqualizer) { Text("Equalizer", color = ink) }
                Tile(Modifier.weight(1f), { sheet = true }) { Text("Scrobblers", color = ink) }
                Tile(Modifier.weight(1f), onSyncScrobblerNow) { Text("Sync now", color = Red) }
            }
        }
    }
}
