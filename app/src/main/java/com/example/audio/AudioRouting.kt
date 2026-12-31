package com.example.audio

/** Which output the sound is going to; the fidelity score deducts per route. */
object AudioRouting {
    enum class Kind { PHONE, WIRED, USB, BLUETOOTH, HDMI, OTHER }
}
