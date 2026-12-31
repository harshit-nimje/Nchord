package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.data.model.TrackItem
import com.example.domain.SwipeModel
import com.example.domain.UserTasteProfile
import coil.compose.AsyncImage
import com.example.data.remote.PreviewCard
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.delay
import com.example.ui.theme.GeistFontFamily
import com.example.ui.theme.NdotFontFamily
import kotlin.math.abs
import kotlinx.coroutines.launch

private val Red = Color(0xFFD71921)

@Composable
private fun Dot(text: String, size: Int = 14, color: Color = Color.White, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontFamily = NdotFontFamily, fontSize = size.sp)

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
    modifier: Modifier = Modifier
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
    Column(modifier.background(Color.Black).statusBarsPadding().padding(20.dp).padding(bottom = 90.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (showStats) Dot("STATS", 34) else TasteReadout(taste)
            Row {
                if (!showStats) {
                    TextButton(onClick = onUndo) { Dot("↶", 26, Color.Gray) }
                    TextButton(onClick = onShuffle) { Dot("⤨", 26, Color.Gray) }
                }
                TextButton(onClick = { showStats = !showStats; if (showStats) onPause() }) {
                    Dot(if (showStats) "DECK" else "STATS", color = Color.Gray)
                }
            }
        }
        Crossfade(showStats, Modifier.weight(1f), label = "page") { statsPage ->
            if (statsPage) StatsPage(remember { stats() })
            else Box(Modifier.fillMaxSize().padding(vertical = 20.dp)) {
                if (top == null) TextButton(onClick = onLoad, modifier = Modifier.align(Alignment.Center)) { Dot("LOADING · TAP TO RETRY", 14, Color.Gray) }
                deck.take(3).withIndex().reversed().forEach { (depth, card) ->
                    key(card.track.id) {
                        // Rescored after every swipe or library change.
                        val score = remember(taste.swipes, profile) { match(card.track) }
                        SwipeCard(card, score, depth, pull, onSwipe, onToggle, playback)
                    }
                }
            }
        }
    }
}

@Composable
private fun TasteReadout(t: com.example.ui.NothingChordViewModel.TasteMeter) {
    val shown by animateFloatAsState(t.value, spring(stiffness = 120f), label = "taste")
    val step = (t.delta * 100).let { kotlin.math.round(it).toInt() }
    Column {
        Row(verticalAlignment = Alignment.Bottom) {
            Dot("${(shown * 100).toInt()}%", 34)
            if (step != 0) Dot(if (step > 0) " ▲$step" else " ▼${-step}", 14, if (step > 0) Color.White else Red)
        }
        Dot("TASTE LOCK · ${t.swipes} SWIPES", 11, Color.Gray)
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
    playback: () -> Pair<Float, Boolean>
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
    val shape = RoundedCornerShape(32.dp)
    var width by remember { mutableFloatStateOf(1000f) }
    var height by remember { mutableFloatStateOf(1600f) }
    var spin by remember { mutableFloatStateOf(1f) }
    // Cards behind rise as the top card is pulled away.
    val level by animateFloatAsState(
        if (depth == 0) 0f else depth - pull.floatValue, spring(dampingRatio = 0.7f, stiffness = 300f), label = "level"
    )
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 120f)) }

    suspend fun fly(liked: Boolean?, velocity: Offset) {
        val target = when (liked) {
            true -> Offset(width * 1.6f, offset.value.y)
            false -> Offset(-width * 1.6f, offset.value.y)
            null -> Offset(offset.value.x, -height * 1.4f)
        }
        offset.animateTo(target, spring(stiffness = 180f, visibilityThreshold = Offset(8f, 8f)), velocity)
        onSwipe(card, liked)
    }
    val drag = if (depth != 0) Modifier else Modifier.pointerInput(track.id) {
        detectTapGestures { onToggle() }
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
                val side = abs(x) > width * 0.4f && abs(x) > -y
                val up = !side && y < -height * 0.25f
                scope.launch {
                    if (side || up) fly(if (up) null else x > 0f, Offset(v.x, v.y))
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
            val p = (maxOf(abs(pos.x) / (width * 0.4f), -pos.y / (height * 0.25f))).coerceIn(0f, 1f)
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
            translationY = offset.value.y + level * 18.dp.toPx() + (1f - enter.value) * 120.dp.toPx()
            rotationZ = offset.value.x / width * 14f * spin
            rotationY = offset.value.x / width * 8f
            cameraDistance = 14f * density
            val scale = 1f - level * 0.06f
            scaleX = scale
            scaleY = scale
            alpha = enter.value.coerceIn(0f, 1f)
        }.shadow(24.dp, shape).clip(shape).background(Color(0xFF0D0D0D)).border(1.dp, Color(0x33FFFFFF), shape)
    ) {
        AsyncImage(track.artworkUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black)))
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            val step = 12.dp.toPx()
            for (i in 0 until (size.width / step).toInt()) for (j in 0 until (size.height / step).toInt())
                drawCircle(Color.White.copy(alpha = 0.22f * (1f - j * step / size.height)), 1.3.dp.toPx(), Offset((i + 0.5f) * step, (j + 0.5f) * step))
        }
        MatchBadge(score, Modifier.align(Alignment.TopStart).padding(16.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(24.dp)) {
            Box(Modifier.size(8.dp).background(Red, RoundedCornerShape(50)))
            Spacer(Modifier.height(10.dp))
            Text(track.title, color = Color.White, fontFamily = GeistFontFamily, fontSize = 28.sp, lineHeight = 32.sp, maxLines = 2)
            Text(track.artist, color = Color.LightGray, fontFamily = GeistFontFamily, fontSize = 16.sp, maxLines = 1)
            Spacer(Modifier.height(16.dp))
            if (depth == 0) {
                Dot(if (now.second) "▮▮ PLAYING" else "▶ TAP TO PLAY", 12, Color.LightGray)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color(0x33FFFFFF))) {
                    Box(Modifier.fillMaxWidth(now.first).fillMaxHeight().background(Red))
                }
            }
        }
        VerdictOverlay { verdictFor(offset.value, width, height) }
    }
}

