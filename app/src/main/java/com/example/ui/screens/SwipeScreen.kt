package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.unit.Dp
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private val Red = Color(0xFFD71921)
private val Amber = Color(0xFFFFC700)
private val Surface = Color(0xFF141416)
private val Stroke = Color(0x24FFFFFF)
private val Muted = Color(0xFFBDBDBD)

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
    modifier: Modifier = Modifier
) {
    var showStats by remember { mutableStateOf(false) }
    val pull = remember { mutableFloatStateOf(0f) }
    // A bottom button asks the top card to fly off, along the same path as a gesture.
    var command by remember { mutableStateOf<Pair<String, Boolean?>?>(null) }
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
            .padding(horizontal = 18.dp).padding(top = 12.dp, bottom = 92.dp)
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (showStats) Body("Stats", 24, weight = FontWeight.SemiBold) else TasteReadout(taste)
            PillButton(if (showStats) "Deck" else "Stats") {
                showStats = !showStats
                if (showStats) onPause()
            }
        }
        Spacer(Modifier.height(12.dp))
        Crossfade(showStats, Modifier.weight(1f), label = "page") { statsPage ->
            if (statsPage) StatsPage(remember { stats() })
            else Column(Modifier.fillMaxSize()) {
                // Room at the top for the cards stacked behind to peek out.
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 30.dp)) {
                    if (top == null) {
                        Body("Loading… tap to retry", 14, Color.Gray, modifier = Modifier.align(Alignment.Center).clickable(onClick = onLoad))
                    }
                    deck.take(4).withIndex().reversed().forEach { (depth, card) ->
                        key(card.track.id) {
                            // Rescored after every swipe or library change.
                            val score = remember(taste.swipes, profile) { match(card.track) }
                            SwipeCard(card, score, depth, pull, command, { command = null }, onSwipe, onToggle, playback)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                ActionBar(
                    onUndo = onUndo,
                    onShuffle = onShuffle,
                    onVerdict = { liked -> top?.let { command = it.track.id to liked } }
                )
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
            Body("${(shown * 100).toInt()}% taste match", 22, weight = FontWeight.SemiBold)
            if (step != 0) Body(
                if (step > 0) " ▲$step" else " ▼${-step}", 13,
                if (step > 0) Color.White else Red, FontWeight.SemiBold,
                Modifier.padding(bottom = 3.dp)
            )
        }
        Body("${t.swipes} swipes", 13, Color.Gray)
    }
}

@Composable
private fun PillButton(label: String, onClick: () -> Unit) {
    Body(
        label, 14, weight = FontWeight.Medium,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Surface)
            .border(1.dp, Stroke, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    )
}

@Composable
private fun ActionBar(onUndo: () -> Unit, onShuffle: () -> Unit, onVerdict: (Boolean?) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundButton("↶", Muted, 46.dp, onUndo)
        RoundButton("✕", Color.White, 54.dp) { onVerdict(false) }
        RoundButton("↓", Amber, 54.dp) { onVerdict(null) }
        RoundButton("♥", Red, 54.dp) { onVerdict(true) }
        RoundButton("⤨", Muted, 46.dp, onShuffle)
    }
}

@Composable
private fun RoundButton(glyph: String, color: Color, size: Dp, onClick: () -> Unit) {
    Box(
        Modifier.size(size).clip(CircleShape).background(Surface)
            .border(1.dp, Stroke, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(glyph, color = color, fontFamily = GeistFontFamily, fontSize = if (size > 50.dp) 22.sp else 18.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SwipeCard(
    card: PreviewCard,
    score: SwipeModel.Match,
    depth: Int,
    pull: MutableFloatState,
    command: Pair<String, Boolean?>?,
    onCommandDone: () -> Unit,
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
    val shape = RoundedCornerShape(28.dp)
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
            null -> Offset(offset.value.x, height * 1.4f)
        }
        offset.animateTo(target, spring(stiffness = 180f, visibilityThreshold = Offset(8f, 8f)), velocity)
        onSwipe(card, liked)
    }
    LaunchedEffect(command) {
        val c = command ?: return@LaunchedEffect
        if (c.first == track.id) {
            // Cleared before the card leaves, so an undo does not replay the swipe.
            onCommandDone()
            fly(c.second, Offset.Zero)
        }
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
                val side = abs(x) > width * 0.4f && abs(x) > abs(y)
                val down = !side && y > height * 0.22f
                scope.launch {
                    if (side || down) fly(if (down) null else x > 0f, Offset(v.x, v.y))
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
            val p = (maxOf(abs(pos.x) / (width * 0.4f), pos.y / (height * 0.22f))).coerceIn(0f, 1f)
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
            // Back cards step up above the top card so the deck reads as a stack.
            translationY = offset.value.y - level * 10.dp.toPx() + (1f - enter.value) * 60.dp.toPx()
            rotationZ = offset.value.x / width * 12f * spin
            rotationY = offset.value.x / width * 8f
            cameraDistance = 14f * density
            val scale = 1f - level * 0.045f
            scaleX = scale
            scaleY = scale
            alpha = enter.value.coerceIn(0f, 1f)
        }.shadow(20.dp, shape).clip(shape).background(Color(0xFF0D0D0D)).border(1.dp, Color(0x33FFFFFF), shape)
    ) {
        AsyncImage(track.artworkUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.35f),
                    0.28f to Color.Transparent,
                    0.62f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.92f)
                )
            )
        )
        MatchBadge(score, Modifier.align(Alignment.TopStart).padding(18.dp))
        Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
            Body("More like ${track.artist}", 11, Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp))
            Spacer(Modifier.height(10.dp))
            Text(track.title, color = Color.White, fontFamily = GeistFontFamily, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Body(track.artist, 15, Muted)
            if (depth == 0) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Body(if (now.second) "Playing" else "Tap to play", 12, Muted)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF))) {
                        Box(Modifier.fillMaxWidth(now.first.coerceIn(0f, 1f)).fillMaxHeight().background(Red))
                    }
                }
            }
        }
        VerdictOverlay { verdictFor(offset.value, width, height) }
    }
}

