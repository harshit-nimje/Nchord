package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NothingRed
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

/** Home header: greeting, dot strip that moves while music plays, one-tap shuffle. */
@Composable
fun NothingHomeHero(
    isPlaying: Boolean,
    canShuffle: Boolean,
    onShuffle: () -> Unit,
    onFlow: () -> Unit,
    onLiked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Late night"
        }
    }
    val ink = MaterialTheme.colorScheme.onBackground
    val phase: State<Float> = if (isPlaying) {
        rememberInfiniteTransition(label = "hero").animateFloat(
            initialValue = 0f,
            targetValue = (2 * PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "hero_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(greeting, style = MaterialTheme.typography.headlineSmall, color = ink)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canShuffle) HeroChip("SHUFFLE", filled = true, onShuffle)
            HeroChip("FLOW", filled = false, onFlow)
            HeroChip("LIKED", filled = false, onLiked)
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(40.dp)) {
            val p = phase.value
            val cols = 36
            val rows = 5
            val dx = size.width / cols
            val dy = size.height / rows
            for (c in 0 until cols) {
                val wave = sin(c * 0.42f - p) * 0.6f + sin(c * 0.17f + p * 2f) * 0.4f
                val level = if (isPlaying) ((wave + 1f) * 0.5f * rows).toInt().coerceIn(1, rows) else 1
                for (r in 0 until rows) {
                    val lit = r >= rows - level
                    drawCircle(
                        color = if (lit && r == rows - level && isPlaying) NothingRed
                        else ink.copy(alpha = if (lit) 0.75f else 0.12f),
                        radius = 1.8.dp.toPx(),
                        center = Offset(dx * (c + 0.5f), dy * (r + 0.5f))
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroChip(label: String, filled: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontFamily = MonoFontFamily,
        color = if (filled) MaterialTheme.colorScheme.background else ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (filled) ink else ink.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    )
}
