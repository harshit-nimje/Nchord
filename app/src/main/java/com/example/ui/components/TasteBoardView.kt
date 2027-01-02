package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.TasteBoard

private val PinRed = Color(0xFFD71921)

/** Tap a card to light up its strings and read why it is on the board. */
@Composable
fun TasteBoardView(board: TasteBoard, modifier: Modifier = Modifier) {
    if (board.nodes.isEmpty()) {
        Text(
            "Play and like a few songs to start your board",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    var picked by remember(board.nodes.map { it.key }) { mutableStateOf(0) }
    val ink = MaterialTheme.colorScheme.onBackground
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(320.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ink.copy(alpha = 0.04f))
                .testTag("taste_board")
        ) {
            val cardWidth = 92.dp
            val w = maxWidth
            val h = maxHeight
            fun left(n: TasteBoard.Node) = (w - cardWidth) * n.x
            fun top(n: TasteBoard.Node) = (h - 36.dp) * n.y
            Canvas(Modifier.fillMaxSize()) {
                fun pin(n: TasteBoard.Node) = Offset((left(n) + cardWidth / 2).toPx(), (top(n) + 7.dp).toPx())
                board.strings.forEach { s ->
                    val lit = s.a == picked || s.b == picked
                    drawLine(
                        color = PinRed.copy(alpha = if (lit) 0.9f else 0.25f),
                        start = pin(board.nodes[s.a]),
                        end = pin(board.nodes[s.b]),
                        strokeWidth = (1f + 2.5f * s.strength).dp.toPx()
                    )
                }
            }
            board.nodes.forEachIndexed { i, n ->
                Column(
                    Modifier
                        .offset(left(n), top(n))
                        .width(cardWidth)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(
                            if (i == picked) 1.5.dp else 0.75.dp,
                            if (i == picked) PinRed else ink.copy(alpha = 0.15f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { picked = i }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size((5f + 5f * n.size).dp).clip(CircleShape).background(PinRed))
                    Text(
                        n.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        board.nodes.getOrNull(picked)?.let { n ->
            Text(
                "${n.name}: ${n.facts.joinToString(" · ").ifBlank { "from your picks" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
