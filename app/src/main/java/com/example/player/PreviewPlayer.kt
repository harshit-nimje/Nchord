package com.example.player

import android.content.Context
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.remote.PreviewCard

/** One prepared player per visible card, so the next clip starts instantly. Main thread only. */
class PreviewPlayer(private val context: Context) {
    private val players = HashMap<String, ExoPlayer>()
    private var current: ExoPlayer? = null

    fun show(cards: List<PreviewCard>) {
        val keep = cards.take(3)
        (players.keys - keep.map { it.track.id }.toSet()).forEach { players.remove(it)?.release() }
        keep.forEach { card ->
            players.getOrPut(card.track.id) {
                ExoPlayer.Builder(context).build().apply {
                    val music = AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build()
                    setAudioAttributes(music, true)
                    setMediaItem(MediaItem.fromUri(card.previewUrl))
                    prepare()
                }
            }
        }
        val next = keep.firstOrNull()?.let { players[it.track.id] }
        if (next !== current) {
            current?.pause()
            current = next
            next?.seekTo(0L)
            next?.play()
        }
    }

    fun toggle() {
        val p = current ?: return
        when {
            p.playbackState == Player.STATE_ENDED -> { p.seekTo(0L); p.play() }
            p.playerError != null -> { p.prepare(); p.play() }
            p.playWhenReady -> p.pause()
            else -> p.play()
        }
    }

    fun pause() { current?.pause() }

    /** Fraction played (clip capped at 30 s) and whether sound is on. */
    fun state(): Pair<Float, Boolean> {
        val p = current ?: return 0f to false
        if (p.currentPosition >= 30_000L) p.pause()
        val length = p.duration.takeIf { it > 0L }?.coerceAtMost(30_000L) ?: 30_000L
        return (p.currentPosition.toFloat() / length).coerceIn(0f, 1f) to p.isPlaying
    }

    fun release() {
        players.values.forEach { it.release() }
        players.clear()
        current = null
    }
}
