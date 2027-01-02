package com.example.ui.screens

import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedContent
import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Red = Color(0xFFE10600)

internal fun openSmart(query: String) {
    SmartSearch.text = query.ifBlank { SmartSearch.text }
    SmartSearch.wave = true
    SmartSearch.on = true
}

/** The last few queries that actually led to a play. */
internal object RecentSearches {
    private fun prefs(c: Context) = c.getSharedPreferences("recent_search", Context.MODE_PRIVATE)
    fun get(c: Context) = prefs(c).getString("q", "").orEmpty().split('\n').filter { it.isNotBlank() }
    fun add(c: Context, query: String) {
        val q = query.trim().replace('\n', ' ')
        if (q.length < 2 || "://" in q) return
        val list = (listOf(q) + get(c).filterNot { it.equals(q, true) }).take(8)
        prefs(c).edit().putString("q", list.joinToString("\n")).apply()
    }
    fun clear(c: Context) = prefs(c).edit().clear().apply()
}

@Composable
internal fun SmartEntryCard(onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    val hints = listOf("Describe your mood", "Feeling like something?", "Ask for what you want, your way")
    var index by remember { mutableStateOf(0) }
    var corner by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(Unit) { while (true) { delay(2800); index = (index + 1) % hints.size } }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ink.copy(alpha = 0.05f))
            .border(0.75.dp, Color(0xFFD71921).copy(alpha = 0.40f), RoundedCornerShape(20.dp))
            .onGloballyPositioned { corner = it.positionInRoot() }
            .pointerInput(Unit) { awaitEachGesture { SmartSearch.origin = corner + awaitFirstDown(requireUnconsumed = false).position } }
            .clickable(onClick = onClick).padding(18.dp)
    ) {
        AnimatedContent(index, transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(500)) }, label = "hint") { i ->
            val haze by transition.animateDp({ tween(700) }, label = "haze") { if (it == EnterExitState.Visible) 0.dp else 10.dp }
            Text("✦ " + hints[i], Modifier.fillMaxWidth().blur(haze), style = MaterialTheme.typography.titleMedium, color = ink)
        }
    }
}

@Composable
internal fun RecentRow(items: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onClear) { Text("Clear") }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items.forEach { q ->
                Text(
                    q, maxLines = 1,
                    modifier = Modifier.minimumInteractiveComponentSize().clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
                        .clickable { onPick(q) }.padding(horizontal = 15.dp, vertical = 8.dp)
                )
            }
        }
    }
}