@Composable
private fun MatchBadge(m: SwipeModel.Match, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    // Opaque plate: readable on any cover.
    Column(
        modifier.background(Color.Black.copy(alpha = 0.86f), shape).border(1.dp, Color(0x40FFFFFF), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Dot("${m.percent}", 48)
            Dot("%", 20, Red, Modifier.padding(start = 2.dp, top = 8.dp))
        }
        Dot(if (m.known) "TASTE MATCH" else "NEW ARTIST", 11, Color.LightGray)
        Spacer(Modifier.height(8.dp))
        Canvas(Modifier.size(width = 98.dp, height = 8.dp)) {
            val r = 3.dp.toPx()
            val lit = (m.percent + 5) / 10
            for (i in 0 until 10) drawCircle(if (i < lit) Red else Color(0x40FFFFFF), r, Offset(r + i * 10.2f.dp.toPx(), r))
        }
    }
}

private enum class Verdict(val label: String, val tint: Color, val ink: Color, val glyph: List<String>) {
    LIKE("LIKE", Red, Color.White, listOf(
        ".##...##.", "####.####", "#########", "#########", ".#######.", "..#####..", "...###...", "....#....")),
    NOPE("NOPE", Color(0xFFF5F5F7), Color.Black, listOf(
        "##.....##", "###...###", ".###.###.", "..#####..", "...###...", "..#####..", ".###.###.", "###...###", "##.....##")),
    MID("MID", Color(0xFFFFC700), Color.Black, listOf(
        "....#....", "...###...", "..#####..", ".##.#.##.", "##..#..##", "....#....", "....#....", "....#....", "....#...."))
}

/** The verdict a drag is heading for, and how far along it is (1 = releasing commits). */
private fun verdictFor(o: Offset, width: Float, height: Float): Pair<Verdict, Float> {
    val x = abs(o.x) / (width * 0.4f)
    val y = -o.y / (height * 0.25f)
    // Same side-vs-up rule as the release, so the overlay never promises a different verdict.
    val side = x > 1f && abs(o.x) > -o.y
    val up = !side && (y > 1f || y > x)
    return if (up) Verdict.MID to y else (if (o.x > 0f) Verdict.LIKE else Verdict.NOPE) to x
}

@Composable
private fun BoxScope.VerdictOverlay(read: () -> Pair<Verdict, Float>) {
    val verdict by remember { derivedStateOf { read().first } }
    val armed by remember { derivedStateOf { read().second >= 1f } }
    val pop by animateFloatAsState(if (armed) 1.12f else 1f, spring(dampingRatio = 0.45f, stiffness = 500f), label = "pop")
    Box(Modifier.matchParentSize().graphicsLayer { alpha = (read().second * 1.4f).coerceIn(0f, 1f) }) {
        // Dim the art, then wash it with the verdict colour.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)))
        Box(Modifier.fillMaxSize().background(verdict.tint.copy(alpha = 0.28f)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(144.dp).graphicsLayer { scaleX = pop; scaleY = pop }) {
                drawCircle(verdict.tint)
                val cell = size.width / 15f
                val rows = verdict.glyph
                val left = (size.width - rows[0].length * cell) / 2
                val top = (size.height - rows.size * cell) / 2
                rows.forEachIndexed { j, row ->
                    row.forEachIndexed { i, c ->
                        if (c == '#') drawCircle(verdict.ink, cell * 0.42f, Offset(left + (i + 0.5f) * cell, top + (j + 0.5f) * cell))
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Dot(verdict.label, 40, modifier = Modifier.background(Color.Black, RoundedCornerShape(50)).padding(horizontal = 24.dp, vertical = 6.dp))
        }
    }
}

@Composable
private fun StatsPage(s: SwipeModel.Stats) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 60f)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf("LIKED" to s.likes, "MID" to s.mids, "NOPE" to s.hates).forEach { (label, n) ->
                Column { Dot("${(n * grow.value).toInt()}", 44); Dot(label, 12, Color.Gray) }
            }
        }
        listOf("ALL TIME" to s.allTime, "CURRENT PHASE" to s.phaseNow).forEach { (title, rows) ->
            Dot(title, 16, Red)
            if (rows.isEmpty()) Dot("NO DATA YET", 12, Color.Gray)
            val max = rows.maxOfOrNull { it.second } ?: 1f
            rows.forEach { (name, value) ->
                Text(name, color = Color.White, fontFamily = GeistFontFamily, maxLines = 1)
                Box(Modifier.fillMaxWidth((value / max * grow.value).coerceIn(0.02f, 1f)).height(4.dp).background(Color.White))
            }
        }
        Dot("PEAK HOURS", 16, Red)
        Dot(s.peakHours, 24)
    }
}
