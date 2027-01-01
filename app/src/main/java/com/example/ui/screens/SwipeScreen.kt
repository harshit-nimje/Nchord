package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import com.example.R
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.example.data.model.TrackItem
import com.example.data.remote.PreviewCard
import com.example.domain.SwipeModel
import com.example.domain.UserTasteProfile
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.NdotFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val Red = Color(0xFFD71921)
private val Amber = Color(0xFFFFC700)
private val Surface = Color(0xFF141416)
private val Edge = Color(0x24FFFFFF)
private val Muted = Color(0xFFBDBDBD)

/** Dot-matrix display text: the taste value, the Stats word and the swipe verdict. */
@Composable
private fun Dot(text: String, size: Int, color: Color = Color.White, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontFamily = NdotFontFamily, fontSize = size.sp, fontWeight = FontWeight.Bold)

/** Ordinary text: every descriptive line stays in the body face for readability. */
@Composable
private fun Body(text: String, size: Int, color: Color = Color.White, weight: FontWeight = FontWeight.Normal, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontFamily = GeistFontFamily, fontSize = size.sp, fontWeight = weight, maxLines = 2, overflow = TextOverflow.Ellipsis)

@Composable
fun SwipeScreen(
    deck: List<PreviewCard>,
    onEnter: () -> Unit,
    onLoad: () -> Unit,
    onShow: () -> Unit,
    onSwipe: (PreviewCard, Boolean?) -> Unit,
    onToggle: () -> Unit,
    playback: () -> Pair<Float, Boolean>,
    onPause: () -> Unit,
    onUndo: () -> Unit,
    onShuffle: () -> Unit,
    onLeave: () -> Unit,
    stats: () -> SwipeModel.Stats,
    taste: com.example.ui.NothingChordViewModel.TasteMeter,
    match: (TrackItem) -> SwipeModel.Match,
    profile: UserTasteProfile,
    modifier: Modifier = Modifier,
    onQueue: (PreviewCard) -> Unit = {},
    onLyrics: (PreviewCard) -> Unit = {},
    lyrics: com.example.data.remote.SwipeLyrics? = null,
    position: () -> Long = { 0L }
) {
    var showStats by remember { mutableStateOf(false) }
    val pull = remember { mutableFloatStateOf(0f) }
    val top = deck.firstOrNull()
    LaunchedEffect(Unit) { onEnter() }
    LaunchedEffect(deck.take(3).map { it.track.id }, showStats) {
        pull.floatValue = 0f
        if (!showStats) onShow()
    }
    DisposableEffect(Unit) { onDispose(onLeave) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onPause() }
    Column(
        modifier.background(Color.Black).statusBarsPadding()
            // 88dp clears the floating dock and leaves the same 16dp as above the pill.
            .padding(horizontal = 18.dp).navigationBarsPadding().padding(top = 12.dp, bottom = 88.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (showStats) Dot("Stats", 30) else TasteReadout(taste)
            PillButton(if (showStats) "Deck" else "Stats") {
                showStats = !showStats
                if (showStats) onPause()
            }
        }
        Spacer(Modifier.height(12.dp))
        Crossfade(showStats, Modifier.weight(1f), label = "page") { statsPage ->
            if (statsPage) StatsPage(remember { stats() })
            else Column(Modifier.fillMaxSize()) {
                // Room underneath for the edges of the cards behind to peek out.
                Box(Modifier.weight(1f).fillMaxWidth().padding(bottom = 22.dp)) {
                    if (top == null) {
                        Body("Loading… tap to retry", 14, Color.Gray, modifier = Modifier.align(Alignment.Center).clickable(onClick = onLoad))
                    }
                    deck.take(4).withIndex().reversed().forEach { (depth, card) ->
                        key(card.track.id) {
                            // Rescored after every swipe or library change.
                            val score = remember(taste.swipes, profile) { match(card.track) }
                            SwipeCard(
                                card, score, depth, pull, onSwipe, onToggle, playback,
                                onQueue, onLyrics, lyrics?.takeIf { it.id == card.track.id }, position
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                BottomBar(onUndo = onUndo, onShuffle = onShuffle, modifier = Modifier.align(Alignment.CenterHorizontally))
            }
        }
    }
}

/** Text whose box hugs the glyphs, so stacked lines sit tight together. */
@Composable
private fun Tight(text: String, size: Int, font: FontFamily, color: Color, weight: FontWeight = FontWeight.Normal) =
    Text(
        text, color = color, fontFamily = font, fontSize = size.sp, fontWeight = weight, maxLines = 1,
        style = TextStyle(
            lineHeight = size.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
        )
    )

/** The value sits right on top of its caption, both flush with the left edge. */
@Composable
private fun TasteReadout(t: com.example.ui.NothingChordViewModel.TasteMeter) {
    val shown by animateFloatAsState(t.value, spring(stiffness = 120f), label = "taste")
    val step = (t.delta * 100).let { kotlin.math.round(it).toInt() }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tight("${(shown * 100).toInt()}%", 36, NdotFontFamily, Color.White, FontWeight.Bold)
            if (step != 0) Tight(
                if (step > 0) "▲$step" else "▼${-step}", 13, GeistFontFamily,
                if (step > 0) Color.White else Red, FontWeight.SemiBold
            )
        }
        Tight("Taste confidence · ${t.swipes} swipes", 12, GeistFontFamily, Color.Gray)
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Dot(
        label, 13,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Surface)
            .border(1.dp, Edge, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

/** Undo and shuffle share one pill, split by a hairline. */
@Composable
private fun BottomBar(onUndo: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier.height(56.dp).clip(shape).background(Surface).border(1.dp, Edge, shape),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PillHalf(R.drawable.ic_undo, "Undo last swipe", onUndo)
        Box(Modifier.width(1.dp).height(24.dp).background(Edge))
        PillHalf(R.drawable.ic_shuffle, "Shuffle deck", onShuffle)
    }
}

@Composable
private fun PillHalf(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.width(80.dp).fillMaxHeight().clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), label, Modifier.size(24.dp), tint = Color(0xFFEDEDED))
    }
}

@Composable
private fun SwipeCard(
    card: PreviewCard,
    score: SwipeModel.Match,
    depth: Int,
    pull: MutableFloatState,
    onSwipe: (PreviewCard, Boolean?) -> Unit,
    onToggle: () -> Unit,
    playback: () -> Pair<Float, Boolean>,
    onQueue: (PreviewCard) -> Unit,
    onLyrics: (PreviewCard) -> Unit,
    lyrics: com.example.data.remote.SwipeLyrics?,
    position: () -> Long
) {
    val track = card.track
    var now by remember { mutableStateOf(0f to false) }
    LaunchedEffect(depth) {
        while (depth == 0) { now = playback(); delay(100) }
    }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val enter = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(28.dp)
    var width by remember { mutableFloatStateOf(1000f) }
    var height by remember { mutableFloatStateOf(1600f) }
    var spin by remember { mutableFloatStateOf(1f) }
    // Cards behind rise as the top card is pulled away.
    val level by animateFloatAsState(
        if (depth == 0) 0f else depth - pull.floatValue, spring(dampingRatio = 0.7f, stiffness = 300f), label = "level"
    )
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 120f)) }

    suspend fun fly(liked: Boolean?, velocity: Offset, queue: Boolean = false) {
        val target = if (queue) Offset(offset.value.x, -height * 1.4f) else when (liked) {
            true -> Offset(width * 1.6f, offset.value.y)
            false -> Offset(-width * 1.6f, offset.value.y)
            null -> Offset(offset.value.x, height * 1.4f)
        }
        offset.animateTo(target, spring(stiffness = 180f, visibilityThreshold = Offset(8f, 8f)), velocity)
        if (queue) onQueue(card) else onSwipe(card, liked)
    }
    val drag = if (depth != 0) Modifier else Modifier.pointerInput(track.id) {
        detectTapGestures { onLyrics(card) }
    }.pointerInput(track.id) {
        width = size.width.toFloat()
        height = size.height.toFloat()
        var pos = Offset.Zero
        var armed = false
        val tracker = VelocityTracker()
        detectDragGestures(
            onDragStart = {
                pos = offset.value
                tracker.resetTracking()
                // Grab low and the card tilts the other way, like paper.
                spin = if (it.y > height / 2) -1f else 1f
            },
            onDragCancel = { scope.launch { offset.animateTo(Offset.Zero, spring()) }; pull.floatValue = 0f },
            onDragEnd = {
                val v = tracker.calculateVelocity()
                // Project the fling a little forward so a quick flick counts.
                val x = pos.x + v.x * 0.15f
                val y = pos.y + v.y * 0.15f
                val side = abs(x) > width * 0.4f && abs(x) > abs(y)
                val down = !side && y > height * 0.22f
                val up = !side && y < -height * 0.22f
                scope.launch {
                    if (up) fly(true, Offset(v.x, v.y), queue = true)
                    else if (side || down) fly(if (down) null else x > 0f, Offset(v.x, v.y))
                    else {
                        pull.floatValue = 0f
                        offset.animateTo(Offset.Zero, spring(dampingRatio = 0.55f, stiffness = 260f), Offset(v.x, v.y))
                    }
                }
            }
        ) { change, delta ->
            change.consume()
            pos += delta
            tracker.addPosition(change.uptimeMillis, pos)
            val p = (maxOf(abs(pos.x) / (width * 0.4f), abs(pos.y) / (height * 0.22f))).coerceIn(0f, 1f)
            pull.floatValue = p
            if ((p >= 1f) != armed) {
                armed = p >= 1f
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            scope.launch { offset.snapTo(pos) }
        }
    }
    Box(
        Modifier.fillMaxSize().then(drag).graphicsLayer {
            translationX = offset.value.x
            // Back cards shrink towards their bottom edge and step down, so their edges show.
            val back = level.coerceIn(0f, 1f)
            transformOrigin = TransformOrigin(0.5f, 0.5f + 0.5f * back)
            translationY = offset.value.y + level * 11.dp.toPx() + (1f - enter.value) * 60.dp.toPx()
            rotationZ = offset.value.x / width * 12f * spin
            rotationY = offset.value.x / width * 8f
            cameraDistance = 14f * density
            val scale = 1f - level * 0.06f
            scaleX = scale
            scaleY = scale
            alpha = enter.value.coerceIn(0f, 1f) * (3f - level).coerceIn(0f, 1f)
        }.shadow(20.dp, shape).clip(shape).background(Color(0xFF0D0D0D)).border(1.dp, Color(0x33FFFFFF), shape)
    ) {
        AsyncImage(track.artworkUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.78f),
                    0.32f to Color.Black.copy(alpha = 0.18f),
                    0.55f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.92f)
                )
            )
        )
        DotWave(Modifier.fillMaxWidth().height(180.dp))
        Column(Modifier.align(Alignment.TopStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Tight("${score.percent}%", 42, NdotFontFamily, Color.White, FontWeight.Bold)
            Tight(if (score.known) "Taste match" else "New artist", 12, GeistFontFamily, Color(0xFFD0D0D0))
        }
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Body("More like ${track.artist}", 11, Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp))
            Spacer(Modifier.height(10.dp))
            Text(track.title, color = Color.White, fontFamily = GeistFontFamily, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Body(track.artist, 15, Muted)
            if (depth == 0) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Body(if (now.second) "Pause" else "Play", 12, Muted)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF))) {
                        Box(Modifier.fillMaxWidth(now.first.coerceIn(0f, 1f)).fillMaxHeight().background(Red))
                    }
                }
            }
        }
        if (depth == 0 && lyrics != null) LyricsOverlay(lyrics, position)
        VerdictOverlay { verdictFor(offset.value, width, height) }
        // Cards underneath are flat grey, which lets their edges read against the black page.
        if (depth > 0) Box(
            Modifier.matchParentSize().graphicsLayer { alpha = level.coerceIn(0f, 1f) * 0.9f }
                .background(if (depth == 1) Color(0xFF2E2E33) else Color(0xFF1D1D21))
        )
    }
}

