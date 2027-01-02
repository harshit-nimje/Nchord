package com.example.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import com.example.ui.components.FrostedGlassCapsule
import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.TrackItem
import com.example.data.remote.GeminiSmart
import com.example.domain.*
import kotlinx.coroutines.*
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.hypot

private val Red = Color(0xFFE10600)

/** Held outside composition so a crate survives tab switches. */
object SmartSearch {
    var on by mutableStateOf(false)
    var visible by mutableStateOf(false)
    var wave by mutableStateOf(false)
    var text by mutableStateOf("")
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var brief by mutableStateOf("")
    var crate by mutableStateOf<List<TrackItem>>(emptyList())
    var vote by mutableStateOf<Boolean?>(null)
}

private fun plain(s: String) = foldText(s).lowercase().filter { it.isLetterOrDigit() }
private fun near(a: String, b: String) = plain(a).let { x -> plain(b).let { y -> x.isNotEmpty() && y.isNotEmpty() && (x in y || y in x) } }
private val NOISE = Regex("karaoke|tribute|cover|made famous|type beat|sped up|slowed|8d", RegexOption.IGNORE_CASE)

/** Gemini proposes, YouTube Music confirms each song is real, then Gemini rejects whatever misses the brief. */
private suspend fun build(
    key: String, ask: String, history: String, profile: UserTasteProfile,
    find: suspend (String, Int) -> List<TrackItem>
) = coroutineScope {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val taste = profile.topAffinityArtists.take(12).joinToString()
    val plan = GeminiSmart.ask(key, """You are a strict music curator. Request: "$ask". Local hour: $hour.
Explicit constraints (instrumental, language, era, genre, energy) are absolute and outrank taste.
Listener likes: $taste. Use that only where it fits the request. Past feedback: $history
Return JSON: {"title": short crate name, "brief": one short sentence,
"songs": [25 real songs that satisfy every constraint, as {"t": title, "a": artist}],
"queries": [3 specific YouTube Music searches that repeat the constraints]}""")
    val songs = plan.getJSONArray("songs")
    val picks = (0 until songs.length()).map { songs.getJSONObject(it) }.chunked(8).flatMap { group ->
        group.map { o ->
            async {
                val t = o.optString("t"); val a = o.optString("a")
                // The first hit is often a cover, so insist on both title and artist.
                find("$t $a", 5).firstOrNull { near(it.title, t) && near(it.artist, a) }
            }
        }.awaitAll().filterNotNull()
    }
    val q = plan.optJSONArray("queries")
    val extra = (0 until (q?.length() ?: 0)).map { async { find(q!!.getString(it), 8) } }.awaitAll().flatten()
    val pool = (picks + extra.filterNot { NOISE.containsMatchIn("${it.title} ${it.artist}") })
        .distinctBy { songKey(it.title, it.artist) }.take(45)
    check(pool.isNotEmpty()) { "Nothing playable found. Try describing it differently." }
    val numbered = pool.mapIndexed { i, t ->
        val m = SwipeModel.shared.match(t, hour, profile)
        "$i. ${t.title} | ${t.artist}" + if (m.known) " | taste ${m.percent}%" else ""
    }.joinToString("\n")
    val verdict = GeminiSmart.ask(key, """Request: "$ask".
Candidates:
$numbered
Return JSON {"keep": [indices]}: only songs that clearly satisfy every explicit constraint, best fit first.
If unsure whether a song qualifies (for example whether it has vocals), drop it. Use taste only to order equal fits.""")
        .getJSONArray("keep")
    val perArtist = HashMap<String, Int>()
    val crate = (0 until verdict.length()).mapNotNull { pool.getOrNull(verdict.optInt(it, -1)) }.distinct()
        .filter { t -> perArtist.merge(plain(t.artist), 1, Int::plus)!! <= 3 }.take(20)
    check(crate.isNotEmpty()) { "Nothing matched all of that. Try loosening it." }
    Triple(plan.optString("title", "Your crate"), plan.optString("brief"), crate)
}

