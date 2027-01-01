package com.example.ui.screens

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SerifFontFamily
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
import com.example.domain.Play
import com.example.domain.dayStart
import com.example.domain.monthStart
import com.example.domain.spoken
import com.example.domain.studioStats
import androidx.compose.foundation.rememberScrollState
import kotlinx.coroutines.delay

private val Red = Color(0xFFD71921)

private val Eyebrow = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, letterSpacing = 2.sp)
private val Caption = TextStyle(fontFamily = MonoFontFamily, fontSize = 11.sp, lineHeight = 16.sp)
private val Serif = TextStyle(fontFamily = SerifFontFamily, fontSize = 28.sp, lineHeight = 32.sp)

/** Dot-matrix numerals, trimmed so the face's tall line box adds no dead space. */
private fun dots(size: Int) = TextStyle(
    fontFamily = NdotFontFamily, fontSize = size.sp, lineHeight = size.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
)

@Composable
private fun Pill(
    label: String, selected: Boolean, modifier: Modifier = Modifier,
    content: Color = MaterialTheme.colorScheme.onBackground, onClick: () -> Unit
) {
    val ink = MaterialTheme.colorScheme.onBackground
    Box(
        modifier.height(40.dp).clip(CircleShape).background(if (selected) ink else Color.Transparent)
            .clickable(onClick = onClick),
        Alignment.Center
    ) {
        Text(
            label.uppercase(), style = Caption, maxLines = 1,
            color = if (selected) MaterialTheme.colorScheme.background else content
        )
    }
}