/** A rippling field of dots that fades into the cover. */
@Composable
private fun DotWave(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val step = 12.dp.toPx()
        val cols = (size.width / step).toInt()
        val rows = (size.height / step).toInt()
        for (j in 0 until rows) for (i in 0 until cols) {
            val wave = sin(i * 0.55f + j * 0.32f)
            val fade = 1f - j.toFloat() / rows
            val a = (fade * fade * (0.42f + 0.32f * wave)).coerceIn(0f, 1f)
            if (a > 0.02f) drawCircle(Color.White.copy(alpha = a), step * (0.15f + 0.045f * wave), Offset((i + 0.5f) * step, (j + 0.5f) * step))
        }
    }
}

/** Four lines of the hook. One size for all, so nothing re-wraps as the highlight moves. */
@Composable
private fun BoxScope.LyricsOverlay(lyrics: com.example.data.remote.SwipeLyrics, position: () -> Long) {
    var at by remember { mutableStateOf(0L) }
    LaunchedEffect(lyrics) {
        while (true) { at = position(); delay(100) }
    }
    val active = if (lyrics.synced) lyrics.lines.indexOfLast { it.timestampMs <= at + 150L } else -1
    val from = (active - 1).coerceAtLeast(0)
    Column(
        Modifier.matchParentSize().padding(bottom = 64.dp).background(Color.Black.copy(alpha = 0.82f)).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        lyrics.lines.drop(from).take(4).forEachIndexed { i, line ->
            Text(
                line.text.ifBlank { "♪" },
                color = if (from + i == active) Color.White else Color.White.copy(alpha = 0.38f),
                fontFamily = com.example.ui.theme.LyricsFontFamily,
                fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp
            )
        }
        if (lyrics.loading) Body("Syncing…", 12, Color.Gray)
        else if (lyrics.lines.isEmpty()) Body("No synced lyrics for this one", 14, Color.Gray)
        else if (!lyrics.synced) Body("Couldn't sync", 12, Color.Gray)
    }
}

