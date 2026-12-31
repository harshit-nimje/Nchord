package com.example.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build

/** Which kind of output the phone is currently sending audio to. */
object OutputRoute {
    fun kindOf(context: Context): AudioRouting.Kind {
        val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return AudioRouting.Kind.OTHER
        val outputs = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return when {
            outputs.any { it.type == AudioDeviceInfo.TYPE_USB_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_DEVICE } ->
                AudioRouting.Kind.USB
            outputs.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
            } -> AudioRouting.Kind.BLUETOOTH
            outputs.any { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET } ->
                AudioRouting.Kind.WIRED
            outputs.any { it.type == AudioDeviceInfo.TYPE_HDMI } -> AudioRouting.Kind.HDMI
            outputs.any { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER } -> AudioRouting.Kind.PHONE
            else -> AudioRouting.Kind.OTHER
        }
    }
}
