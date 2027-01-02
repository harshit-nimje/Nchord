package com.example.ui.components

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.update.UpdateInfo

/**
 * The one pop-up Nchord shows when a newer release is on GitHub: a single line of what is
 * waiting, then Install now or Later. Nothing is installed without the system sheet asking.
 */
@Composable
fun UpdateAvailableDialog(
    info: UpdateInfo,
    installing: Boolean,
    message: String?,
    downloaded: Pair<Long, Long>?,
    onInstallNow: () -> Unit,
    onLater: () -> Unit
) {
    Dialog(onDismissRequest = { if (!installing) onLater() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF121318))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(24.dp)
                .testTag("update_dialog_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "UPDATE AVAILABLE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                letterSpacing = 1.2.sp
            )
            Text(
                text = "Nchord v${info.version}",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White
            )
            Text(
                text = message ?: "Here's what changed.",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.68f)
            )
            Column(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                var expanded by remember { mutableStateOf(false) }
                val lines = info.notes.lines().filter { it.isNotBlank() && "Full Changelog" !in it }
                ReleaseNotes(if (expanded) info.notes else lines.take(7).joinToString("\n"))
                if (!expanded && lines.size > 7) Text("Read more", color = Color.White, style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.clip(CircleShape).clickable { expanded = true }.padding(vertical = 10.dp))
            }
            downloaded?.let { (done, total) ->
                val mb = { bytes: Long -> "%.1f MB".format(bytes / 1048576f) }
                val bar = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape)
                if (total > 0) {
                    val fraction = (done.toFloat() / total).coerceIn(0f, 1f)
                    LinearProgressIndicator(progress = { fraction }, modifier = bar)
                    Text("${(fraction * 100).toInt()}%  ·  ${mb(done)} of ${mb(total)}", color = Color.White, style = MaterialTheme.typography.labelMedium)
                } else {
                    LinearProgressIndicator(modifier = bar)
                    Text("${mb(done)} downloaded", color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Later",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = if (installing) 0.3f else 0.68f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(enabled = !installing) { onLater() }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("update_dialog_later")
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (installing) Color.White.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.primary
                        )
                        .clickable(enabled = !installing) { onInstallNow() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .testTag("update_dialog_install"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (installing) "Updating…" else "Install now",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (installing) Color.White.copy(alpha = 0.6f) else Color.White
                    )
                }
            }
        }
    }
}

/** GitHub release markdown as plain headings, bullets and paragraphs. */
@Composable
private fun ReleaseNotes(notes: String) {
    val lines = notes.lines().map { it.trim() }
        .filter { it.isNotEmpty() && "Full Changelog" !in it && !it.all { c -> c == '-' } }
    if (lines.isEmpty()) Text("No release notes for this version.", color = Color.White.copy(alpha = 0.68f))
    lines.forEach { line ->
        val text = line.replace(Regex("\\[([^\\]]+)]\\([^)]*\\)"), "$1").replace("**", "").replace("`", "")
        when {
            text.startsWith("#") -> Text(text.trimStart('#', ' '), color = Color.White, style = MaterialTheme.typography.titleMedium)
            text.startsWith("- ") || text.startsWith("* ") -> Row {
                Text("•", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(text.drop(2), color = Color.White.copy(alpha = 0.84f), style = MaterialTheme.typography.bodyMedium)
            }
            else -> Text(text, color = Color.White.copy(alpha = 0.84f), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