private enum class Verdict(val label: String, val tint: Color, val glyph: List<String>) {
    QUEUE("QUEUE", Color(0xFFF5F5F7), listOf(
        "....#....", "...###...", "..#####..", ".##.#.##.", "##..#..##", "....#....", "....#....", "....#....")),
    LIKE("LIKE", Red, listOf(
        ".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#....")),
    NOPE("NOPE", Color(0xFFF5F5F7), listOf(
        "##.....##", "###...###", ".###.###.", "..#####..", "...###...", "..#####..", ".###.###.", "###...###", "##.....##")),
    MID("MID", Amber, listOf(
        "....#....", "....#....", "....#....", "....#....", "##..#..##", ".##.#.##.", "..#####..", "...###...", "....#...."))
}

/** The verdict a drag is heading for, and how far along it is (1 = releasing commits). */
private fun verdictFor(o: Offset, width: Float, height: Float): Pair<Verdict, Float> {
    val x = abs(o.x) / (width * 0.4f)
    val y = o.y / (height * 0.22f)
    // Same side-vs-down rule as the release, so the overlay never promises a different verdict.
    val down = y > 0.25f && y > x
    val up = -y > 0.25f && -y > x
    return when {
        up -> Verdict.QUEUE to -y
        down -> Verdict.MID to y
        o.x < 0f -> Verdict.NOPE to x
        else -> Verdict.LIKE to x
    }
}