@Composable
private fun MatchBadge(m: SwipeModel.Match, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    // Opaque plate: readable on any cover.
    Column(
        modifier.background(Color.Black.copy(alpha = 0.72f), shape).border(1.dp, Color(0x33FFFFFF), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${m.percent}", color = Color.White, fontFamily = GeistFontFamily, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Text("%", color = Red, fontFamily = GeistFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp, bottom = 5.dp))
        }
        Body(if (m.known) "Taste match" else "New artist", 11, Muted)
        Spacer(Modifier.height(8.dp))
        Box(Modifier.width(84.dp).height(3.dp).clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF))) {
            Box(Modifier.fillMaxWidth((m.percent / 100f).coerceIn(0.05f, 1f)).fillMaxHeight().background(Red))
        }
    }
}

private enum class Verdict(val label: String, val tint: Color, val ink: Color, val glyph: String) {
    LIKE("Like", Red, Color.White, "♥"),
    NOPE("Nope", Color(0xFFF5F5F7), Color.Black, "✕"),
    MID("Mid", Amber, Color.Black, "↓")
}

/** The verdict a drag is heading for, and how far along it is (1 = releasing commits). */
private fun verdictFor(o: Offset, width: Float, height: Float): Pair<Verdict, Float> {
    val x = abs(o.x) / (width * 0.4f)
    val y = o.y / (height * 0.22f)
    // Same side-vs-down rule as the release, so the overlay never promises a different verdict.
    val down = y > 0.25f && y > x
    return when {
        down -> Verdict.MID to y
        o.x < 0f -> Verdict.NOPE to x
        else -> Verdict.LIKE to x
    }
}

@Composable
private fun BoxScope.VerdictOverlay(read: () -> Pair<Verdict, Float>) {
    val verdict by remember { derivedStateOf { read().first } }
    val armed by remember { derivedStateOf { read().second >= 1f } }
    val pop by animateFloatAsState(if (armed) 1.08f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "pop")
    Box(Modifier.matchParentSize().graphicsLayer { alpha = (read().second * 1.4f).coerceIn(0f, 1f) }) {
        // Dim the art, then name the verdict once the drag is past the halfway mark.
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(104.dp).graphicsLayer { scaleX = pop; scaleY = pop }
                    .background(verdict.tint, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(verdict.glyph, color = verdict.ink, fontFamily = GeistFontFamily, fontSize = 44.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                verdict.label, color = Color.White, fontFamily = GeistFontFamily, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(50)).padding(horizontal = 18.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun StatsPage(s: SwipeModel.Stats) {
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 60f)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf("Liked" to s.likes, "Mid" to s.mids, "Nope" to s.hates).forEach { (label, n) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Body("${(n * grow.value).toInt()}", 30, weight = FontWeight.SemiBold)
                    Body(label, 12, Color.Gray)
                }
            }
        }
        listOf("All time" to s.allTime, "Current phase" to s.phaseNow).forEach { (title, rows) ->
            Body(title, 15, weight = FontWeight.SemiBold)
            if (rows.isEmpty()) Body("No data yet", 13, Color.Gray)
            val max = rows.maxOfOrNull { it.second } ?: 1f
            rows.forEach { (name, value) ->
                Column {
                    Body(name, 14, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth((value / max * grow.value).coerceIn(0.02f, 1f)).height(4.dp).clip(RoundedCornerShape(50)).background(Color.White))
                }
            }
        }
        Body("Peak hours", 15, weight = FontWeight.SemiBold)
        Body(s.peakHours, 15, Muted)
    }
}
