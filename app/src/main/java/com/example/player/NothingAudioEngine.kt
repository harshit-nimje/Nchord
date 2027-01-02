package com.example.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaMetadata
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import com.example.audio.AudioDsp
import com.example.audio.AudioDspRenderersFactory
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.core.net.toUri
import com.example.data.model.AudioQualityTier
import com.example.data.model.AudioSourceType
import com.example.data.model.StreamQualityTelemetry
import com.example.data.model.TrackItem
import com.example.data.remote.NetworkModule
import com.example.data.remote.ResolvedStreamResult
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileInputStream

private val IDLE_SPECTRUM = List(12) { 0.08f }
private val IDLE_SIX_BANDS = List(6) { 0.08f }
private const val LONG_INTERRUPTION_MS = 10 * 60_000L
private const val RECONNECT_MS = 2 * 60_000L

@Immutable
data class AudioEngineState(
    val currentTrack: TrackItem? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val audioSessionId: Int = 0,
    val streamTelemetry: StreamQualityTelemetry = StreamQualityTelemetry(),
    val glyphSpectrum: List<Float> = IDLE_SPECTRUM,
    val sixBandSpectrum: List<Float> = IDLE_SIX_BANDS,
    val beatMap: com.example.domain.BeatMap? = null,
    val errorMessage: String? = null
)

class NothingAudioEngine(private val context: Context) {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val artworkCache = LruCache<String, Bitmap>(16)
    private val localStreamProxy = LocalAudioStreamProxy(NetworkModule.okHttpClient)
    private var analyzer: TrackAnalyzer? = null
    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private var player: ExoPlayer? = null
    /** start()/seekTo() before the player reports STATE_READY puts ExoPlayer into an error state. */
    private var isPrepared = false
    private var pauseRequested = false
    private var resumeAtMs = 0L
    private var truncationRetried = false
    /** Fade in/out length at track edges; 0 = off. Fade only, tracks don't overlap. */
    var fadeMs: Long = 0L

