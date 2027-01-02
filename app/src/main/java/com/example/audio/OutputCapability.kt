package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.example.player.AudioOutput

/**
 * What the output in use can actually carry. Read once when the route changes, never per song,
 * so the resolver never spends a lossless probe on an output that cannot deliver it.
 *
 * The device type alone answers this without any permission. A Bluetooth codec (LDAC vs SBC)
 * would need BLUETOOTH_CONNECT, so Bluetooth is treated as capable rather than guessed.
 */
object OutputCapability {
    data class Profile(val key: String, val label: String, val lossless: Boolean)

    @Volatile private var cached: Profile? = null

    fun current(context: Context): Profile = cached ?: refresh(context)

    /** True when a lossless source is worth resolving for the output in use now. */
    fun losslessWorthIt(context: Context): Boolean = current(context).lossless

    /** Re-reads the output. One binder call, only on a device change. */
    fun refresh(context: Context): Profile = read(context).also { cached = it }

    private fun read(context: Context): Profile {
        val device = AudioOutput.preferred.value ?: runCatching {
            val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.let(::pick)
        }.getOrNull() ?: return Profile("unknown", "System output", true)

        val type = device.type
        return Profile(
            key = "$type:${device.id}",
            label = labelOf(type, device.productName?.toString()),
            // Only the built-in speaker is known to cap below 320 kbps; everything else keeps lossless.
            lossless = type != AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        )
    }

    private fun pick(devices: Array<AudioDeviceInfo>): AudioDeviceInfo? {
        fun first(vararg types: Int) = devices.firstOrNull { it.type in types }
        return first(
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY
        ) ?: first(*bluetoothTypes())
            ?: first(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET)
            ?: first(AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_DOCK)
            ?: first(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
            ?: devices.firstOrNull()
    }

    private fun bluetoothTypes(): IntArray =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            intArrayOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER
            )
        } else {
            intArrayOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        }

    private fun labelOf(type: Int, productName: String?): String {
        val name = productName?.takeIf { it.isNotBlank() }
        return when {
            type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Phone speaker"
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || type == AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                name ?: "Wired headphones"
            type == AudioDeviceInfo.TYPE_USB_HEADSET || type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                type == AudioDeviceInfo.TYPE_USB_ACCESSORY -> name ?: "USB audio"
            type in bluetoothTypes() -> name ?: "Bluetooth"
            type == AudioDeviceInfo.TYPE_HDMI -> "HDMI"
            else -> name ?: "System output"
        }
    }
}
