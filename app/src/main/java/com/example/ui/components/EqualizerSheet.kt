package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.audio.AudioDsp
import com.example.audio.OutputRoute
import kotlin.math.roundToInt

/** One gain per manual band, in the same order as com.example.audio.EqLayout.MANUAL_BANDS_HZ. */
private val BAND_LABELS = listOf("60", "150", "400", "1k", "2.5k", "6k", "14k")

const val EQ_BAND_RANGE_DB = 12f

@Composable
fun EqualizerSheet(
    enabled: Boolean,
    bands: List<Float>,
    onToggle: (Boolean) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onReset: () -> Unit,
    onOpenSystemEq: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val fidelity = AudioDsp.fidelity(OutputRoute.kindOf(context))

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF121214))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Equaliser",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Switch(checked = enabled, onCheckedChange = onToggle)
            }

            Text(
                text = "Fidelity ${fidelity.score} · ${fidelity.grade}",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f),
            )

            bands.forEachIndexed { index, gain ->
                // Drag locally; the ViewModel is told on every change and persists after a pause.
                var local by remember(index, gain) { mutableStateOf(gain) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = BAND_LABELS.getOrElse(index) { "${index + 1}" },
                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(36.dp),
                    )
                    Slider(
                        value = local,
                        onValueChange = {
                            local = it
                            onBandChange(index, it)
                        },
                        valueRange = -EQ_BAND_RANGE_DB..EQ_BAND_RANGE_DB,
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = formatGain(local),
                        color = if (enabled) Color.White else Color.White.copy(alpha = 0.4f),
                        fontSize = 11.sp,
                        modifier = Modifier.width(52.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onReset, enabled = enabled) { Text("Reset") }
                TextButton(onClick = onOpenSystemEq) { Text("System EQ") }
            }
        }
    }
}

private fun formatGain(db: Float): String {
    val tenths = (db * 10).roundToInt() / 10f
    return if (tenths > 0f) "+$tenths dB" else "$tenths dB"
}
