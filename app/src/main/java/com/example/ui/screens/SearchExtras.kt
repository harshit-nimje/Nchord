package com.example.ui.screens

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
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(ink.copy(alpha = 0.05f)).clickable(onClick = onClick).padding(16.dp)) {
        Text("✦ Describe a moment", style = MaterialTheme.typography.titleMedium, color = ink)
        Text("Get a crate for any mood or scene.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
