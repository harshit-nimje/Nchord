package com.example.player

import android.media.AudioDeviceInfo
import kotlinx.coroutines.flow.MutableStateFlow

/** The output the listener picked; null lets Android route. */
object AudioOutput {
    val preferred = MutableStateFlow<AudioDeviceInfo?>(null)
}