    // setWakeMode covers playback; these cover the gap between tracks and keep Wi-Fi up with screen off.
    private val transitionLock = (context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)
        ?.newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "nchord:transition")
        ?.apply { setReferenceCounted(false) }
    @Suppress("DEPRECATION")
    private val wifiLock = (context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? android.net.wifi.WifiManager)
        ?.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "nchord:stream")
        ?.apply { setReferenceCounted(false) }

    private fun holdLocks() {
        runCatching { transitionLock?.acquire(60_000L) }
        runCatching { wifiLock?.acquire() }
    }

    private fun dropLocks() {
        runCatching { if (transitionLock?.isHeld == true) transitionLock.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock.release() }
    }
    private var progressJob: Job? = null
    private var prepareWatchdogJob: Job? = null
    private var artworkLoadJob: Job? = null
    private var activeSessionToken: Long = 0L
    private var desiredSpeed: Float = 1.0f
    private var currentArtworkBitmap: Bitmap? = null
    private var smoothedBands = FloatArray(12) { 0.08f }

    private var hasAudioFocus: Boolean = false
    private var resumeOnFocusGain: Boolean = false
    private var isDucked: Boolean = false
    private var noisyReceiverRegistered: Boolean = false
    @Volatile private var pendingSeekTargetMs: Long = -1L
    @Volatile private var pendingSeekDeadlineElapsedMs: Long = 0L

    private val playbackAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_ALL)
            }
        }
        .build()

    /** The same music/media attributes, in Media3's own type. */
    private val media3AudioAttributes: androidx.media3.common.AudioAttributes =
        androidx.media3.common.AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        engineScope.launch {
            handleAudioFocusChange(focusChange)
        }
    }

    private val audioFocusRequest: AudioFocusRequest? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(playbackAudioAttributes)
                .setAcceptsDelayedFocusGain(true)
                .setWillPauseWhenDucked(false)
                .setOnAudioFocusChangeListener(audioFocusChangeListener)
                .build()
        } else {
            null
        }

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                engineScope.launch {
                    val wasPlaying = _state.value.isPlaying
                    pauseInternal(abandonFocus = true, clearResumeFlag = true)
                    if (wasPlaying) unpluggedAt = SystemClock.elapsedRealtime()
                }
            }
        }
    }

    private var unpluggedAt = 0L
    var onTrackEnded: (() -> Unit)? = null
    var onSkipPrevious: (() -> Unit)? = null
    var onSkipNext: (() -> Unit)? = null
    var onStreamError: ((TrackItem) -> Unit)? = null

    private var mediaSession: MediaSession? = runCatching {
        MediaSession(context, "NchordMediaSession").apply {
            setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    if (!_state.value.isPlaying) togglePlayPause()
                }

                override fun onPause() {
                    if (_state.value.isPlaying) togglePlayPause()
                }

                override fun onSkipToNext() {
                    onSkipNext?.invoke()
                }

                override fun onSkipToPrevious() {
                    onSkipPrevious?.invoke() ?: seekTo(0L)
                }

                override fun onSeekTo(pos: Long) {
                    seekTo(pos)
                }
            })
            isActive = true
        }
    }.getOrNull()

    init {
        engineScope.launch { AudioOutput.preferred.collect { player?.setPreferredAudioDevice(it); com.example.audio.OutputCapability.refresh(context) } }
        audioManager?.registerAudioDeviceCallback(object : android.media.AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out android.media.AudioDeviceInfo>) {
                com.example.audio.OutputCapability.refresh(context)
                val headset = added.any {
                    it.isSink && (it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET)
                }
                // Headphones back soon after they dropped: carry on.
                if (!headset || unpluggedAt == 0L || SystemClock.elapsedRealtime() - unpluggedAt > RECONNECT_MS) return
                engineScope.launch {
                    delay(1_200L) // let the audio route settle
                    if (unpluggedAt != 0L && !_state.value.isPlaying) togglePlayPause()
                }
            }

            override fun onAudioDevicesRemoved(removed: Array<out android.media.AudioDeviceInfo>) {
                if (removed.any { it.id == AudioOutput.preferred.value?.id }) AudioOutput.preferred.value = null
                com.example.audio.OutputCapability.refresh(context)
            }
        }, null)
        NothingMediaPlaybackService.actionHandler = { action ->
            engineScope.launch {
                when (action) {
                    NothingMediaPlaybackService.ACTION_PREV -> onSkipPrevious?.invoke() ?: seekTo(0L)
                    NothingMediaPlaybackService.ACTION_PLAY_PAUSE -> togglePlayPause()
                    NothingMediaPlaybackService.ACTION_NEXT -> onSkipNext?.invoke()
                }
            }
        }
    }

    private fun syncSystemMediaSession(
        track: TrackItem?,
        isPlaying: Boolean,
        posMs: Long,
        durMs: Long,
        publishNotification: Boolean = true
    ) {
        val ms = mediaSession ?: return
        if (track == null) {
            ms.isActive = false
            NothingMediaPlaybackService.dismiss(context)
            return
        }
        runCatching {
            val metaBuilder = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, track.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, track.album.ifBlank { "Nchord" })
                .putLong(MediaMetadata.METADATA_KEY_DURATION, durMs.coerceAtLeast(1L))
            currentArtworkBitmap?.let { bmp ->
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, bmp)
                metaBuilder.putBitmap(MediaMetadata.METADATA_KEY_ART, bmp)
            }
            ms.setMetadata(metaBuilder.build())

            val state = PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO
                )
                .setState(
                    if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    posMs.coerceAtLeast(0L),
                    if (isPlaying) desiredSpeed else 0f
                )
                .build()
            ms.setPlaybackState(state)
            ms.isActive = true

            if (publishNotification) {
                NothingMediaPlaybackService.publishMediaNotification(
                    context = context,
                    sessionToken = ms.sessionToken,
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    artworkBitmap = currentArtworkBitmap,
                    isPlaying = isPlaying
                )
            }
        }
    }

    private fun loadNotificationArtworkAsync(track: TrackItem, expectedToken: Long) {
        artworkLoadJob?.cancel()
        val artUrl = track.artworkUrl.trim()
        if (artUrl.isBlank()) {
            currentArtworkBitmap = null
            return
        }
        artworkCache.get(artUrl)?.let { cached ->
            currentArtworkBitmap = cached
            return
        }
        currentArtworkBitmap = null
        artworkLoadJob = cleanupScope.launch {
            val bmp = runCatching {
                val req = Request.Builder().url(artUrl).get().build()
                NetworkModule.okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.bytes() ?: return@use null
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
                }
            }.getOrNull()
            if (bmp != null) {
                artworkCache.put(artUrl, bmp)
                engineScope.launch {
                    if (expectedToken == activeSessionToken && _state.value.currentTrack?.id == track.id) {
                        currentArtworkBitmap = bmp
                        val cur = _state.value
                        syncSystemMediaSession(
                            track = cur.currentTrack,
                            isPlaying = cur.isPlaying,
                            posMs = cur.currentPositionMs,
                            durMs = cur.durationMs,
                            publishNotification = true
                        )
                    }
                }
            }
        }
    }

    private val _state = MutableStateFlow(AudioEngineState())
    val state: StateFlow<AudioEngineState> = _state.asStateFlow()

    /**
     * Frame-0 UI feedback: immediately reflects the selected track in Mini-Player & Player Deck
     * without falsely claiming lossless bitrate before the stream is resolved.
     */
    fun prepareImmediateFeedback(
        track: TrackItem,
        qualityTier: AudioQualityTier = AudioQualityTier.LOSSLESS_LDAC
    ) {
        val token = ++activeSessionToken
        resumeOnFocusGain = false
        pendingSeekTargetMs = -1L
        releasePlayerOnly()
        holdLocks()
        pauseRequested = false
        resumeAtMs = 0L
        truncationRetried = false
        smoothedBands = FloatArray(12) { 0.08f }
        loadNotificationArtworkAsync(track, token)
        _state.value = AudioEngineState(
            currentTrack = track,
            isPlaying = false,
            isBuffering = true,
            currentPositionMs = 0L,
            durationMs = track.durationMs.coerceAtLeast(60_000L),
            playbackSpeed = desiredSpeed,
            streamTelemetry = StreamQualityTelemetry(
                tier = qualityTier,
                codecLabel = "Resolving…",
                containerLabel = "Stream",
                bitrateKbps = 0,
                sampleRateHz = 44_100,
                bitDepth = 16,
                outputRoute = queryHardwareOutputRoute()
            ),
            glyphSpectrum = IDLE_SPECTRUM,
            sixBandSpectrum = IDLE_SIX_BANDS,
            errorMessage = null
        )
    }

    // ---- Spotify backend: same state and controls, audio lives in SpotifyWebPlayer ----
    private var isRemote = false
    private var remoteUri: String? = null
    private var remoteEnded = false
    private var remoteAnchorMs = 0L
    private var remoteAnchorAt = 0L

    /** Instant feedback for a Spotify play; the SDK's state events take over from here. */
    fun prepareRemote(track: TrackItem, spotifyPremium: Boolean = true) {
        prepareImmediateFeedback(track)
        isRemote = true
        remoteEnded = false
        // The quality readout is Spotify's own stream, not our analysis copy.
        _state.value = _state.value.copy(
            playbackSpeed = 1f,
            beatMap = null,
            durationMs = track.durationMs,
            streamTelemetry = StreamQualityTelemetry(
                tier = AudioQualityTier.LOSSLESS_LDAC,
                codecLabel = "Spotify AAC",
                containerLabel = "Spotify",
                bitrateKbps = if (spotifyPremium) 320 else 160,
                sampleRateHz = 44_100,
                bitDepth = 16,
                outputRoute = queryHardwareOutputRoute()
            )
        )
    }

    /**
     * Spotify mode: analyse our own low-bitrate copy of the same song, so the beat waves and the
     * spectrum still run while Spotify owns the audio. No audio is played from it.
     */
    fun startRemoteAnalysis(track: TrackItem, resolved: ResolvedStreamResult) {
        if (!isRemote) return
        val url = resolved.url ?: return
        if (_state.value.currentTrack?.id != track.id) return
        // One whole pass at the start of the song, no partial maps: nothing decodes while it plays.
        (analyzer ?: TrackAnalyzer(context.applicationContext, engineScope).also { analyzer = it })
            .start(track.id, url, resolved.requestHeaders, progressive = false)
    }

    /** Leaves the deck: stop decoding, the backdrop falls back to the plain field. */
    fun stopRemoteAnalysis() {
        if (isRemote) analyzer?.stop()
    }

    /** Only events for this uri count, so late events from the previous song are ignored. */
    fun expectRemote(uri: String) {
        remoteUri = uri
        com.example.player.SpotifyWebPlayer.onState = { s -> engineScope.launch { onRemoteState(s) } }
    }

    private fun onRemoteState(s: SpotifyWebPlayer.State) {
        if (!isRemote || s.uri != remoteUri) return
        val now = _state.value
        if (now.isBuffering && s.paused && s.positionMs == 0L) return
        val duration = s.durationMs.takeIf { it > 0L } ?: now.durationMs
        if (s.paused && s.positionMs == 0L && now.isPlaying && !remoteEnded &&
            (s.ended || now.currentPositionMs > duration - 3_000L)
        ) {
            remoteEnded = true
            setRemote(false, duration, duration)
            onTrackEnded?.invoke()
            return
        }
        if (remoteEnded && s.paused) return
        if (pauseRequested && !s.paused) {
            pauseRequested = false
            SpotifyWebPlayer.command("pause")
            setRemote(false, s.positionMs, duration)
            return
        }
        setRemote(!s.paused, s.positionMs, duration)
    }

    private fun setRemote(playing: Boolean, positionMs: Long, durationMs: Long = _state.value.durationMs) {
        val changed = playing != _state.value.isPlaying || _state.value.isBuffering
        remoteAnchorMs = positionMs
        remoteAnchorAt = SystemClock.elapsedRealtime()
        _state.value = _state.value.copy(
            isPlaying = playing, isBuffering = false, currentPositionMs = positionMs,
            durationMs = durationMs, errorMessage = null
        )
        progressJob?.cancel()
        if (playing) progressJob = engineScope.launch {
            while (isActive) {
                delay(250L)
                val at = remoteAnchorMs + SystemClock.elapsedRealtime() - remoteAnchorAt
                val pos = at.coerceAtMost(_state.value.durationMs)
                // Spotify mode: beats come from our own analysis of the same song, in its timeline.
                val map = _state.value.currentTrack?.let { analyzer?.mapFor(it.id) }
                val levels = map?.levelsAt(pos)
                _state.value = _state.value.copy(
                    currentPositionMs = pos,
                    beatMap = map,
                    glyphSpectrum = if (levels == null) IDLE_SPECTRUM else List(12) { levels[it / 4] },
                    sixBandSpectrum = if (levels == null) IDLE_SIX_BANDS else List(6) { levels[it / 2] }
                )
            }
        }
        if (changed) {
            if (playing) { holdLocks(); registerBecomingNoisyReceiver() } else dropLocks()
        }
        syncSystemMediaSession(_state.value.currentTrack, playing, positionMs, durationMs, publishNotification = changed)
    }

    /** Where the next prepared stream should start. */
    fun resumeFrom(positionMs: Long) {
        resumeAtMs = positionMs
    }

    fun playTrack(
        track: TrackItem,
        resolved: ResolvedStreamResult,
        qualityTier: AudioQualityTier = AudioQualityTier.LOSSLESS_LDAC,
        bitPerfectUsb: Boolean = true,
        allowRetryCallback: Boolean = true
    ) {
        val myToken = ++activeSessionToken
        resumeOnFocusGain = false
        releasePlayerOnly()
        holdLocks()

        val resolvedUrl = resolved.url
        if (resolvedUrl.isNullOrBlank()) {
            if (allowRetryCallback && onStreamError != null) {
                onStreamError?.invoke(track)
            } else {
                _state.value = _state.value.copy(
                    currentTrack = track,
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Full stream unavailable for this track"
                )
            }
            return
        }

        loadNotificationArtworkAsync(track, myToken)
        AudioDsp.currentTrackId = track.id
        com.example.audio.SpatialAudioProcessor.speakerOutput =
            com.example.audio.OutputRoute.kindOf(context) == com.example.audio.AudioRouting.Kind.PHONE

        val routeName = queryHardwareOutputRoute(bitPerfectUsb)
        val telemetry = StreamQualityTelemetry(
            tier = qualityTier,
            codecLabel = resolved.codecLabel,
            containerLabel = resolved.containerLabel,
            bitrateKbps = resolved.bitrateKbps,
            sampleRateHz = resolved.sampleRateHz,
            bitDepth = resolved.bitDepth,
            outputRoute = routeName
        )

        _state.value = AudioEngineState(
            currentTrack = track,
            isPlaying = false,
            isBuffering = true,
            currentPositionMs = 0L,
            durationMs = resolved.durationMs.coerceAtLeast(60_000L),
            playbackSpeed = desiredSpeed,
            streamTelemetry = telemetry,
            glyphSpectrum = IDLE_SPECTRUM,
            sixBandSpectrum = IDLE_SIX_BANDS,
            errorMessage = null
        )

        try {
            val exo = ExoPlayer.Builder(context.applicationContext)
                .setRenderersFactory(
                    AudioDspRenderersFactory(
                        context.applicationContext,
                        AudioDsp.equalizer,
                        AudioDsp.spatial,
                        AudioDsp.loudness,
                    )
                )
                .setAudioAttributes(media3AudioAttributes, false)
                .setHandleAudioBecomingNoisy(false)
                .build()
            exo.setWakeMode(C.WAKE_MODE_LOCAL)
            exo.setPreferredAudioDevice(AudioOutput.preferred.value)

            val listenerFor = { p: ExoPlayer ->
                playerListener(p, myToken, track, resolved, resolvedUrl, telemetry, qualityTier, bitPerfectUsb, allowRetryCallback)
            }
            exo.addListener(listenerFor(exo))
            exo.setMediaSource(buildMediaSource(context, track.id, resolvedUrl, resolved.requestHeaders))
            player = exo
            exo.prepare()

            // 15s watchdog prevents silent socket hangs during prepare()
            prepareWatchdogJob = engineScope.launch {
                delay(15_000L)
                if (myToken == activeSessionToken && _state.value.isBuffering && !_state.value.isPlaying) {
                    Log.w("NothingAudioEngine", "prepare watchdog timeout — cascading to alternate engine")
                    releasePlayerOnly()
                    if (allowRetryCallback && onStreamError != null) {
                        onStreamError?.invoke(track)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("NothingAudioEngine", "Failed starting ExoPlayer", e)
            val isAlreadyLoopback = resolvedUrl.startsWith("http://127.0.0.1:", ignoreCase = true)
            if (!isAlreadyLoopback && resolvedUrl.startsWith("http", ignoreCase = true)) {
                tryLoopbackProxyPlaybackFallback(
                    myToken = myToken,
                    track = track,
                    resolved = resolved,
                    qualityTier = qualityTier,
                    bitPerfectUsb = bitPerfectUsb
                )
            } else if (allowRetryCallback && onStreamError != null) {
                onStreamError?.invoke(track)
            } else {
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = e.localizedMessage ?: "Audio engine error"
                )
            }
        }
    }

    private fun playerListener(
        exo: ExoPlayer,
        myToken: Long,
        track: TrackItem,
        resolved: ResolvedStreamResult,
        resolvedUrl: String,
        telemetry: StreamQualityTelemetry,
        qualityTier: AudioQualityTier,
        bitPerfectUsb: Boolean,
        allowRetryCallback: Boolean
    ): Player.Listener = object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (myToken != activeSessionToken) return
                    when (playbackState) {
                        Player.STATE_BUFFERING ->
                            _state.value = _state.value.copy(isBuffering = true)

                        Player.STATE_READY -> {
                            if (isPrepared) {
                                _state.value = _state.value.copy(isBuffering = false)
                                return
                            }
                            isPrepared = true
                            (analyzer ?: TrackAnalyzer(context.applicationContext, engineScope).also { analyzer = it })
                                .start(track.id, resolvedUrl, resolved.requestHeaders)
                            prepareWatchdogJob?.cancel()
                            val actualDur = exo.duration
                                .takeIf { it != C.TIME_UNSET && it > 0L } ?: resolved.durationMs
                            applyPlaybackSpeedInternal(exo, desiredSpeed)
                            if (resumeAtMs > 0L) {
                                exo.seekTo(resumeAtMs)
                                resumeAtMs = 0L
                            }
                            val grantedFocus = !pauseRequested && requestAudioFocusForPlayback()
                            val activeTrack = track.copy(durationMs = actualDur)
                            if (grantedFocus) {
                                isDucked = false
                                exo.volume = 1.0f
                                exo.play()
                                registerBecomingNoisyReceiver()
                                val sessionId = runCatching { exo.audioSessionId }.getOrDefault(0)
                                _state.value = _state.value.copy(
                                    currentTrack = activeTrack,
                                    isPlaying = true,
                                    isBuffering = false,
                                    durationMs = actualDur,
                                    audioSessionId = sessionId,
                                    streamTelemetry = telemetry.copy(outputRoute = queryHardwareOutputRoute(bitPerfectUsb)),
                                    errorMessage = null
                                )
                                syncSystemMediaSession(activeTrack, true, 0L, actualDur, publishNotification = true)
                                startProgressTelemetry()
                            } else {
                                // Delayed focus or active call — stay prepared and paused cleanly
                                resumeOnFocusGain = !pauseRequested
                                if (pauseRequested) dropLocks()
                                val sessionId = runCatching { exo.audioSessionId }.getOrDefault(0)
                                _state.value = _state.value.copy(
                                    currentTrack = activeTrack,
                                    isPlaying = false,
                                    isBuffering = false,
                                    durationMs = actualDur,
                                    audioSessionId = sessionId,
                                    streamTelemetry = telemetry.copy(outputRoute = queryHardwareOutputRoute(bitPerfectUsb)),
                                    errorMessage = null
                                )
                                syncSystemMediaSession(activeTrack, false, 0L, actualDur, publishNotification = true)
                            }
                        }

                        Player.STATE_ENDED -> {
                            // A dropped connection can look like "completed": resume once from where it cut.
                            val at = _state.value.currentPositionMs
                            val full = exo.duration.takeIf { it != C.TIME_UNSET } ?: 0L
                            if (!truncationRetried && resolvedUrl.startsWith("http") && full > 0L && full - at > 10_000L) {
                                truncationRetried = true
                                resumeAtMs = at
                                playTrack(track, resolved, qualityTier, bitPerfectUsb, allowRetryCallback)
                                return
                            }
                            unregisterBecomingNoisyReceiver()
                            _state.value = _state.value.copy(
                                isPlaying = false,
                                currentPositionMs = _state.value.durationMs,
                                glyphSpectrum = IDLE_SPECTRUM,
                                sixBandSpectrum = IDLE_SIX_BANDS
                            )
                            progressJob?.cancel()
                            dropLocks()
                            if (resolvedUrl.startsWith("http") && resolved.containerLabel != PlayCache.LABEL) {
                                cleanupScope.launch {
                                    PlayCache.remember(
                                        context.applicationContext, track.id, resolved, resolvedUrl,
                                        httpFactory(resolved.requestHeaders)
                                    )
                                }
                            }
                            onTrackEnded?.invoke()
                            // Nothing followed: hand audio focus back so other apps can carry on.
                            if (!_state.value.isPlaying && !_state.value.isBuffering) abandonAudioFocusInternal()
                        }
                    }
                }

                override fun onPositionDiscontinuity(
                    oldPosition: Player.PositionInfo,
                    newPosition: Player.PositionInfo,
                    reason: Int,
                ) {
                    if (myToken != activeSessionToken) return
                    if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                        pendingSeekTargetMs = -1L
                        _state.value = _state.value.copy(
                            currentPositionMs = exo.currentPosition.coerceAtLeast(0L)
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (myToken != activeSessionToken) return
                    Log.e("NothingAudioEngine", "ExoPlayer error code=${error.errorCode} message=${error.message}")
                    if (resolved.containerLabel == PlayCache.LABEL) PlayCache.forget(context.applicationContext, track.id)
                    // Retries continue from here, not 0:00.
                    resumeAtMs = maxOf(resumeAtMs, _state.value.currentPositionMs)
                    prepareWatchdogJob?.cancel()
                    progressJob?.cancel()
                    unregisterBecomingNoisyReceiver()
                    val isAlreadyLoopback = resolvedUrl.startsWith("http://127.0.0.1:", ignoreCase = true)
                    if (!isAlreadyLoopback && resolvedUrl.startsWith("http", ignoreCase = true)) {
                        tryLoopbackProxyPlaybackFallback(
                            myToken = myToken,
                            track = track,
                            resolved = resolved,
                            qualityTier = qualityTier,
                            bitPerfectUsb = bitPerfectUsb
                        )
                    } else if (allowRetryCallback && onStreamError != null) {
                        onStreamError?.invoke(track)
                    } else {
                        dropLocks()
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Playback interrupted (${error.errorCode})"
                        )
                        syncSystemMediaSession(
                            track = _state.value.currentTrack,
                            isPlaying = false,
                            posMs = _state.value.currentPositionMs,
                            durMs = _state.value.durationMs,
                            publishNotification = true
                        )
                    }
                }
            }

    private var upgradeJob: Job? = null

    /** Gives up on a pending track without skipping it. */
    fun fail(message: String) {
        releasePlayerOnly()
        dropLocks()
        _state.value = _state.value.copy(isPlaying = false, isBuffering = false, errorMessage = message)
    }

    /** Buffers [resolved] on a silent second player ahead of the playhead, then crossfades to it. */
    fun upgradeStream(trackId: String, resolved: ResolvedStreamResult, qualityTier: AudioQualityTier, bitPerfectUsb: Boolean) {
        val url = resolved.url ?: return
        val old = player ?: return
        val track = _state.value.currentTrack?.takeIf { it.id == trackId } ?: return
        if (!isPrepared || old.duration - old.currentPosition < 25_000L) return
        val token = activeSessionToken
        upgradeJob?.cancel()
        upgradeJob = engineScope.launch {
            val chain = AudioDsp.newChain()
            val next = ExoPlayer.Builder(context.applicationContext)
                .setRenderersFactory(
                    AudioDspRenderersFactory(context.applicationContext, chain.equalizer, chain.spatial, chain.loudness)
                )
                .setAudioAttributes(media3AudioAttributes, false)
                .setHandleAudioBecomingNoisy(false)
                .build()
            var adopted = false
            try {
                next.setWakeMode(C.WAKE_MODE_LOCAL)
                next.volume = 0f
                next.setPreferredAudioDevice(AudioOutput.preferred.value)
                var target = old.currentPosition + 4_000L
                next.setMediaSource(buildMediaSource(context, trackId, url, resolved.requestHeaders))
                next.seekTo(target)
                next.prepare()
                for (attempt in 0..1) {
                    var waited = 0
                    while (next.playbackState != Player.STATE_READY) {
                        if (next.playerError != null || waited > 12_000) return@launch
                        delay(50L)
                        waited += 50
                    }
                    if (old.currentPosition < target) break
                    if (attempt == 1) return@launch
                    target = old.currentPosition + 8_000L
                    next.seekTo(target)
                }
                // A different cut of the song would jump audibly.
                if (abs(next.duration - old.duration) > 2_500L) return@launch
                while (old.isPlaying && old.currentPosition < target - 60L) {
                    if (old.currentPosition < target - 10_000L) return@launch // user seeked back
                    delay(10L)
                }
                if (token != activeSessionToken) return@launch
                val playing = old.isPlaying
                if (!playing || abs(old.currentPosition - target) > 500L) next.seekTo(old.currentPosition)
                next.setPlaybackSpeed(desiredSpeed)
                val volume = old.volume
                progressJob?.cancel()
                if (playing) {
                    next.play()
                    for (step in 1..8) {
                        next.volume = volume * step / 8f
                        old.volume = volume * (8 - step) / 8f
                        delay(20L)
                    }
                    if (!old.playWhenReady) next.pause()
                } else {
                    next.volume = volume
                }
                val telemetry = _state.value.streamTelemetry.copy(
                    codecLabel = resolved.codecLabel,
                    containerLabel = resolved.containerLabel,
                    bitrateKbps = resolved.bitrateKbps,
                    sampleRateHz = resolved.sampleRateHz,
                    bitDepth = resolved.bitDepth
                )
                next.addListener(
                    playerListener(next, token, track, resolved, url, telemetry, qualityTier, bitPerfectUsb, true)
                )
                player = next
                adopted = true
                AudioDsp.adopt(chain)
                old.release()
                _state.value = _state.value.copy(
                    currentTrack = track.copy(
                        audioStreamUrl = url,
                        streamQualityBadge = "${resolved.codecLabel} • ${resolved.bitrateKbps}k"
                    ),
                    streamTelemetry = telemetry,
                    audioSessionId = next.audioSessionId
                )
                startProgressTelemetry()
            } finally {
                if (!adopted) next.release()
            }
        }
    }

    /**
     * When Android's native Stagefright HTTP client rejects a valid CDN URL (e.g. TLS cipher,
     * custom header, or chunked redirect), route the stream progressively through [localStreamProxy]
     * on `127.0.0.1` with native HTTP `Range` support instead of blocking on a full-file download.
     */
    private fun tryLoopbackProxyPlaybackFallback(
        myToken: Long,
        track: TrackItem,
        resolved: ResolvedStreamResult,
        qualityTier: AudioQualityTier,
        bitPerfectUsb: Boolean
    ) {
        if (myToken != activeSessionToken) return
        val streamUrl = resolved.url ?: return
        val proxyUrl = localStreamProxy.registerStream(
            streamKey = "tok_${myToken}_${track.id.hashCode()}",
            upstreamUrl = streamUrl,
            headers = resolved.requestHeaders
        )
        if (proxyUrl != null) {
            playTrack(
                track = track,
                resolved = resolved.copy(url = proxyUrl, requestHeaders = emptyMap()),
                qualityTier = qualityTier,
                bitPerfectUsb = bitPerfectUsb,
                allowRetryCallback = true
            )
        } else if (onStreamError != null) {
            onStreamError?.invoke(track)
        } else {
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = "Unable to open local stream relay"
            )
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        desiredSpeed = clamped
        val mp = player
        if (mp != null && _state.value.isPlaying) {
            applyPlaybackSpeedInternal(mp, clamped)
        }
        _state.value = _state.value.copy(playbackSpeed = clamped)
        val cur = _state.value
        if (cur.currentTrack != null) {
            syncSystemMediaSession(
                track = cur.currentTrack,
                isPlaying = cur.isPlaying,
                posMs = cur.currentPositionMs,
                durMs = cur.durationMs,
                publishNotification = false
            )
        }
    }

    private fun applyPlaybackSpeedInternal(player: ExoPlayer, speed: Float) {
        runCatching { player.setPlaybackSpeed(speed) }
    }

    private fun requestAudioFocusForPlayback(): Boolean {
        val am = audioManager ?: return true
        if (hasAudioFocus) return true
        val req = audioFocusRequest
        val res = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(
                audioFocusChangeListener,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN
            )
        }
        hasAudioFocus = res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return hasAudioFocus
    }

    private fun abandonAudioFocusInternal() {
        val am = audioManager ?: return
        if (!hasAudioFocus && !resumeOnFocusGain) return
        hasAudioFocus = false
        val req = audioFocusRequest
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
            runCatching { am.abandonAudioFocusRequest(req) }
        } else {
            @Suppress("DEPRECATION")
            runCatching { am.abandonAudioFocus(audioFocusChangeListener) }
        }
    }

    private fun registerBecomingNoisyReceiver() {
        if (noisyReceiverRegistered) return
        try {
            val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(becomingNoisyReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(becomingNoisyReceiver, filter)
            }
            noisyReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterBecomingNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        noisyReceiverRegistered = false
        try {
            context.unregisterReceiver(becomingNoisyReceiver)
        } catch (_: IllegalArgumentException) {
        }
    }

    private fun pauseInternal(abandonFocus: Boolean, clearResumeFlag: Boolean) {
        if (isRemote) {
            if (_state.value.isPlaying) togglePlayPause()
            return
        }
        val mp = player ?: return
        if (clearResumeFlag) {
            resumeOnFocusGain = false
        }
        unregisterBecomingNoisyReceiver()
        if (abandonFocus) {
            abandonAudioFocusInternal()
        }
        try {
            if (isPrepared && mp.isPlaying) {
                mp.pause()
            }
            dropLocks()
            progressJob?.cancel()
            val pos = runCatching { mp.currentPosition }.getOrDefault(_state.value.currentPositionMs)
            _state.value = _state.value.copy(
                isPlaying = false,
                currentPositionMs = pos,
                glyphSpectrum = IDLE_SPECTRUM,
                sixBandSpectrum = IDLE_SIX_BANDS
            )
            syncSystemMediaSession(
                track = _state.value.currentTrack,
                isPlaying = false,
                posMs = pos,
                durMs = _state.value.durationMs,
                publishNotification = true
            )
        } catch (_: Exception) {
        }
    }

    private fun resumeInternal(): Boolean {
        val mp = player ?: return false
        if (!requestAudioFocusForPlayback()) {
            resumeOnFocusGain = true
            return false
        }
        return try {
            isDucked = false
            runCatching { mp.volume = 1.0f }
            holdLocks()
            mp.play()
            applyPlaybackSpeedInternal(mp, desiredSpeed)
            registerBecomingNoisyReceiver()
            val sessionId = runCatching { mp.audioSessionId }.getOrDefault(_state.value.audioSessionId)
            val pos = runCatching { mp.currentPosition }.getOrDefault(_state.value.currentPositionMs)
            _state.value = _state.value.copy(
                isPlaying = true,
                currentPositionMs = pos,
                audioSessionId = sessionId
            )
            syncSystemMediaSession(
                track = _state.value.currentTrack,
                isPlaying = true,
                posMs = pos,
                durMs = _state.value.durationMs,
                publishNotification = true
            )
            startProgressTelemetry()
            true
        } catch (_: Exception) {
            false
        }
    }

    private var interruptedAt = 0L

    private fun handleAudioFocusChange(focusChange: Int) {
        val mp = player ?: return
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                // Another app took over while this song was still loading: stay quiet.
                if (!isPrepared) pauseRequested = true
                pauseInternal(abandonFocus = true, clearResumeFlag = true)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                val wasPlaying = _state.value.isPlaying || runCatching { mp.isPlaying }.getOrDefault(false)
                if (wasPlaying) {
                    resumeOnFocusGain = true
                    interruptedAt = SystemClock.elapsedRealtime()
                    pauseInternal(abandonFocus = false, clearResumeFlag = false)
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (_state.value.isPlaying) {
                    isDucked = true
                    runCatching { mp.volume = 0.22f }
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                hasAudioFocus = true
                if (isDucked) {
                    isDucked = false
                    runCatching { mp.volume = 1.0f }
                }
                if (resumeOnFocusGain && !_state.value.isPlaying) {
                    resumeOnFocusGain = false
                    val away = if (interruptedAt > 0L) SystemClock.elapsedRealtime() - interruptedAt else 0L
                    interruptedAt = 0L
                    // After a long call or video, starting by itself would be a surprise.
                    if (away > LONG_INTERRUPTION_MS) return
                    // Step back a little so the words cut off by the interruption are heard.
                    if (away > 3_000L && isPrepared) seekTo((mp.currentPosition - 1_500L).coerceAtLeast(0L))
                    resumeInternal()
                }
            }
        }
    }

    fun togglePlayPause(): Boolean {
        unpluggedAt = 0L
        if (isRemote) {
            val now = _state.value
            if (now.isBuffering) {
                pauseRequested = !pauseRequested
                return false
            }
            val play = !now.isPlaying
            if (play) remoteEnded = false
            SpotifyWebPlayer.command(if (play) "resume" else "pause")
            setRemote(play, now.currentPositionMs)
            return play
        }
        if (!isPrepared) {
            // Still loading: remember the intent instead of dropping the tap.
            if (_state.value.isBuffering) pauseRequested = !pauseRequested
            return false
        }
        pauseRequested = false
        val mp = player ?: return false
        val currentlyPlaying = runCatching { mp.isPlaying }.getOrDefault(_state.value.isPlaying)
        return if (currentlyPlaying) {
            pauseInternal(abandonFocus = true, clearResumeFlag = true)
            false
        } else {
            resumeOnFocusGain = false
            resumeInternal()
        }
    }

    fun seekTo(positionMs: Long) {
        val dur = _state.value.durationMs.coerceAtLeast(1L)
        val target = positionMs.coerceIn(0L, dur)
        if (isRemote) {
            remoteEnded = false
            SpotifyWebPlayer.command("seek", target)
            setRemote(_state.value.isPlaying, target)
            return
        }
        pendingSeekTargetMs = target
        pendingSeekDeadlineElapsedMs = SystemClock.elapsedRealtime() + 1_100L
        _state.value = _state.value.copy(currentPositionMs = target)
        val mp = player?.takeIf { isPrepared } ?: return
        try {
            mp.seekTo(target)
            syncSystemMediaSession(
                track = _state.value.currentTrack,
                isPlaying = _state.value.isPlaying,
                posMs = target,
                durMs = dur,
                publishNotification = false
            )
        } catch (_: Exception) {
            pendingSeekTargetMs = -1L
        }
    }

    private fun queryHardwareOutputRoute(bitPerfectUsb: Boolean = true): String {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                ?: return@runCatching "System Stereo"
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            when {
                outputs.any {
                    (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                        it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
                } -> {
                    val usbName = outputs.firstOrNull {
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && it.type == AudioDeviceInfo.TYPE_USB_HEADSET) ||
                            it.type == AudioDeviceInfo.TYPE_USB_DEVICE
                    }?.productName?.toString()?.takeIf { it.isNotBlank() }
                    usbName ?: "USB Audio"
                }
                outputs.any {
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && it.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
                } -> {
                    val btName = outputs.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP
                    }?.productName?.toString()?.takeIf { it.isNotBlank() }
                    "${btName ?: "Bluetooth"} • A2DP"
                }
                outputs.any {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET
                } -> "Wired 3.5mm Analog"
                else -> "Stereo Speaker"
            }
        }.getOrDefault("System Stereo")
    }

    private fun startProgressTelemetry() {
        progressJob?.cancel()
        progressJob = engineScope.launch {
            var sessionSyncCounter = 0
            while (isActive) {
                val mp = player
                if (mp != null && _state.value.isPlaying) {
                    val rawPos = runCatching { mp.currentPosition }.getOrDefault(0L)
                    val seekTarget = pendingSeekTargetMs
                    val pos = if (seekTarget >= 0L && SystemClock.elapsedRealtime() < pendingSeekDeadlineElapsedMs) {
                        if (abs(rawPos - seekTarget) <= 750L) {
                            pendingSeekTargetMs = -1L
                            rawPos
                        } else {
                            seekTarget
                        }
                    } else {
                        if (seekTarget >= 0L) pendingSeekTargetMs = -1L
                        rawPos
                    }
                    val dur = runCatching { mp.duration }.getOrNull()
                        ?.takeIf { it != C.TIME_UNSET && it > 0L } ?: _state.value.durationMs

                    val map = analyzer?.current
                    val levels = map?.levelsAt(pos)
                    val sixBands = if (levels == null) IDLE_SIX_BANDS else List(6) { levels[it / 2] }
                    val twelveBars = if (levels == null) IDLE_SPECTRUM else List(12) { levels[it / 4] }

                    if (!isDucked) {
                        val fade = fadeMs
                        val gain = if (fade > 0L) {
                            (minOf(pos, (dur - pos).coerceAtLeast(0L)).toFloat() / fade).coerceIn(0.05f, 1f)
                        } else {
                            1f
                        }
                        runCatching { mp.volume = gain }
                    }

                    _state.value = _state.value.copy(
                        currentPositionMs = pos,
                        durationMs = dur,
                        glyphSpectrum = twelveBars,
                        sixBandSpectrum = sixBands,
                        beatMap = map
                    )

                    sessionSyncCounter++
                    if (sessionSyncCounter >= 22) {
                        sessionSyncCounter = 0
                        syncSystemMediaSession(
                            track = _state.value.currentTrack,
                            isPlaying = true,
                            posMs = pos,
                            durMs = dur,
                            publishNotification = false
                        )
                    }
                }
                delay(46L)
            }
        }
    }

    private fun getVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    fun triggerDetentHaptic(enabled: Boolean) {
        if (!enabled) return
        try {
            val vibrator = getVibrator() ?: return
            if (vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(10L, 70))
                }
            }
        } catch (_: Exception) {
        }
    }

    fun triggerConfirmHaptic(enabled: Boolean) {
        if (!enabled) return
        try {
            val vibrator = getVibrator() ?: return
            if (vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(16L, 120))
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun releasePlayerOnly() {
        unpluggedAt = 0L
        if (isRemote) {
            SpotifyWebPlayer.command("pause")
            isRemote = false
            remoteUri = null
        }
        upgradeJob?.cancel()
        isPrepared = false
        prepareWatchdogJob?.cancel()
        progressJob?.cancel()
        unregisterBecomingNoisyReceiver()
        analyzer?.stop()
        val old = player
        player = null
        if (old != null) {
            // ExoPlayer must be released on the thread it was created on (the main thread).
            runCatching { old.release() }
        }
    }

    fun release() {
        if (isRemote) SpotifyWebPlayer.command("pause")
        activeSessionToken++
        isPrepared = false
        dropLocks()
        resumeOnFocusGain = false
        artworkLoadJob?.cancel()
        prepareWatchdogJob?.cancel()
        progressJob?.cancel()
        unregisterBecomingNoisyReceiver()
        abandonAudioFocusInternal()
        analyzer?.stop()
        localStreamProxy.close()
        val old = player
        player = null
        if (old != null) {
            runCatching { old.release() }
        }
        if (NothingMediaPlaybackService.actionHandler != null) {
            NothingMediaPlaybackService.actionHandler = null
        }
        NothingMediaPlaybackService.dismiss(context)
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        engineScope.cancel()
        cleanupScope.cancel()
    }

    /**
     * One MediaItem per track. http(s) goes through a data source carrying the request's own
     * headers (the stream hosts check the User-Agent); local paths and content:// stay on the
     * default data source.
     */
    private fun httpFactory(requestHeaders: Map<String, String>) =
        DefaultHttpDataSource.Factory().setDefaultRequestProperties(
            requestHeaders.ifEmpty {
                mapOf(
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36"
                )
            }
        )

    private fun buildMediaSource(
        context: Context,
        trackId: String,
        resolvedUrl: String,
        requestHeaders: Map<String, String>,
    ): MediaSource {
        val uri: Uri = when {
            resolvedUrl.startsWith("/") -> Uri.fromFile(File(resolvedUrl))
            resolvedUrl.startsWith("file://") -> Uri.parse(resolvedUrl)
            else -> resolvedUrl.toUri()
        }
        val item = MediaItem.Builder().setUri(uri).build()
        return when (uri.scheme?.lowercase()) {
            "http", "https" -> {
                val http = httpFactory(requestHeaders)
                // Playlists (HLS/DASH) are many files; only single-file streams are kept.
                val path = uri.path.orEmpty()
                val source = if (path.endsWith(".m3u8") || path.endsWith(".mpd")) http
                else PlayCache.factory(context.applicationContext, http, trackId, resolvedUrl)
                DefaultMediaSourceFactory(source).createMediaSource(item)
            }
            else -> DefaultMediaSourceFactory(context).createMediaSource(item)
        }
    }
}
