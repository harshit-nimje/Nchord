package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NdotFontFamily
import java.util.Calendar

/** Home header: greeting and one-tap mixes. */
@Composable
fun NothingHomeHero(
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

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = greeting,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NdotFontFamily),
                color = ink
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (canShuffle) HeroChip("SHUFFLE", filled = true, onShuffle)
            HeroChip("FLOW", filled = false, onFlow)
            HeroChip("LIKED", filled = false, onLiked)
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
