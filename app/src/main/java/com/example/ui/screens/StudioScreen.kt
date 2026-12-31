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
    val soft = spring<Float>(dampingRatio = 0.8f, stiffness = 90f)
    val sweep by animateFloatAsState(if (shown) 1f else 0f, soft, label = "sweep")
    val playhead by animateFloatAsState((hour + 0.5f) / 24f, spring(stiffness = 300f), label = "head")
    val spin = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        while (isPlaying) spin.animateTo(spin.value + 360f, tween(6000, easing = LinearEasing))
    }
    val haptic = LocalHapticFeedback.current
    val ink = MaterialTheme.colorScheme.onBackground
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val card = MaterialTheme.colorScheme.surfaceVariant
    fun pick(x: Float, width: Int) {
        val h = (x / width * 24).toInt().coerceIn(0, 23)
        if (h != hour) { hour = h; haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    @Composable
    fun Dot(text: String, size: Int = 30, color: Color = ink) =
        Text(text, fontFamily = NdotFontFamily, fontSize = size.sp, color = color, maxLines = 1)

    @Composable
    fun Widget(m: Modifier, name: String, value: String, art: DrawScope.() -> Unit) =
        Column(m.aspectRatio(1f).clip(RoundedCornerShape(22.dp)).background(card).padding(14.dp)) {
            Text(name, color = ink, fontSize = 13.sp)
            Dot(value, 24)
            Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp), art)
        }

    @Composable
    fun Entry(title: String, sub: String, onClick: (() -> Unit)? = null) =
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(card)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (sub.isNotEmpty()) Text(sub, color = muted, fontSize = 12.sp)
            }
            if (onClick != null) Box(Modifier.size(32.dp).clip(CircleShape).background(ink), Alignment.Center) {
                Text("›", color = MaterialTheme.colorScheme.background, fontSize = 20.sp)
            }
        }

    @Composable
    fun Key(label: String, mark: Color, onClick: () -> Unit) =
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(58.dp).clip(CircleShape).background(card).clickable(onClick = onClick), Alignment.Center) {
                Canvas(Modifier.size(10.dp)) { drawCircle(mark) }
            }
            Text(label, color = muted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }

    Column(modifier.fillMaxSize().testTag("studio_telemetry_list")) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { Text("Studio", fontFamily = GeistFontFamily, fontSize = 30.sp, color = ink) }
            if (tab == 0) {
                item {
                    Canvas(
                        Modifier.fillMaxWidth().height(130.dp)
                            .pointerInput(Unit) { detectTapGestures { pick(it.x, size.width) } }
                            .pointerInput(Unit) { detectHorizontalDragGestures { c, _ -> pick(c.position.x, size.width) } }
                    ) {
                        val max = snapshot.hourlyPlayCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                        repeat(96) { i ->
                            val level = snapshot.hourlyPlayCounts.getOrElse(i / 4) { 0 }.toFloat() / max
                            val half = (2.dp.toPx() + level * size.height * 0.42f * (0.55f + 0.45f * abs(sin(i * 1.7f)))) * sweep
                            val x = (i + 0.5f) * size.width / 96
                            drawLine(ink.copy(alpha = if (i / 4 == hour) 1f else 0.4f), Offset(x, center.y - half), Offset(x, center.y + half), 2.dp.toPx(), StrokeCap.Round)
                        }
                        val px = playhead * size.width
                        drawLine(Red, Offset(px, 0f), Offset(px, size.height), 1.5.dp.toPx())
                        drawCircle(Red, 4.dp.toPx(), Offset(px, 4.dp.toPx()))
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Dot("%02d:00".format(hour), 44)
                        Text("${snapshot.hourlyPlayCounts.getOrElse(hour) { 0 }} plays in this hour", color = muted)
                        Box(Modifier.padding(top = 20.dp).size(250.dp), Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2
                                drawCircle(muted, r - 1.dp.toPx(), style = Stroke(1.dp.toPx()))
                                repeat(60) { t ->
                                    val a = Math.toRadians(t * 6.0 + spin.value)
                                    val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                                    val major = t % 20 == 0
                                    drawLine(if (major) ink else muted.copy(alpha = 0.4f), center + dir * (r * if (major) 0.76f else 0.86f), center + dir * (r * 0.93f), (if (major) 3 else 1).dp.toPx())
                                }
                                drawCircle(muted.copy(alpha = 0.5f), r * 0.46f, style = Stroke(1.dp.toPx()))
                            }
                            Box(
                                Modifier.size(84.dp).clip(CircleShape).background(Red)
                                    .clickable { snapshot.topTrack?.let(onPlayTopTrack) },
                                Alignment.Center
                            ) { Text("▶", color = Color.White, fontSize = 26.sp) }
                        }
                        Text(snapshot.topTrack?.title ?: "Play something to start the tape", color = muted, maxLines = 1, modifier = Modifier.padding(top = 10.dp))
                    }
                }
            }
            if (tab == 1) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Widget(Modifier.weight(1f), "Listened", "${snapshot.totalMinutes}m") {
                            val r = size.minDimension / 2
                            repeat(41) { t ->
                                val a = Math.toRadians(150.0 + t * 6)
                                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                                val on = t <= 40 * sweep * (snapshot.totalMinutes % 600) / 600f
                                drawLine(if (on) Red else muted.copy(alpha = 0.4f), center + dir * (r * 0.75f), center + dir * r, 2.dp.toPx())
                            }
                        }
                        Widget(Modifier.weight(1f), "Artists", "${snapshot.uniqueArtistsCount}") {
                            repeat(50) { i ->
                                drawCircle(
                                    if (i < snapshot.uniqueArtistsCount * sweep) ink else muted.copy(alpha = 0.25f), 3.dp.toPx(),
                                    Offset((i % 10 + 0.5f) * size.width / 10, (i / 10 + 0.5f) * size.height / 5)
                                )
                            }
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Widget(Modifier.weight(1f), "Streak", "${snapshot.streakDays}d") {
                            val w = size.width * 0.55f
                            val step = size.height / 8
                            repeat(7) { i ->
                                val on = 6 - i < snapshot.streakDays * sweep
                                drawOval(if (on) ink else muted.copy(alpha = 0.4f), Offset((size.width - w) / 2, i * step), androidx.compose.ui.geometry.Size(w, step * 1.8f), style = Stroke(1.5.dp.toPx()))
                            }
                        }
                        Widget(Modifier.weight(1f), "After dark", "${snapshot.nightSharePercent}%") {
                            val path = Path().apply {
                                moveTo(0f, size.height)
                                cubicTo(size.width * 0.3f, size.height, size.width * 0.3f, 0f, size.width / 2, 0f)
                                cubicTo(size.width * 0.7f, 0f, size.width * 0.7f, size.height, size.width, size.height)
                            }
                            drawPath(path, muted, style = Stroke(1.5.dp.toPx()))
                            val t = snapshot.nightSharePercent / 100f * sweep
                            drawCircle(Red, 5.dp.toPx(), Offset(t * size.width, size.height * (1f - sin(t * 3.14159f))))
                        }
                    }
                }
                item { Text("Most replayed artists", fontFamily = GeistFontFamily, fontSize = 20.sp, color = ink, modifier = Modifier.padding(top = 12.dp)) }
                items(snapshot.topArtists.take(6).size) { i ->
                    val a = snapshot.topArtists[i]
                    Entry(a.name, "${a.playCount} plays · ${a.minutes} min") { onOpenArtist(a.name) }
                }
            }
            if (tab == 2) {
                val s = live
                item {
                    Entry(
                        if (s == null) (if (loaded) "Connect Spotify to see live stats" else "Loading…") else s.nowPlaying ?: "Nothing playing right now",
                        s?.device ?: "Spotify · tap to refresh"
                    ) { refresh++ }
                }
                if (s != null) listOf("Top artists" to s.topArtists, "Top tracks" to s.topTracks, "Recently played" to s.recent).forEach { (name, rows) ->
                    item { Text(name, fontFamily = GeistFontFamily, fontSize = 20.sp, color = ink, modifier = Modifier.padding(top = 12.dp)) }
                    if (rows.isEmpty()) item { Entry("Unavailable", "Reconnect Spotify to grant access") }
                    items(rows.size) { Entry(rows[it], "") }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceEvenly) {
                    Key("Equalizer", ink, onOpenEqualizer)
                    Key("Scrobblers", muted) { sheet = true }
                    Key("Sync", Red, onSyncScrobblerNow)
                }
            }
        }
        // Camera-style mode dial, lifted clear of the app's navigation bar.
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 110.dp), Arrangement.Center) {
            listOf("DECK", "DATA", "SPOTIFY").forEachIndexed { i, name ->
                val tint by animateColorAsState(if (tab == i) Red else muted, tween(220, easing = com.example.ui.theme.SoftEase), label = "mode")
                Text(name, color = tint, fontFamily = GeistFontFamily, fontSize = 13.sp,
                    modifier = Modifier.clip(CircleShape).clickable { tab = i }.padding(horizontal = 18.dp, vertical = 8.dp))
            }
        }
    }
}