@Composable
@Suppress("UNUSED_PARAMETER")
fun StudioScreen(
    loadSpotify: suspend (String) -> SpotifyLive?,
    history: List<com.example.data.local.ScrobbleEntity>,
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
    // 0 this week, 1 last 30 days, 2 this year, 3 all time; a picked month overrides these.
    var range by rememberSaveable { mutableIntStateOf(1) }
    var month by rememberSaveable { mutableStateOf<Long?>(null) }
    val now = remember(history) { System.currentTimeMillis() }
    val plays = remember(history) {
        history.map { Play(it.playedAt, if (it.listenedMs >= 0) it.listenedMs else it.durationMs, it.trackId, it.title, it.artist) }
    }
    val from = month ?: when (range) {
        0 -> dayStart(now) - 6 * 86_400_000L
        1 -> dayStart(now) - 29 * 86_400_000L
        2 -> java.util.Calendar.getInstance().run { timeInMillis = monthStart(now); set(java.util.Calendar.MONTH, 0); timeInMillis }
        else -> 0L
    }
    val until = month?.let { monthStart(it + 32 * 86_400_000L) } ?: Long.MAX_VALUE
    val stats = remember(plays, from, until) { studioStats(plays, from, until) }
    val months = remember(plays) {
        plays.groupBy { monthStart(it.at) }.map { (start, list) -> start to list.sumOf { it.ms } }.sortedByDescending { it.first }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun date(at: Long, pattern: String) = java.text.SimpleDateFormat(pattern, java.util.Locale.getDefault()).format(java.util.Date(at))
    val rangeName = month?.let { date(it, "MMMM yyyy") } ?: listOf("Last 7 days", "Last 30 days", "This year", "All time")[range]
    val spotifyRange = when { month != null || range <= 1 -> "short_term"; range == 2 -> "medium_term"; else -> "long_term" }
    // Polls only while Studio is on screen.
    LaunchedEffect(refresh, spotifyProfile, spotifyRange) {
        while (true) {
            live = loadSpotify(spotifyRange) ?: live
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
    val artists = stats.artists

    @Composable
    fun Panel(title: String, headline: String, body: @Composable ColumnScope.() -> Unit) =
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(ink.copy(alpha = 0.06f)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).background(Red, CircleShape))
                    Text(title.uppercase(), Modifier.padding(start = 8.dp), style = Eyebrow, color = muted)
                }
                Text(headline, style = Serif, color = ink)
            }
            body()
        }

    @Composable
    fun Bar(label: String, value: String, fraction: Float, color: Color, rank: Int? = null, onClick: () -> Unit = {}) =
        Row(Modifier.fillMaxWidth().clickable(onClick = onClick), verticalAlignment = Alignment.CenterVertically) {
            if (rank != null) Text(
                "$rank", Modifier.width(32.dp), style = Serif, fontStyle = FontStyle.Italic,
                color = if (rank == 1) Red else muted
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label, Modifier.weight(1f).padding(end = 12.dp), color = ink, fontFamily = GeistFontFamily,
                        fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    Text(value, style = Caption, color = muted)
                }
                Canvas(Modifier.fillMaxWidth().padding(top = 8.dp).height(3.dp)) {
                    val y = size.height / 2
                    fun line(end: Float, c: Color) = drawLine(c, Offset(y, y), Offset(end, y), size.height, StrokeCap.Round)
                    line(size.width - y, muted.copy(alpha = 0.18f))
                    if (fraction * grow > 0f) line((size.width * fraction * grow).coerceIn(y, size.width - y), color)
                }
            }
        }

    LazyColumn(
        modifier.fillMaxSize().testTag("studio_telemetry_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().clip(CircleShape).background(ink.copy(alpha = 0.06f)).padding(4.dp)) {
                    listOf("Week", "30 days", "Year", "All time").forEachIndexed { i, label ->
                        Pill(label, month == null && range == i, Modifier.weight(1f)) { range = i; month = null }
                    }
                }
                Text(
                    stats.first?.let { "${date(it, "d MMM yyyy")}  →  ${date(stats.last!!, "d MMM yyyy")}" }
                        ?: "Nothing played in this range yet",
                    Modifier.padding(horizontal = 8.dp), style = Caption, color = muted
                )
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Red).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(rangeName.uppercase(), style = Eyebrow, color = Color.White)
                val minutes = "${stats.ms / 60_000}"
                Column {
                    Text(
                        minutes, color = Color.White, maxLines = 1,
                        style = dots(if (minutes.length > 5) 56 else if (minutes.length > 4) 72 else 96)
                    )
                    Text("minutes with music", style = Serif, fontStyle = FontStyle.Italic, color = Color.White)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (stats.plays > 0) "${spoken(stats.ms)} across ${stats.activeDays} ${if (stats.activeDays == 1) "day" else "days"}" else "",
                        Modifier.weight(1f).padding(end = 12.dp), style = Caption, color = Color.White.copy(alpha = 0.85f)
                    )
                    Pill("Share", false, Modifier.width(88.dp).background(Color.Black.copy(alpha = 0.22f), CircleShape), content = Color.White) {
                        if (stats.plays > 0) runCatching { StudioShareCard.share(context, rangeName, stats) }
                            .onFailure { android.widget.Toast.makeText(context, "Could not make the image", android.widget.Toast.LENGTH_SHORT).show() }
                    }
                }
            }
        }
        if (months.isNotEmpty()) item {
            Panel("Month by month", "How it added up") {
                val max = months.maxOf { it.second }.coerceAtLeast(1)
                months.take(12).forEach { (start, ms) ->
                    Bar(date(start, "MMMM yyyy"), spoken(ms), ms.toFloat() / max, if (month == start) Red else ink) {
                        month = if (month == start) null else start
                    }
                }
            }
        }
        if (stats.plays > 0) item {
            Panel("In your words", "The short version") {
                val weekday = stats.favouriteWeekday?.let { java.text.DateFormatSymbols.getInstance().weekdays[it] }
                val peak = stats.hours.indices.maxByOrNull { stats.hours[it] } ?: 0
                val persona = when (peak) {
                    in 5..10 -> "You start the day with music"
                    in 11..16 -> "You are a daytime listener"
                    in 17..21 -> "Evenings are yours"
                    else -> "You are a night owl"
                }
                listOfNotNull(
                    "$persona: most songs begin around %02d:00.".format(peak),
                    weekday?.let { "${it}s get the most of you." },
                    stats.biggestDay?.let { "Your biggest day was ${date(it.first, "EEEE d MMMM")}, ${spoken(it.second)}." },
                    "Your longest sitting ran ${spoken(stats.longestSittingMs)}.",
                    if (stats.bestStreak > 1) "Best run: ${stats.bestStreak} days in a row." else null,
                    if (month != null || range < 3) "You met ${stats.newArtists} new ${if (stats.newArtists == 1) "artist" else "artists"}." else null
                ).forEachIndexed { i, line ->
                    if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.08f)))
                    Text(
                        line, style = Serif.copy(fontSize = 20.sp, lineHeight = 25.sp),
                        fontStyle = if (i == 0) FontStyle.Italic else FontStyle.Normal, color = ink
                    )
                }
            }
        }
        item {
            Panel("Artists", "Who you played") {
                Box(Modifier.fillMaxWidth().height(220.dp), Alignment.Center) {
                    Canvas(Modifier.size(210.dp)) {
                        val total = stats.ms.coerceAtLeast(1)
                        val ring = Stroke(22.dp.toPx(), cap = StrokeCap.Butt)
                        drawArc(muted.copy(alpha = 0.15f), 0f, 360f, false, style = ring)
                        var start = -90f
                        artists.forEachIndexed { i, a ->
                            val span = 360f * a.ms / total * grow
                            drawArc(shades[i], start, (span - 2f).coerceAtLeast(0f), false, style = ring)
                            start += span
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${stats.artistCount}", style = dots(48), color = ink)
                        Text("ARTISTS", style = Eyebrow, color = muted)
                    }
                }
                val max = artists.maxOfOrNull { it.ms }?.coerceAtLeast(1) ?: 1
                artists.forEachIndexed { i, a -> Bar(a.label, "${spoken(a.ms)} · ${a.plays}×", a.ms.toFloat() / max, shades[i], i + 1) { onOpenArtist(a.key) } }
            }
        }
        if (stats.tracks.isNotEmpty()) item {
            Panel("Songs", "On repeat") {
                val max = stats.tracks.maxOf { it.ms }.coerceAtLeast(1)
                stats.tracks.forEachIndexed { i, t ->
                    Bar(t.label, "${t.plays} plays", t.ms.toFloat() / max, shades[i], i + 1) {
                        history.firstOrNull { it.trackId == t.key }?.let { s ->
                            onPlayTopTrack(
                                TrackItem(
                                    id = s.trackId, title = s.title, artist = s.artist, album = s.album,
                                    artworkUrl = s.artworkUrl, audioStreamUrl = s.audioStreamUrl, durationMs = s.durationMs,
                                    sourceType = runCatching { AudioSourceType.valueOf(s.sourceTypeName) }.getOrDefault(AudioSourceType.YTM_ADFREE)
                                )
                            )
                        }
                    }
                }
            }
        }
        item {
            Panel("Your 24 hours", "When you listen") {
                val max = stats.hours.maxOrNull()?.coerceAtLeast(1) ?: 1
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
                        val len = r * (0.25f + 0.75f * stats.hours.getOrElse(h) { 0 } / max * grow)
                        drawArc(if (h == hour) Red else ink.copy(alpha = 0.55f), h * 15f - 90f + 1f, 13f, true, center - Offset(len, len), androidx.compose.ui.geometry.Size(len * 2, len * 2))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("%02d:00".format(hour), style = dots(32), color = ink)
                    Text("${stats.hours.getOrElse(hour) { 0 }} plays", Modifier.padding(start = 12.dp), style = Caption, color = muted)
                }
            }
        }
        item {
            Panel("All time", "Listening shape") {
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
        item {
            Panel("Spotify · " + mapOf("short_term" to "last 4 weeks", "medium_term" to "last 6 months", "long_term" to "about a year")[spotifyRange], "Over on Spotify") {
                val sp = live
                Text(
                    if (sp == null) (if (loaded) "Connect Spotify to see live stats" else "Loading…") else sp.nowPlaying ?: "Nothing playing right now",
                    style = Caption, color = muted, modifier = Modifier.clickable { refresh++ }
                )
                if (sp != null) listOf("Top artists" to sp.topArtists, "Top tracks" to sp.topTracks).forEach { (name, rows) ->
                    Text(name.uppercase(), style = Eyebrow, color = ink)
                    rows.forEachIndexed { i, row -> Bar(row, "", 1f - i * 0.18f, shades[i.coerceAtMost(4)], i + 1) }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(ink.copy(alpha = 0.06f)).padding(4.dp)) {
                Pill("Equalizer", false, Modifier.weight(1f), onClick = onOpenEqualizer)
                Pill("Scrobblers", false, Modifier.weight(1f)) { sheet = true }
                Pill("Sync", false, Modifier.weight(1f), content = Red, onClick = onSyncScrobblerNow)
            }
        }
    }
}