@Composable
private fun BoxScope.VerdictOverlay(read: () -> Pair<Verdict, Float>) {
    val verdict by remember { derivedStateOf { read().first } }
    val armed by remember { derivedStateOf { read().second >= 1f } }
    val pop by animateFloatAsState(if (armed) 1.06f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "pop")
    Box(Modifier.matchParentSize().graphicsLayer { alpha = (read().second * 1.4f).coerceIn(0f, 1f) }) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(92.dp).graphicsLayer { scaleX = pop; scaleY = pop }) {
                val rows = verdict.glyph
                val cell = size.width / rows[0].length
                val top = (size.height - rows.size * cell) / 2f
                rows.forEachIndexed { j, row ->
                    row.forEachIndexed { i, c ->
                        if (c == '#') drawCircle(verdict.tint, cell * 0.36f, Offset((i + 0.5f) * cell, top + (j + 0.5f) * cell))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Dot(verdict.label, 18, verdict.tint)
        }
    }
}

@Composable
private fun StatsPage(s: SwipeModel.Stats) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 60f)) }
    val total = s.likes + s.mids + s.hates
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        Verdicts(s, total) { grow.value }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tile("${(s.confidence * 100).toInt()}%", "Confidence", confidenceNote(s.confidence, total), Modifier.weight(1f))
            Tile("${s.heard}", "Songs shown", s.bestMinutes?.let { "Sweet spot: $it–${it + 1} min" } ?: "Length still open", Modifier.weight(1f))
        }
        Section("When you like things") { DayParts(s.dayParts) { grow.value } }
        Section("Genres") { Ranking(s.genres, "Swipe a few more to find your genres") { grow.value } }
        Section("Artists") {
            var recent by remember { mutableStateOf(false) }
            Segments(listOf("All time", "Right now"), if (recent) 1 else 0) { recent = it == 1 }
            Ranking(if (recent) s.phaseNow else s.allTime, "Like a song to start this list") { grow.value }
        }
        if (s.decades.isNotEmpty()) Section("Eras") { Ranking(s.decades, "") { grow.value } }
        if (s.avoided.isNotEmpty()) Section("Steering away from") {
            Body(s.avoided.joinToString("  ·  ") { titled(it) }, 14, Muted)
        }
    }
}

