package com.example.ui.screens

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
    var wave by mutableStateOf(false)
    var text by mutableStateOf("")
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var title by mutableStateOf("")
    var brief by mutableStateOf("")
    var crate by mutableStateOf<List<TrackItem>>(emptyList())
    var vote by mutableStateOf<Boolean?>(null)
}

private suspend fun build(
    key: String, ask: String, history: String, profile: UserTasteProfile,
    find: suspend (String, Int) -> List<TrackItem>
) = coroutineScope {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val model = SwipeModel.shared
    val plan = GeminiSmart.ask(key, """You plan music for one listener. Request: "$ask". Local hour: $hour.
Favourite artists: ${profile.topAffinityArtists.take(12).joinToString()}.
Their past ratings of your crates: $history
Return JSON: {"title": short crate name, "brief": one sentence on what you understood and will play,
"queries": 5 YouTube Music searches covering the mood, some near their taste and some discovery,
"songs": 10 real songs as "title artist" that fit best, "avoid": artists to leave out}""")
    fun list(n: String) = plan.optJSONArray(n)?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty()
    val avoid = list("avoid").map { it.lowercase() }
    fun ok(t: TrackItem) = avoid.none { it.isNotBlank() && it in t.artist.lowercase() }
    val picks = list("songs").take(10).map { async { find(it, 1).firstOrNull() } }.awaitAll().filterNotNull().filter(::ok)
    val themed = list("queries").take(5).map { async { find(it, 10) } }.awaitAll().flatten().filter(::ok)
    // match(), not deckScore(): the top pick should be a safe bet, not an experiment.
    val peak = picks.maxByOrNull { model.match(it, hour, profile).percent }
    val mixed = CrateMixer.mix(themed, picks, model, profile, hour, size = 20)
    val all = (listOfNotNull(peak) + mixed).distinctBy { songKey(it.title, it.artist) }
    check(all.isNotEmpty()) { "Nothing playable found. Try describing it differently." }
    Triple(plan.optString("title", "Your crate"), plan.optString("brief"), all)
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
    var saved by remember(s.crate) { mutableStateOf(false) }
    BackHandler { s.on = false }
    val sweep = remember { Animatable(if (s.wave) 0f else 1f) }
    LaunchedEffect(Unit) { sweep.animateTo(1f, tween(900)); s.wave = false }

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

    Box(modifier.fillMaxSize()) {
        // Soft red wash so the mode stays visible after the wave has passed.
        Box(Modifier.fillMaxWidth().height(220.dp).background(Brush.verticalGradient(listOf(Red.copy(alpha = 0.16f), Color.Transparent))))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp, 0.dp, 22.dp, 160.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Smart search", style = MaterialTheme.typography.titleLarge)
                Text("Describe the moment, not the song.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                OutlinedTextField(
                    value = s.text, onValueChange = { s.text = it }, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp), placeholder = { Text("What's the moment?") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { run() }),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Red, unfocusedBorderColor = Red, cursorColor = Red),
                    trailingIcon = { TextButton(onClick = { s.on = false }) { Text("AI ✕", color = Red) } }
                )
            }
            if (s.crate.isEmpty() && !s.busy) item {
                FlowRowChips(listOf("Late night drive home", "Study, no vocals", "Gym, need a push", "Rainy and nostalgic")) { s.text = it; run() }
            }
            if (s.busy) item {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Red)
                Text("Reading the mood and digging for songs…", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
            s.error?.let { item { Text(it, color = Red) } }
            if (s.crate.isNotEmpty()) item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                        listOf(2 to 12f, 1 to -10f, 0 to 0f).forEach { (i, angle) ->
                            s.crate.getOrNull(i)?.let {
                                AsyncImage(it.artworkUrl, null, Modifier.offset(x = (angle * 4).dp).rotate(angle).size(150.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
                            }
                        }
                    }
                    Text(s.title, style = MaterialTheme.typography.headlineSmall)
                    Text(s.brief, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onPlay(s.crate.first(), s.crate) }, colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)) { Text("Play crate") }
                        TextButton(onClick = { onSave(s.title, s.crate); saved = true }, enabled = !saved) { Text(if (saved) "Saved" else "Save") }
                        TextButton(onClick = { run() }, enabled = !s.busy) { Text("Remix") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (s.vote == null) {
                            Text("Did I get it?", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = { rate(true) }) { Text("👍 Yes") }
                            OutlinedButton(onClick = { rate(false) }) { Text("👎 No") }
                        } else {
                            Text("Noted. Your next crate will use this.", style = MaterialTheme.typography.bodySmall, color = Red)
                        }
                    }
                }
            }
            itemsIndexed(s.crate) { i, t ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(if (i == 0) Red.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onPlay(t, s.crate) }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(t.artworkUrl, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(t.title, maxLines = 1)
                        Text(t.artist, maxLines = 1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (i == 0) Text("TOP PICK", color = Red, style = MaterialTheme.typography.labelSmall)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(items: List<String>, onClick: (String) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { label -> Text(label, Modifier.clip(CircleShape).border(1.dp, Red, CircleShape).clickable { onClick(label) }.padding(14.dp, 9.dp)) }
    }

@Composable
fun GeminiKeyCard() {
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf(GeminiSmart.key(context)) }
    var status by remember { mutableStateOf(if (key.isBlank()) "" else "Key saved") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("1. Open Google AI Studio and sign in.\n2. Tap Create API key, then copy it. No card needed.\n3. Paste it below. NChord picks the model.")
        Text("Your request and top artists are sent to Google, which may use free-tier data for training.", style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = { uri.openUri("https://aistudio.google.com/apikey") }) { Text("Open AI Studio", color = Red) }
        OutlinedTextField(key, { key = it.trim() }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Gemini API key") }, visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            status = "Testing…"
            scope.launch {
                status = try {
                    if (key.isNotBlank()) GeminiSmart.ask(key, "Return the JSON {}")
                    GeminiSmart.prefs(context).edit().putString("key", key).apply()
                    if (key.isBlank()) "Key removed" else "Working. Smart search is ready."
                } catch (e: CancellationException) { throw e
                } catch (e: Exception) { e.message ?: "Test failed" }
            }
        }) { Text("Test and save") }
        Text(status)
    }
}
