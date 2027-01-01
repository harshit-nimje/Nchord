package com.example.ui.components

import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.player.AudioOutput
import kotlin.math.roundToInt

private fun rank(d: AudioDeviceInfo) = when (d.type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> 0
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> 1
    AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_DOCK -> 2
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 3
    else -> null
}

private fun name(d: AudioDeviceInfo) = when (d.type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone speaker"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headphones"
    else -> d.productName?.toString()?.ifBlank { null } ?: "External device"
}

private fun outputs(am: AudioManager) = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    .filter { rank(it) != null }.sortedBy { rank(it) }.distinctBy { name(it) }

/** Where the music is playing, its volume, and the other outputs. */
@Composable
fun OutputDeviceSection() {
    val context = LocalContext.current
    val am = remember { context.getSystemService(AudioManager::class.java) }
    var devices by remember { mutableStateOf(outputs(am)) }
    val picked by AudioOutput.preferred.collectAsState()
    DisposableEffect(am) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) { devices = outputs(am) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) { devices = outputs(am) }
        }
        am.registerAudioDeviceCallback(callback, null)
        onDispose { am.unregisterAudioDeviceCallback(callback) }
    }
    val routed = if (Build.VERSION.SDK_INT >= 33) {
        val media = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build()
        am.getAudioDevicesForAttributes(media).firstOrNull()?.let { name(it) }
    } else null
    val active = picked?.let { name(it) } ?: routed ?: devices.firstOrNull()?.let { name(it) }
    val max = remember { am.getStreamMaxVolume(AudioManager.STREAM_MUSIC) }
    var volume by remember(active) { mutableFloatStateOf(am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }

    @Composable
    fun row(label: String, selected: Boolean, onClick: () -> Unit) = Text(
        text = if (selected) "● $label" else label,
        style = MaterialTheme.typography.bodyMedium,
        color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp)
    )

    Column(Modifier.fillMaxWidth().padding(start = 43.dp, end = 8.dp).testTag("output_devices")) {
        Slider(
            value = volume,
            onValueChange = {
                volume = it
                runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, it.roundToInt(), 0) }
            },
            valueRange = 0f..max.toFloat()
        )
        devices.forEach { d -> row(name(d), name(d) == active) { AudioOutput.preferred.value = d } }
        if (picked != null) row("Automatic", false) { AudioOutput.preferred.value = null }
        row("Connect another device…", false) {
            runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        }
    }
}
