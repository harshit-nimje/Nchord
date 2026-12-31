package com.example.ui.screens

import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.lazy.items
import kotlin.math.abs
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt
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
    var tab by rememberSaveable { mutableIntStateOf(0) }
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
    val grow by animateFloatAsState(if (shown) 1f else 0f, tween(900), label = "grow")
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val shades = listOf(Red, ink, ink.copy(alpha = 0.65f), ink.copy(alpha = 0.4f), ink.copy(alpha = 0.22f))
    val artists = snapshot.topArtists.take(5)

    @Composable
    fun Panel(title: String, body: @Composable ColumnScope.() -> Unit) =
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(ink.copy(alpha = 0.05f)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, fontFamily = GeistFontFamily, fontSize = 17.sp, color = ink)
            body()
        }

    @Composable
    fun Bar(label: String, value: String, fraction: Float, color: Color, onClick: () -> Unit = {}) =
        Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
            Row {
                Text(label, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(value, color = muted)
            }
            Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp)) {
                val dots = 32
                repeat(dots) { d ->
                    drawCircle(if (d < fraction * dots * grow) color else muted.copy(alpha = 0.18f), size.height / 2.4f, Offset((d + 0.5f) * size.width / dots, size.height / 2))
                }
            }
        }

    LazyColumn(
        modifier.fillMaxSize().testTag("studio_telemetry_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Text("Studio", fontFamily = GeistFontFamily, fontSize = 30.sp, color = ink) }
        item {
            Panel("Who you played") {
                Box(Modifier.fillMaxWidth().height(220.dp), Alignment.Center) {
                    Canvas(Modifier.size(210.dp)) {
                        val total = snapshot.totalPlays.coerceAtLeast(artists.sumOf { it.playCount }).coerceAtLeast(1)
                        val ring = Stroke(22.dp.toPx())
                        drawArc(muted.copy(alpha = 0.15f), 0f, 360f, false, style = ring)
                        var start = -90f
                        artists.forEachIndexed { i, a ->
                            val span = 360f * a.playCount / total * grow
                            drawArc(shades[i], start, (span - 2f).coerceAtLeast(0f), false, style = ring)
                            start += span
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${snapshot.totalMinutes}", fontFamily = NdotFontFamily, fontSize = 40.sp, color = ink)
                        Text("minutes", color = muted)
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    listOf("plays" to snapshot.totalPlays, "artists" to snapshot.uniqueArtistsCount, "day streak" to snapshot.streakDays).forEach { (n, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$v", fontFamily = NdotFontFamily, fontSize = 26.sp, color = ink)
                            Text(n, color = muted, fontSize = 12.sp)
                        }
                    }
                }
                val max = artists.maxOfOrNull { it.playCount }?.coerceAtLeast(1) ?: 1
                artists.forEachIndexed { i, a -> Bar(a.name, "${a.playCount}", a.playCount.toFloat() / max, shades[i]) { onOpenArtist(a.name) } }
            }
        }
        item {
            Panel("Your 24 hours") {
                val max = snapshot.hourlyPlayCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                Canvas(
                    Modifier.fillMaxWidth().height(240.dp).pointerInput(Unit) {
                        detectTapGestures { p ->
                            val deg = Math.toDegrees(atan2(p.y - size.height / 2f, p.x - size.width / 2f).toDouble())
                            hour = (((deg + 450) % 360) / 15).toInt().coerceIn(0, 23)
                        }
                    }
                ) {
                    val r = size.minDimension / 2
                    repeat(24) { h ->
                        val len = r * (0.25f + 0.75f * snapshot.hourlyPlayCounts.getOrElse(h) { 0 } / max * grow)
                        drawArc(if (h == hour) Red else ink.copy(alpha = 0.55f), h * 15f - 90f + 1f, 13f, true, center - Offset(len, len), androidx.compose.ui.geometry.Size(len * 2, len * 2))
                    }
                }
                Text("%02d:00 · %d plays".format(hour, snapshot.hourlyPlayCounts.getOrElse(hour) { 0 }), color = muted)
            }
        }
        item {
            Panel("Listening shape") {
                val traits = listOf(
                    "Night" to snapshot.nightSharePercent, "Replay" to snapshot.replayLoyaltyPercent,
                    "Immersion" to snapshot.immersionScorePercent, "Offline" to snapshot.vaultAutonomyPercent,
                    "Routine" to snapshot.cadenceConsistencyPercent
                )
                Canvas(Modifier.fillMaxWidth().height(200.dp)) {
                    val r = size.minDimension / 2
                    fun web(scale: (Int) -> Float) = Path().apply {
                        traits.indices.forEach { i ->
                            val a = Math.toRadians(i * 72.0 - 90)
                            val p = center + Offset(cos(a).toFloat(), sin(a).toFloat()) * (r * scale(i))
                            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
                        }
                        close()
                    }
                    listOf(0.33f, 0.66f, 1f).forEach { ring -> drawPath(web { ring }, muted.copy(alpha = 0.3f), style = Stroke(1.dp.toPx())) }
                    val shape = web { traits[it].second.coerceIn(0, 100) / 100f * grow }
                    drawPath(shape, Red.copy(alpha = 0.25f))
                    drawPath(shape, Red, style = Stroke(2.dp.toPx()))
                }
                traits.forEach { (n, v) -> Bar(n, "$v%", v / 100f, ink) }
            }
        }
        snapshot.topTrack?.let { t ->
            item { Panel("On repeat") { Bar(t.title, "${snapshot.topTrackPlays} plays  ›", 1f, Red) { onPlayTopTrack(t) } } }
        }
        item {
            Panel("Spotify") {
                val sp = live
                Text(
                    if (sp == null) (if (loaded) "Connect Spotify to see live stats" else "Loading…") else sp.nowPlaying ?: "Nothing playing right now",
                    color = muted, modifier = Modifier.clickable { refresh++ }
                )
                if (sp != null) listOf("Top artists" to sp.topArtists, "Top tracks" to sp.topTracks).forEach { (name, rows) ->
                    Text(name, color = ink)
                    rows.forEachIndexed { i, row -> Bar(row, "#${i + 1}", 1f - i * 0.18f, shades[i.coerceAtMost(4)]) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                TextButton(onOpenEqualizer) { Text("Equalizer", color = ink) }
                TextButton({ sheet = true }) { Text("Scrobblers", color = ink) }
                TextButton(onSyncScrobblerNow) { Text("Sync", color = Red) }
            }
        }
    }
}