private fun titled(name: String) = name.split(" ").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

private fun confidenceNote(value: Float, swipes: Int) = when {
    swipes < 10 -> "Still learning you"
    value >= 0.7f -> "Calls you well"
    value >= 0.5f -> "Getting warmer"
    else -> "You keep surprising it"
}

/** The headline: how many swipes, and how they split. */
@Composable
private fun Verdicts(s: SwipeModel.Stats, total: Int, grow: () -> Float) {
    val parts = listOf(Triple("Liked", s.likes, Red), Triple("Mid", s.mids, Amber), Triple("Nope", s.hates, Color(0xFF6B6B70)))
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Tight("${(total * grow()).toInt()}", 64, NdotFontFamily, Color.White, FontWeight.Bold)
            Tight(if (total == 1) "swipe" else "swipes", 14, GeistFontFamily, Color.Gray)
        }
        Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)).background(Surface), Arrangement.spacedBy(2.dp)) {
            parts.forEach { (_, n, tint) ->
                if (n > 0) Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(tint))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            parts.forEach { (label, n, tint) ->
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(tint, CircleShape))
                    Spacer(Modifier.width(8.dp))
                    Body("$label $n", 13, weight = FontWeight.SemiBold)
                    if (total > 0) Body("  ${n * 100 / total}%", 12, Color.Gray)
                }
            }
        }
    }
}

@Composable
private fun Tile(value: String, label: String, note: String, modifier: Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier.clip(shape).background(Surface).border(1.dp, Edge, shape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Tight(value, 30, NdotFontFamily, Color.White, FontWeight.Bold)
        Tight(label, 13, GeistFontFamily, Color.White, FontWeight.SemiBold)
        Tight(note, 11, GeistFontFamily, Color.Gray)
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(Edge))
        Body(title, 16, weight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        content()
    }
}

/** Four columns of stacked dots, one per part of the day; the strongest is red. */
@Composable
private fun DayParts(values: List<Float>, grow: () -> Float) {
    val max = values.maxOrNull() ?: 0f
    val labels = listOf("Night" to "0–6", "Morning" to "6–12", "Afternoon" to "12–18", "Evening" to "18–24")
    Row(Modifier.fillMaxWidth()) {
        labels.forEachIndexed { i, (name, hours) ->
            val share = if (max > 0f) values[i] / max else 0f
            val best = max > 0f && values[i] == max
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.size(width = 30.dp, height = 70.dp)) {
                    val step = 10.dp.toPx()
                    val lit = (share * grow() * 7).let { kotlin.math.ceil(it).toInt() }
                    for (row in 0 until 7) for (col in 0 until 3) {
                        val on = row < lit
                        drawCircle(
                            if (!on) Color(0x24FFFFFF) else if (best) Red else Color.White,
                            3.dp.toPx(), Offset((col + 0.5f) * step, size.height - (row + 0.5f) * step)
                        )
                    }
                }
                Tight(name, 12, GeistFontFamily, if (best) Color.White else Muted, if (best) FontWeight.SemiBold else FontWeight.Normal)
                Tight(hours, 11, GeistFontFamily, Color.Gray)
            }
        }
    }
}

@Composable
private fun Ranking(rows: List<Pair<String, Float>>, empty: String, grow: () -> Float) {
    if (rows.isEmpty()) {
        Body(empty, 13, Color.Gray)
        return
    }
    val max = rows.maxOf { it.second }
    rows.forEachIndexed { i, (name, value) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(30.dp)) { Tight("${i + 1}", 16, NdotFontFamily, if (i == 0) Red else Color.Gray, FontWeight.Bold) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Body(titled(name), 14, modifier = Modifier.weight(1f))
                    // Strength relative to your number one.
                    Body("${(value / max * 100).toInt()}", 12, Color.Gray)
                }
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)).background(Surface)) {
                    Box(
                        Modifier.fillMaxWidth((value / max * grow()).coerceIn(0.02f, 1f)).fillMaxHeight()
                            .background(if (i == 0) Red else Color.White)
                    )
                }
            }
        }
    }
}

@Composable
private fun Segments(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Surface).padding(3.dp)) {
        labels.forEachIndexed { i, label ->
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (i == selected) Color.White else Color.Transparent)
                    .clickable { onSelect(i) }.padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Body(label, 12, if (i == selected) Color.Black else Muted, FontWeight.SemiBold) }
        }
    }
}