@Composable
fun SmartSearchScreen(
    profile: UserTasteProfile,
    find: suspend (String, Int) -> List<TrackItem>,
    onPlay: (TrackItem, List<TrackItem>) -> Unit,
    onSave: (String, List<TrackItem>) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = SmartSearch
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ink = MaterialTheme.colorScheme.onBackground
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    var saved by remember(s.crate) { mutableStateOf(false) }
    val sweep = remember { Animatable(if (s.wave) 0f else 1f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(900)); s.wave = false }
    DisposableEffect(Unit) { s.visible = true; onDispose { s.visible = false } }
    BackHandler { s.on = false }

    fun run() {
        val key = GeminiSmart.key(context)
        if (s.busy || s.text.isBlank()) return
        if (key.isBlank()) { s.error = "Add your free Gemini key in Settings, Accounts."; return }
        s.busy = true; s.error = null
        scope.launch {
            try {
                val history = GeminiSmart.prefs(context).getString("history", "").orEmpty()
                val (t, b, c) = build(key, s.text, history, profile, find)
                s.title = t; s.brief = b; s.crate = c; s.vote = null
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { s.error = e.message ?: "Smart search failed"
            } finally { s.busy = false }
        }
    }

    fun rate(up: Boolean) {
        s.vote = up
        val p = GeminiSmart.prefs(context)
        val line = "${if (up) "liked" else "disliked"}: ${s.text.take(60)} -> ${s.crate.take(4).joinToString { it.artist }};"
        p.edit().putString("history", (line + p.getString("history", "")).take(800)).apply()
    }

    // Without a content colour, unstyled text falls back to black on black.
    CompositionLocalProvider(LocalContentColor provides ink) {
        Box(modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp, 0.dp, 22.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    FrostedGlassCapsule(shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                        TextField(
                            value = s.text, onValueChange = { s.text = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("What's the moment?", color = dim) },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { run() }),
                            leadingIcon = { Icon(Icons.Filled.Search, "Build crate", Modifier.clickable { run() }, tint = dim) },
                            trailingIcon = { IconButton(onClick = { s.on = false }) { Icon(Icons.Filled.Close, "Close smart search", tint = dim) } },
                            colors = TextFieldDefaults.colors(
                                focusedTextColor = ink, unfocusedTextColor = ink, cursorColor = ink,
                                focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent,
                                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent
                            )
                        )
                    }
                }
                if (s.busy) item {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = ink)
                    Text("Finding songs, then checking each one fits…", Modifier.padding(top = 8.dp), color = dim, style = MaterialTheme.typography.bodySmall)
                }
                s.error?.let { item { Text(it) } }
                if (s.crate.isEmpty() && !s.busy) item {
                    Text("Try", color = dim, style = MaterialTheme.typography.labelLarge)
                    FlowRowChips(listOf("Late night drive home", "Study, no vocals", "Gym, need a push", "Rainy and nostalgic")) { s.text = it; run() }
                }
                if (s.crate.isNotEmpty()) item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(s.crate[0].artworkUrl, null, Modifier.size(104.dp).clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(s.title, style = MaterialTheme.typography.titleLarge)
                            Text(s.brief, color = dim, style = MaterialTheme.typography.bodySmall, maxLines = 4)
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onPlay(s.crate.first(), s.crate) }, colors = ButtonDefaults.buttonColors(containerColor = ink, contentColor = MaterialTheme.colorScheme.background)) { Text("Play") }
                        TextButton(onClick = { onSave(s.title, s.crate); saved = true }, enabled = !saved) { Text(if (saved) "Saved" else "Save", color = ink) }
                        Spacer(Modifier.weight(1f))
                        if (s.vote == null) {
                            TextButton(onClick = { rate(true) }) { Text("👍") }
                            TextButton(onClick = { rate(false) }) { Text("👎") }
                        } else Text("Noted", color = dim)
                    }
                }
                itemsIndexed(s.crate) { i, t ->
                    Row(Modifier.fillMaxWidth().clickable { onPlay(t, s.crate) }, verticalAlignment = Alignment.CenterVertically) {
                        AsyncImage(t.artworkUrl, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(t.title, maxLines = 1)
                            Text(t.artist, maxLines = 1, color = dim, style = MaterialTheme.typography.bodySmall)
                        }
                        if (i == 0) Box(Modifier.size(7.dp).clip(CircleShape).background(Red))
                    }
                }
            }
        if (sweep.value < 1f) Canvas(Modifier.matchParentSize()) {
            val step = 18.dp.toPx()
            val front = sweep.value * hypot(size.width, size.height) * 1.2f
            var x = 0f
            while (x < size.width) {
                var y = 0f
                while (y < size.height) {
                    val a = 1f - abs(hypot(size.width - x, y) - front) / (step * 5)
                    if (a > 0f) drawCircle(Red.copy(alpha = a), step * 0.22f * a, Offset(x, y))
                    y += step
                }
                x += step
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(items: List<String>, onClick: (String) -> Unit) =
    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { label ->
            Text(label, Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)).clickable { onClick(label) }.padding(15.dp, 10.dp))
        }
    }

@Composable
fun GeminiKeyCard() {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val ink = MaterialTheme.colorScheme.onBackground
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    var stored by remember { mutableStateOf(GeminiSmart.key(context)) }
    var key by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    val pill = ButtonDefaults.buttonColors(containerColor = ink.copy(alpha = 0.08f), contentColor = ink)
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (stored.isNotBlank()) {
                Text("Gemini")
                Text("Connected", color = dim, style = MaterialTheme.typography.bodySmall)
                Button(onClick = { GeminiSmart.prefs(context).edit().remove("key").apply(); stored = "" }, colors = pill) { Text("Disconnect") }
            } else {
                Text("Get a free key in Google AI Studio (Create API key) and paste it here. Your request and top artists go to Google.", color = dim, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(key, { key = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Gemini API key") },
                    visualTransformation = PasswordVisualTransformation(), shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = ink, unfocusedTextColor = ink, focusedBorderColor = ink, focusedLabelColor = ink, cursorColor = ink))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = key.isNotBlank(), colors = pill, onClick = {
                        status = "Testing…"
                        scope.launch {
                            status = try {
                                GeminiSmart.ask(key, "Return the JSON {}")
                                GeminiSmart.prefs(context).edit().putString("key", key).apply()
                                stored = key; ""
                            } catch (e: CancellationException) { throw e
                            } catch (e: Exception) { e.message ?: "Test failed" }
                        }
                    }) { Text("Connect") }
                    Button(onClick = { uri.openUri("https://aistudio.google.com/apikey") }, colors = pill) { Text("Get key") }
                }
                if (status.isNotBlank()) Text(status, color = dim)
            }
        }
    }
}
