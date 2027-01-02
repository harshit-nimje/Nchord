package com.example.ui

import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.awaitAll
import com.example.data.remote.PreviewCard
import com.example.data.remote.PreviewApi
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.InAppDownloadManager
import com.example.data.local.NothingChordDatabase
import com.example.data.local.NothingPreferencesStore
import com.example.data.model.AudioQualityTier
import com.example.data.model.AudioSourceType
import com.example.data.model.CollectionPageState
import com.example.data.model.CollectionPageType
import com.example.data.model.GlyphSettings
import com.example.data.model.HomeFeedFilter
import com.example.data.model.InsightsSnapshot
import com.example.data.model.RecentGridTile
import com.example.data.model.RecentTileKind
import com.example.data.model.RepeatModeState
import com.example.data.model.ScrobblerConfigAndState
import com.example.data.model.SpotifyPlaylistSummary
import com.example.data.model.SpotifyProfileState
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import com.example.data.model.UserPlaylist
import com.example.data.repository.NothingMusicRepository
import com.example.data.repository.PinToggleOutcome
import com.example.player.AudioEngineState
import com.example.player.NothingAudioEngine
import com.example.domain.HomeUiSlice
import com.example.domain.InsightsUiSlice
import com.example.domain.buildHomeTiles
import com.example.domain.buildInsightsSnapshot
import kotlinx.coroutines.Dispatchers
import com.example.audio.AudioDsp
import com.example.data.local.HomeSnapshot
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How close to the end of the current song the next one is pre-warmed. */
private const val PREWARM_LEAD_MS = 20_000L

class NothingChordViewModel(
    private val appContext: Context,
    private val repository: NothingMusicRepository,
    private val audioEngine: NothingAudioEngine
) : ViewModel() {

    private val homeCache: com.example.data.local.HomeCache? =
        runCatching { com.example.data.local.HomeCache(appContext.applicationContext) }.getOrNull()

    private val _uiState = MutableStateFlow(NothingUiState())
    val uiState: StateFlow<NothingUiState> = _uiState.asStateFlow()

    val audioState: StateFlow<AudioEngineState> = audioEngine.state

    /**
     * Low-frequency playback banner state that ignores 12Hz `currentPositionMs` and `glyphSpectrum`
     * ticks so root screens, headers, lists, and frosted glass layers never recompose during playback.
     */
    val playbackBannerState: StateFlow<AudioEngineState> = audioEngine.state
        .map { s ->
            s.copy(
                currentPositionMs = 0L,
                glyphSpectrum = emptyList(),
                sixBandSpectrum = emptyList()
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AudioEngineState()
        )

    /**
     * Quantized progress fraction (`0.004f` steps) dedicated exclusively to the `1.5.dp` mini-player
     * progress bar so it updates ~2–3x/sec instead of invalidating the entire screen tree.
     */
    val miniProgressFraction: StateFlow<Float> = audioEngine.state
        .map { s ->
            val dur = s.durationMs.takeIf { it > 0L } ?: s.currentTrack?.durationMs ?: 0L
            if (dur <= 0L) 0f
            else {
                val raw = (s.currentPositionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                ((raw * 250f).toInt() / 250f).coerceIn(0f, 1f)
            }
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = 0f
        )

    val unplayableTrackIds: StateFlow<Set<String>> = repository.unplayableTrackIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet()
    )

    val hiddenHomePlaylistKeys: StateFlow<Set<String>> = repository.hiddenHomePlaylistKeysFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet()
    )

    val savedTracks: StateFlow<List<TrackItem>> = repository.savedTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val savedTrackIds: StateFlow<Set<String>> = repository.savedTrackIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet()
    )

    val recentScrobbles: StateFlow<List<TrackItem>> = repository.recentScrobblesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val userPlaylists: StateFlow<List<UserPlaylist>> = repository.userPlaylistsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    /** NChord-only library arrangement; none of it is sent to Spotify. */
    val libraryOrder: StateFlow<List<String>> = repository.libraryOrderFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    val libraryHidden: StateFlow<Set<String>> = repository.libraryHiddenFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptySet()
    )

    /** Local name and description for playlists NChord doesn't own, keyed like [PlaylistRef.key]. */
    val playlistOverrides: StateFlow<Map<String, Pair<String, String>>> = repository.playlistOverridesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyMap()
    )

    val totalScrobbles: StateFlow<Int> = repository.totalScrobblesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = 0
    )

    val totalStreamedMs: StateFlow<Long> = repository.totalStreamedMsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = 0L
    )

    val downloadedTracks: StateFlow<List<TrackItem>> = repository.downloadedTracksFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val downloadedTrackIds: StateFlow<Set<String>> = repository.downloadedTrackIdsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptySet()
    )

    val downloadProgress: StateFlow<Map<String, Float>> = repository.downloadProgressFlow

    val pinnedItemKeys: StateFlow<List<String>> = repository.pinnedItemKeysFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    private val spotifyTasteSliceFlow = _uiState
        .map { it.spotifyProfile.topArtists to it.spotifyTopTracks }
        .distinctUntilChanged()

    /** Everything the taste is read from beyond the library itself. */
    private val tasteExtrasFlow = combine(
        repository.glyphSettingsFlow.map { it.favoriteArtists }.distinctUntilChanged(),
        repository.playlistArtistsFlow,
        com.example.domain.SwipeModel.shared.revision,
        spotifyTasteSliceFlow
    ) { favorites, playlistArtists, _, spotify -> Triple(favorites, playlistArtists, spotify) }

    val userTasteProfile: StateFlow<com.example.domain.UserTasteProfile> = combine(
        savedTracks,
        repository.fullHistoryFlow,
        downloadedTracks,
        userPlaylists,
        tasteExtrasFlow
    ) { saved, scrobbles, downloads, playlists, (favorites, playlistArtists, spotify) ->
        com.example.domain.TasteAndSearchRankingEngine.buildTasteProfile(
            savedTracks = saved,
            scrobbles = scrobbles,
            downloadedTracks = downloads,
            userPlaylists = playlists,
            spotifyTopArtists = spotify.first,
            spotifyTopTracks = spotify.second,
            swipeArtists = com.example.domain.SwipeModel.shared.artistWeights(),
            favoriteArtists = favorites,
            playlistArtists = playlistArtists
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = com.example.domain.UserTasteProfile()
    )

    /** Signing in to YouTube Music brings its likes and playlists to Home and seeds the mixes. */
    private fun watchYtMusicAccount() = viewModelScope.launch {
        com.example.data.remote.YtMusicAccount.profile.collectLatest { me ->
            val mine = if (me == null) emptyList() else {
                val liked = com.example.data.remote.YtMusicAccount.tracks("VLLM")
                val artists = liked.map { it.artist }.filter { it.isNotBlank() }
                    .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(8).map { it.key }
                if (artists.isNotEmpty()) repository.setFavoriteArtists(
                    (repository.glyphSettingsFlow.first().favoriteArtists + artists).distinct()
                )
                val likes = liked.firstOrNull()?.let {
                    SuggestedPlaylist(
                        id = "ytm_mine_VLLM", title = "Liked on YouTube Music", subtitle = me.name,
                        badge = "YTM", artworkUrl = it.artworkUrl, trackCount = liked.size,
                        preloadedTracks = liked, isYoutubePlaylist = true
                    )
                }
                listOfNotNull(likes) + com.example.data.remote.YtMusicAccount.playlists()
            }
            _uiState.update { it.copy(ytmSessionPlaylists = mine) }
        }
    }

    // ---- Nchord crates ----
    private val _crates = MutableStateFlow<Map<String, SuggestedPlaylist>>(emptyMap())
    val crates: StateFlow<Map<String, SuggestedPlaylist>> = _crates.asStateFlow()
    private val crateStamps = HashMap<String, Int>()
    private val crateGate = kotlinx.coroutines.sync.Semaphore(3)

    /** Builds a shelf tile's songs and cover once it is on screen; redone after 15 more swipes. */
    fun fillCrate(crate: SuggestedPlaylist) {
        val model = com.example.domain.SwipeModel.shared
        val stamp = synchronized(model) { model.seen.size } / 15
        if (crateStamps[crate.id] == stamp) return
        crateStamps[crate.id] = stamp
        viewModelScope.launch {
            crateGate.withPermit {
                suspend fun search(q: String, n: Int) = repository.searchStreamingCatalog(q, limit = n).getOrDefault(emptyList())
                val profile = userTasteProfile.value
                val themed = crate.preloadedTracks.ifEmpty { search(crate.seedQuery ?: crate.title, 20) }
                val artists = com.example.domain.CrateMixer.artistsFor(crate.title, profile.topAffinityArtists)
                val yours = artists.flatMap { search(it, 6) }
                val taken = _crates.value.filterKeys { it != crate.id }.values.map { it.artworkUrl }.toSet()
                val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                val tracks = withContext(Dispatchers.Default) {
                    com.example.domain.CrateMixer.mix(themed, yours, model, profile, hour, taken)
                }
                if (tracks.isEmpty()) crateStamps.remove(crate.id)
                else _crates.update {
                    it + (crate.id to crate.copy(
                        artworkUrl = tracks.first().artworkUrl,
                        trackCount = tracks.size,
                        preloadedTracks = tracks
                    ))
                }
            }
        }
    }

    private val _remoteScrobblerMeta = MutableStateFlow(ScrobblerConfigAndState())

    val scrobblerState: StateFlow<ScrobblerConfigAndState> = combine(
        repository.scrobblerCredsFlow,
        repository.pendingScrobblesCountFlow,
        _remoteScrobblerMeta
    ) { creds, pendingCount, remote ->
        ScrobblerConfigAndState(
            activeProvider = creds.provider,
            lastFmUsername = creds.lastFmUsername,
            lastFmConnected = creds.lastFmUsername.isNotBlank(),
            hasLastFmSessionKey = creds.lastFmSessionKey.isNotBlank(),
            listenBrainzUsername = creds.listenBrainzUsername,
            listenBrainzConnected = creds.listenBrainzUsername.isNotBlank(),
            remotePlayCount = remote.remotePlayCount,
            pendingOfflineScrobbles = pendingCount,
            remoteTopArtists = remote.remoteTopArtists,
            remoteRecentTracks = remote.remoteRecentTracks,
            isSyncing = remote.isSyncing,
            statusMessage = remote.statusMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ScrobblerConfigAndState()
    )

    private val homeUiSliceFlow = combine(
        _uiState,
        repository.hiddenHomePlaylistKeysFlow
    ) { s, hidden ->
        HomeUiSlice(
            firstMoodArtwork = s.moodTracks.firstOrNull()?.artworkUrl
                ?: s.featuredTracks.firstOrNull()?.artworkUrl.orEmpty(),
            spotifyPlaylists = s.spotifyPlaylists,
            curatedPlaylists = s.suggestedPlaylists + s.ytmSessionPlaylists + s.spotifyCratePlaylists,
            hiddenKeys = hidden
        )
    }.distinctUntilChanged()

    private val insightsUiSliceFlow = _uiState
        .map { s ->
            InsightsUiSlice(
                spotifyTopArtistNames = s.spotifyProfile.topArtists,
                artworkTracks = s.moodTracks + s.featuredTracks,
                fallbackTopTrack = s.spotifyTopTracks.firstOrNull() ?: s.featuredTracks.firstOrNull()
            )
        }
        .distinctUntilChanged()

    val homeRecentGridTiles: StateFlow<List<RecentGridTile>> = combine(
        repository.recentCollectionsFlow,
        savedTracks,
        downloadedTracks,
        userPlaylists,
        homeUiSliceFlow
    ) { recentCols, saved, downloaded, userPls, slice ->
        buildHomeTiles(recentCols, saved, downloaded, userPls, slice)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val insightsSnapshot: StateFlow<InsightsSnapshot> = combine(
        repository.allScrobblesFlow,
        downloadedTracks,
        savedTracks,
        scrobblerState,
        insightsUiSliceFlow
    ) { scrobbles, downloads, saved, scrobbler, slice ->
        buildInsightsSnapshot(scrobbles, downloads, saved, scrobbler, slice)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = InsightsSnapshot()
    )

    /** Every play ever logged, for the Studio page's range and month views. */
    val studioHistory = repository.fullHistoryFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = emptyList()
    )

    val glyphSettings: StateFlow<GlyphSettings> = repository.glyphSettingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = GlyphSettings(onboardingCompleted = true)
    )

    private val _isInitialPrefsLoaded = MutableStateFlow(false)
    val isInitialPrefsLoaded: StateFlow<Boolean> = _isInitialPrefsLoaded.asStateFlow()

    private val _eqEnabled = MutableStateFlow(false)
    val eqEnabled: StateFlow<Boolean> = _eqEnabled.asStateFlow()

    private val _eqBands = MutableStateFlow(List(7) { 0f })
    val eqBands: StateFlow<List<Float>> = _eqBands.asStateFlow()

    private var eqPersistJob: Job? = null

    private var searchDebounceJob: Job? = null
    private var playTrackJob: Job? = null
    private var retryJob: Job? = null
    private var autoSkips = 0
    private var autoSkipping = false
    private var likesSyncJob: Job? = null
    private var lastLikesSyncAt = 0L
    private var extendJob: Job? = null
    private val shufflePlayed = ArrayDeque<String>()
    private val playHistory = ArrayDeque<TrackItem>()

    private fun NothingUiState.playQueue() =
        com.example.domain.PlayQueue(queue, currentQueueIndex, userQueuedCount) { t: TrackItem -> t.id }

    private fun NothingUiState.withQueue(q: com.example.domain.PlayQueue<TrackItem>) =
        copy(queue = q.tracks, currentQueueIndex = q.index, userQueuedCount = q.queued)
    private var moodFetchJob: Job? = null
    private var feedbackJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var activeUserPlaylistObserverJob: Job? = null
    private var lyricsResyncJob: Job? = null
    private var streamRetryAttempt: Int = 0
    private var lastLyricsTrackId: String = ""
    private var lastLyricsDurationMs: Long = 0L

    init {
        com.example.data.local.SwipeStore.attach(appContext)
        com.example.data.remote.YtMusicAccount.init(appContext)
        watchYtMusicAccount()
        audioEngine.onTrackEnded = { handleTrackCompleted() }
        resumeWhenBackOnline()
        audioEngine.onSkipPrevious = { skipPrevious() }
        audioEngine.onSkipNext = { skipNext() }
        viewModelScope.launch {
            repository.glyphSettingsFlow.collect {
                audioEngine.fadeMs = if (it.automixEnabled) it.automixCrossfadeDurationSec * 1000L else 0L
                AudioDsp.applySpatial(it.spatialEnabled)
                AudioDsp.applyLoudness(it.loudnessEnabled)
            }
        }
        viewModelScope.launch { repository.clearAllUnplayable() } // old false positives
        audioEngine.onStreamError = { failedTrack ->
            retryWithAlternateEngine(failedTrack)
        }
        viewModelScope.launch {
            val initialSettings = repository.glyphSettingsFlow.first()
            audioEngine.setPlaybackSpeed(initialSettings.playbackSpeed)
            // The playback mode the listener last picked comes back on launch.
            _uiState.update {
                it.copy(
                    shuffleEnabled = initialSettings.shuffleEnabled,
                    flowShuffle = initialSettings.flowShuffle,
                    repeatMode = initialSettings.repeatMode
                )
            }
            _isInitialPrefsLoaded.value = true
        }
        // Pre-warm the next song as the current one nears its end, so the hand-off is instant.
        viewModelScope.launch {
            var warmedFor: String? = null
            audioState.collect { s ->
                val track = s.currentTrack ?: return@collect
                if (!s.isPlaying || s.durationMs <= 0L) return@collect
                if (s.durationMs - s.currentPositionMs > PREWARM_LEAD_MS) return@collect
                if (warmedFor == track.id) return@collect
                warmedFor = track.id
                val state = _uiState.value
                state.queue.getOrNull(state.currentQueueIndex + 1)?.let { next ->
                    launch { repository.prewarmTrackStream(next) }
                }
            }
        }
        viewModelScope.launch {
            combine(repository.eqEnabledFlow, repository.eqBandsFlow) { enabled, bands -> enabled to bands }
                .collect { (enabled, bands) ->
                    _eqEnabled.value = enabled
                    _eqBands.value = bands
                    AudioDsp.applyEq(enabled, bands)
                }
        }
        observePreparedDurationForLyricsSync()
        observeTasteProfileEvolution()
        loadInitialDiscoverFeeds()
        observeSpotifyTokenStartup()
        observeScrobblerStartup()
    }

    private fun observeTasteProfileEvolution() {
        viewModelScope.launch {
            var previousLeadSeeds: List<String> = emptyList()
            userTasteProfile.collect { profile ->
                val state = _uiState.value
                if (state.selectedMoodId == "foryou" &&
                    (state.moodTracks.isNotEmpty() || state.featuredTracks.isNotEmpty())
                ) {
                    val unplayable = unplayableTrackIds.value
                    _uiState.update { cur ->
                        cur.copy(
                            moodTracks = com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                                tracks = cur.moodTracks,
                                profile = profile,
                                unplayableIds = unplayable
                            ),
                            featuredTracks = com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                                tracks = cur.featuredTracks,
                                profile = profile,
                                unplayableIds = unplayable
                            )
                        )
                    }
                }
                val leadSeeds = profile.topAffinityArtists.take(3)
                if (previousLeadSeeds.isEmpty() && leadSeeds.isNotEmpty() && state.selectedMoodId == "foryou") {
                    previousLeadSeeds = leadSeeds
                    val forYouChannel = DEFAULT_MOOD_CHANNELS.first()
                    fetchDiscoverForChannel(forYouChannel, isInitialLoad = false)
                } else if (leadSeeds.isNotEmpty()) {
                    previousLeadSeeds = leadSeeds
                }
            }
        }
    }

    private fun observePreparedDurationForLyricsSync() {
        viewModelScope.launch {
            audioState
                .map { Triple(it.currentTrack, it.durationMs, it.isBuffering) }
                .distinctUntilChanged { a, b ->
                    a.first?.id == b.first?.id && a.second == b.second && a.third == b.third
                }
                .collect { (tr, preparedDur, isBuffering) ->
                    if (tr == null) return@collect
                    if (!isBuffering &&
                        preparedDur > 35_000L &&
                        tr.id == lastLyricsTrackId &&
                        kotlin.math.abs(preparedDur - lastLyricsDurationMs) > 4_000L
                    ) {
                        lastLyricsDurationMs = preparedDur
                        lyricsResyncJob?.cancel()
                        lyricsResyncJob = viewModelScope.launch {
                            val refined = repository.fetchSyncedLyrics(
                                trackTitle = tr.title,
                                artistName = tr.artist,
                                durationMs = preparedDur
                            )
                            if (refined.isNotEmpty() && audioState.value.currentTrack?.id == tr.id) {
                                _uiState.update { it.copy(lyrics = refined, isLyricsLoading = false) }
                            }
                        }
                    }
                }
        }
    }

    private fun schedulePlayabilityProbe(tracks: List<TrackItem>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            repository.probeTracksPlayability(tracks)
        }
    }

    private fun observeSpotifyTokenStartup() {
        viewModelScope.launch {
            val existingToken = repository.spotifyAccessTokenFlow.first()
            if (!existingToken.isNullOrBlank()) {
                syncSpotifyData()
            }
        }
    }

    private fun observeScrobblerStartup() {
        viewModelScope.launch {
            val creds = repository.scrobblerCredsFlow.first()
            if (creds.lastFmUsername.isNotBlank() || creds.listenBrainzUsername.isNotBlank()) {
                syncScrobblerNow(silent = true)
            }
        }
    }

    fun emitFeedback(message: String) {
        feedbackJob?.cancel()
        _uiState.update { it.copy(feedbackMessage = message) }
        feedbackJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { state ->
                if (state.feedbackMessage == message) state.copy(feedbackMessage = null) else state
            }
        }
    }

    fun completeOnboarding(favoriteArtists: List<String> = emptyList()) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.setFavoriteArtists(favoriteArtists)
            repository.completeOnboarding()
            loadInitialDiscoverFeeds()
        }
    }

    fun reopenOnboardingGuide() {
        triggerHaptic()
        viewModelScope.launch {
            repository.reopenOnboarding()
        }
    }

    fun updateUserSpotifyClientId(clientId: String) {
        viewModelScope.launch {
            repository.saveUserSpotifyClientId(clientId)
        }
    }

    fun updatePipedInstance(url: String) {
        triggerConfirmHaptic()
        emitFeedback("Relay updated")
        viewModelScope.launch {
            repository.setCustomPipedInstance(url)
            loadInitialDiscoverFeeds()
        }
    }

    fun setYtmEngineEnabled(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch {
            repository.setYtmEngineEnabled(enabled)
            loadInitialDiscoverFeeds()
        }
    }

    // =========================================================================
    // PERSONALIZED HOME DISCOVERY & GENRE / STYLE CHIPS
    // =========================================================================

    private fun computePersonalizedArtistSeeds(
        channelId: String,
        fallbackSeeds: List<String>
    ): List<String> {
        return com.example.domain.TasteAndSearchRankingEngine.buildPersonalizedArtistSeeds(
            profile = userTasteProfile.value,
            channelId = channelId,
            fallbackSeeds = fallbackSeeds
        )
    }

    private fun interleaveTrackLists(buckets: List<List<TrackItem>>, maxTotal: Int): List<TrackItem> {
        val seenKeys = HashSet<String>()
        val result = ArrayList<TrackItem>(maxTotal)
        var round = 0
        while (result.size < maxTotal) {
            var addedInRound = false
            for (bucket in buckets) {
                if (round < bucket.size) {
                    val candidate = bucket[round]
                    val key = "${candidate.title.lowercase().substringBefore("(").trim()}|${candidate.artist.lowercase().substringBefore(",").trim()}"
                    if (seenKeys.add(key)) {
                        result.add(candidate)
                        addedInRound = true
                        if (result.size >= maxTotal) break
                    }
                }
            }
            if (!addedInRound) break
            round++
        }
        return result
    }

    fun loadInitialDiscoverFeeds() {
        val currentMood = DEFAULT_MOOD_CHANNELS.firstOrNull { it.id == _uiState.value.selectedMoodId }
            ?: DEFAULT_MOOD_CHANNELS.first()
        viewModelScope.launch {
            val cached = if (currentMood.id == "foryou") {
                withContext(Dispatchers.IO) { homeCache?.read() }
            } else null
            if (cached != null && _uiState.value.moodTracks.isEmpty()) {
                _uiState.update {
                    it.copy(
                        suggestedPlaylists = cached.mixes,
                        featuredTracks = cached.featured,
                        moodTracks = cached.mood,
                        isDiscoverLoading = false
                    )
                }
            }
            // A recent snapshot is good enough; pull-to-refresh or a mood tap still reloads.
            if (cached == null || System.currentTimeMillis() - cached.savedAt > HOME_CACHE_TTL_MS) {
                fetchDiscoverForChannel(currentMood, isInitialLoad = true)
            }
        }
    }

    fun selectMoodChannel(channel: MoodChannel) {
        triggerHaptic()
        val isRefresh = _uiState.value.selectedMoodId == channel.id && _uiState.value.moodTracks.isNotEmpty()
        if (isRefresh) {
            emitFeedback("Refreshing ${channel.label}…")
        }
        fetchDiscoverForChannel(channel, isInitialLoad = false, shuffleOrder = isRefresh)
    }

    private var needleJob: Job? = null
    private val needleSeen = HashSet<String>()

    fun refreshNeedleDrops() {
        if (needleJob?.isActive == true) return
        triggerHaptic()
        _uiState.update { it.copy(isNeedleRefreshing = true) }
        needleJob = viewModelScope.launch {
            try {
                val state = _uiState.value
                needleSeen.addAll(state.moodTracks.map { it.id })
                val seeds = computePersonalizedArtistSeeds(
                    channelId = state.selectedMoodId,
                    fallbackSeeds = glyphSettings.value.favoriteArtists
                ).shuffled().take(4)
                // One search per artist, all at once: this used to wait for each in turn.
                val found = coroutineScope {
                    seeds.map { async { repository.searchStreamingCatalog(it, limit = 20).getOrDefault(emptyList()) } }
                        .flatMap { it.await() }
                }.distinctBy { it.id }
                var fresh = found.filter { it.id !in needleSeen }
                if (fresh.size < 8) { needleSeen.clear(); fresh = found }
                if (fresh.isEmpty()) emitFeedback("No new drops right now")
                else _uiState.update { it.copy(moodTracks = fresh.shuffled().take(18)) }
            } finally {
                _uiState.update { it.copy(isNeedleRefreshing = false) }
            }
        }
    }

    fun setHomeFeedFilter(filter: HomeFeedFilter) {
        triggerHaptic()
        _uiState.update { it.copy(homeFeedFilter = filter) }
    }

    private fun fetchDiscoverForChannel(
        channel: MoodChannel,
        isInitialLoad: Boolean,
        shuffleOrder: Boolean = false
    ) {
        moodFetchJob?.cancel()
        _uiState.update {
            it.copy(
                selectedMoodId = channel.id,
                activeMoodLabel = channel.label,
                isDiscoverLoading = isInitialLoad && it.moodTracks.isEmpty(),
                isMoodRefreshing = !isInitialLoad,
                discoverError = null
            )
        }

        moodFetchJob = viewModelScope.launch {
            val baseSeeds = computePersonalizedArtistSeeds(
                channelId = channel.id,
                fallbackSeeds = if (channel.id == "foryou") {
                    repository.glyphSettingsFlow.first().favoriteArtists + channel.artistSeeds
                } else channel.artistSeeds
            )
            val orderedArtistSeeds = if (shuffleOrder) baseSeeds.shuffled() else baseSeeds
            val orderedReleaseSeeds = if (shuffleOrder) channel.releaseSeeds.shuffled() else channel.releaseSeeds

            coroutineScope {
                val playlistsDeferred = async {
                    repository.fetchHomeSuggestedPlaylists(channel.playlistSeeds)
                }
                val moodBucketsDeferred = orderedArtistSeeds.map { artistQuery ->
                    async {
                        repository.searchStreamingCatalog(artistQuery, limit = 6).getOrDefault(emptyList())
                    }
                }
                val releaseBucketsDeferred = orderedReleaseSeeds.map { releaseQuery ->
                    async {
                        repository.searchStreamingCatalog(releaseQuery, limit = 4).getOrDefault(emptyList())
                    }
                }

                val moodBuckets = moodBucketsDeferred.map { it.await() }
                val releaseBuckets = releaseBucketsDeferred.map { it.await() }

                val spTopForYou = if (channel.id == "foryou") {
                    _uiState.value.spotifyTopTracks.take(6)
                } else emptyList()

                val rawMoodList = interleaveTrackLists(
                    buckets = if (spTopForYou.isNotEmpty()) listOf(spTopForYou) + moodBuckets else moodBuckets,
                    maxTotal = 20
                )
                val rawFeatured = interleaveTrackLists(releaseBuckets, maxTotal = 14)
                val currentTaste = userTasteProfile.value
                val unplayableNow = unplayableTrackIds.value
                val moodList = if (shuffleOrder) {
                    rawMoodList.take(18)
                } else {
                    com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                        tracks = rawMoodList,
                        profile = currentTaste,
                        unplayableIds = unplayableNow
                    ).take(18)
                }
                val featured = if (shuffleOrder) {
                    rawFeatured.take(12)
                } else {
                    com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                        tracks = rawFeatured,
                        profile = currentTaste,
                        unplayableIds = unplayableNow
                    ).take(12)
                }

                _uiState.update {
                    it.copy(
                        featuredTracks = featured.ifEmpty { moodList.take(8) },
                        moodTracks = moodList.ifEmpty { it.moodTracks },
                        isDiscoverLoading = false
                    )
                }

                val playlists = playlistsDeferred.await()
                val paletteAccents = listOf(0xFF1ED760, 0xFFD71921, 0xFFA855F7, 0xFF38BDF8, 0xFFF59E0B)
                val nchordMixes = playlists.mapIndexed { idx, pl ->
                    pl.copy(
                        badge = "NCHORD",
                        accentHex = paletteAccents[(idx + 1) % paletteAccents.size]
                    )
                }
                _uiState.update { state ->
                    state.copy(
                        suggestedPlaylists = nchordMixes.ifEmpty { state.suggestedPlaylists },
                        spotifyCratePlaylists = mergeSpotifyIntoCarousel(state.spotifyPlaylists, emptyList()),
                        featuredTracks = featured.ifEmpty { moodList.take(8) },
                        moodTracks = moodList.ifEmpty { state.moodTracks },
                        isDiscoverLoading = false,
                        isMoodRefreshing = false,
                        discoverError = if (featured.isEmpty() && moodList.isEmpty()) {
                            "Offline. Check your network connection or play from Offline Vault."
                        } else null
                    )
                }
                schedulePlayabilityProbe(moodList.take(10))
                if (channel.id == "foryou" && moodList.isNotEmpty()) {
                    val state = _uiState.value
                    withContext(Dispatchers.IO) {
                        homeCache?.write(
                            HomeSnapshot(System.currentTimeMillis(), state.suggestedPlaylists, state.featuredTracks, moodList)
                        )
                    }
                }
            }
        }
    }

    private fun mergeSpotifyIntoCarousel(
        spotifyLists: List<SpotifyPlaylistSummary>,
        curatedLists: List<SuggestedPlaylist>
    ): List<SuggestedPlaylist> {
        val spMapped = spotifyLists.take(6).map { sp ->
            SuggestedPlaylist(
                id = "sp_carousel_${sp.id}",
                title = sp.name,
                subtitle = sp.description.ifBlank { "${sp.trackCount} tracks • ${sp.ownerName}" },
                badge = "SPOTIFY",
                artworkUrl = sp.imageUrl.orEmpty(),
                trackCount = sp.trackCount,
                externalPlaylistId = sp.id,
                isSpotifyPlaylist = true,
                accentHex = 0xFF1ED760
            )
        }
        return (spMapped + curatedLists).distinctBy { it.id }
    }

    // =========================================================================
    // UNIVERSAL COLLECTION NAVIGATION (PLAYLISTS, ALBUMS, ARTISTS)
    // =========================================================================

    private fun overrideKeyFor(page: CollectionPageState): String? = when {
        page.userPlaylistId != null -> null
        page.spotifyPlaylistId != null -> "sp_${page.spotifyPlaylistId}"
        page.id == "col_liked_songs" -> "smart_saved"
        page.id == "col_offline_downloads" -> "smart_downloads"
        page.id.startsWith("col_") -> "cur_${page.id.removePrefix("col_")}"
        else -> null
    }

    private fun pushCollectionPage(raw: CollectionPageState) {
        val page = overrideKeyFor(raw)?.let { playlistOverrides.value[it] }?.let { (name, description) ->
            raw.copy(title = name, subtitle = description.ifBlank { raw.subtitle })
        } ?: raw
        _uiState.update { state ->
            state.copy(
                isFullPlayerOpen = false,
                isAccountPageOpen = false,
                collectionStack = (state.collectionStack.filterNot { it.id == page.id } + page).takeLast(5)
            )
        }
    }

    private fun updateCollectionPageById(pageId: String, transform: (CollectionPageState) -> CollectionPageState) {
        _uiState.update { state ->
            state.copy(
                collectionStack = state.collectionStack.map { p ->
                    if (p.id == pageId) transform(p) else p
                }
            )
        }
    }

    fun popCollectionPage() {
        triggerHaptic()
        activeUserPlaylistObserverJob?.cancel()
        _uiState.update { state ->
            state.copy(collectionStack = state.collectionStack.dropLast(1))
        }
    }

    fun openCarouselPlaylist(playlist: SuggestedPlaylist) {
        triggerHaptic()
        val pageId = "col_${playlist.id}"
        val type = when {
            playlist.isSpotifyPlaylist -> CollectionPageType.SPOTIFY_PLAYLIST
            playlist.isYoutubePlaylist -> CollectionPageType.YOUTUBE_PLAYLIST
            else -> CollectionPageType.CURATED_PLAYLIST
        }
        pushCollectionPage(
            CollectionPageState(
                id = pageId,
                type = type,
                title = playlist.title,
                subtitle = playlist.subtitle,
                badge = playlist.badge.uppercase(),
                artworkUrl = playlist.artworkUrl,
                tracks = playlist.preloadedTracks,
                isLoading = playlist.preloadedTracks.isEmpty(),
                spotifyPlaylistId = if (playlist.isSpotifyPlaylist) playlist.externalPlaylistId else null
            )
        )
        if (playlist.preloadedTracks.isEmpty()) {
            viewModelScope.launch {
                val tracks = repository.fetchCarouselPlaylistTracks(playlist)
                updateCollectionPageById(pageId) {
                    it.copy(
                        tracks = tracks,
                        artworkUrl = it.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl.orEmpty() },
                        isLoading = false
                    )
                }
                schedulePlayabilityProbe(tracks)
            }
        } else {
            schedulePlayabilityProbe(playlist.preloadedTracks)
        }
    }

    fun openUserPlaylist(playlist: UserPlaylist) {
        triggerHaptic()
        activeUserPlaylistObserverJob?.cancel()
        val pageId = "user_pl_${playlist.id}"
        pushCollectionPage(
            CollectionPageState(
                id = pageId,
                type = CollectionPageType.USER_PLAYLIST,
                title = playlist.name,
                subtitle = playlist.description.ifBlank { "${playlist.trackCount} songs" },
                badge = when {
                    !playlist.spotifyPlaylistId.isNullOrBlank() -> "SPOTIFY SYNCED"
                    !playlist.youtubePlaylistId.isNullOrBlank() -> "YTM SYNCED"
                    else -> "YOUR PLAYLIST"
                },
                artworkUrl = playlist.coverArtworkUrl,
                mosaicUrls = playlist.mosaicUrls,
                isLoading = true,
                userPlaylistId = playlist.id,
                spotifyPlaylistId = playlist.spotifyPlaylistId
            )
        )
        activeUserPlaylistObserverJob = viewModelScope.launch {
            combine(
                repository.observeUserPlaylistTracks(playlist.id),
                repository.userPlaylistsFlow
            ) { tracks, all -> tracks to all.firstOrNull { it.id == playlist.id } }.collect { (tracks, latestMeta) ->
                val mosaic = tracks.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4)
                updateCollectionPageById(pageId) { page ->
                    page.copy(
                        title = latestMeta?.name ?: page.title,
                        subtitle = latestMeta?.description?.takeIf { it.isNotBlank() } ?: "${tracks.size} songs",
                        artworkUrl = latestMeta?.coverArtworkUrl?.ifBlank { mosaic.firstOrNull().orEmpty() }
                            ?: page.artworkUrl,
                        mosaicUrls = mosaic,
                        tracks = tracks,
                        isLoading = false
                    )
                }
            }
        }
    }

    fun openSpotifyPlaylist(playlist: SpotifyPlaylistSummary) {
        triggerHaptic()
        val pageId = "sp_pl_${playlist.id}"
        pushCollectionPage(
            CollectionPageState(
                id = pageId,
                type = CollectionPageType.SPOTIFY_PLAYLIST,
                title = playlist.name,
                subtitle = playlist.description.ifBlank { "${playlist.trackCount} songs • ${playlist.ownerName}" },
                badge = "SPOTIFY PLAYLIST",
                artworkUrl = playlist.imageUrl.orEmpty(),
                isLoading = true,
                spotifyPlaylistId = playlist.id
            )
        )
        viewModelScope.launch {
            val tracks = repository.fetchSpotifyPlaylistTracks(
                playlistId = playlist.id,
                fallbackTitleHint = playlist.name
            ).getOrDefault(emptyList())
            updateCollectionPageById(pageId) {
                it.copy(
                    tracks = tracks,
                    artworkUrl = it.artworkUrl.ifBlank { tracks.firstOrNull()?.artworkUrl.orEmpty() },
                    isLoading = false
                )
            }
            schedulePlayabilityProbe(tracks)
        }
    }

    fun openAlbumForTrack(track: TrackItem) {
        triggerHaptic()
        val pageId = "album_lookup_${track.id}"
        pushCollectionPage(
            CollectionPageState(
                id = pageId,
                type = CollectionPageType.ALBUM,
                title = track.album.ifBlank { track.title },
                subtitle = track.artist,
                badge = "ALBUM",
                artworkUrl = track.artworkUrl,
                isLoading = true,
                artistNameForNav = track.artist.substringBefore(",").trim()
            )
        )
        viewModelScope.launch {
            val resolvedPage = repository.fetchAlbumPage(track)
            updateCollectionPageById(pageId) {
                resolvedPage.copy(id = pageId)
            }
            schedulePlayabilityProbe(resolvedPage.tracks)
        }
    }

    fun openArtistPage(
        artistName: String,
        artistIdHint: String? = null,
        fallbackArtwork: String = ""
    ) {
        triggerHaptic()
        val cleanName = artistName.substringBefore(",").trim().ifBlank { artistName }
        val pageId = "artist_lookup_${cleanName.lowercase().hashCode()}"
        pushCollectionPage(
            CollectionPageState(
                id = pageId,
                type = CollectionPageType.ARTIST,
                title = cleanName,
                subtitle = "Loading artist discography…",
                badge = "ARTIST",
                artworkUrl = fallbackArtwork,
                isLoading = true,
                artistNameForNav = cleanName
            )
        )
        viewModelScope.launch {
            val resolved = repository.fetchArtistPage(cleanName, artistIdHint, fallbackArtwork)
            updateCollectionPageById(pageId) {
                resolved.copy(id = pageId)
            }
            schedulePlayabilityProbe(resolved.tracks)
        }
    }

    private fun smartKindFor(referenceId: String): RecentTileKind? = when (referenceId) {
        "on_repeat" -> RecentTileKind.ON_REPEAT
        "liked_songs" -> RecentTileKind.LIKED_SONGS
        "offline_downloads" -> RecentTileKind.DOWNLOADS
        else -> null
    }

    private fun com.example.data.local.ScrobbleEntity.toTrack() = TrackItem(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        artworkUrl = artworkUrl,
        audioStreamUrl = audioStreamUrl,
        durationMs = durationMs,
        sourceType = AudioSourceType.entries.firstOrNull { it.name == sourceTypeName } ?: AudioSourceType.YTM_ADFREE
    )

    fun openRecentGridTile(tile: RecentGridTile) {
        triggerHaptic()
        when (tile.kind) {
            RecentTileKind.LIKED_SONGS -> {
                val list = savedTracks.value
                pushCollectionPage(
                    CollectionPageState(
                        id = "col_liked_songs",
                        type = CollectionPageType.CURATED_PLAYLIST,
                        title = "Liked Songs",
                        subtitle = "${list.size} saved tracks",
                        badge = "SAVED VAULT",
                        artworkUrl = list.firstOrNull()?.artworkUrl.orEmpty(),
                        mosaicUrls = list.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4),
                        tracks = list,
                        isLoading = false
                    )
                )
            }
            RecentTileKind.DOWNLOADS -> {
                val list = downloadedTracks.value
                pushCollectionPage(
                    CollectionPageState(
                        id = "col_offline_downloads",
                        type = CollectionPageType.CURATED_PLAYLIST,
                        title = "Offline Vault",
                        subtitle = "${list.size} in-app offline songs",
                        badge = "OFFLINE VAULT",
                        artworkUrl = list.firstOrNull()?.artworkUrl.orEmpty(),
                        mosaicUrls = list.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4),
                        tracks = list,
                        isLoading = false
                    )
                )
            }
            RecentTileKind.ON_REPEAT -> viewModelScope.launch {
                val history = repository.allScrobblesFlow.first()
                val recent = repository.recentScrobblesFlow.first()
                // Only songs you actually played, most played first.
                val byId = recent.associateBy { it.id }
                val list = com.example.domain.rankByPlayCount(history, { it.trackId })
                    .map { byId[it.trackId] ?: it.toTrack() }
                if (list.isEmpty()) {
                    emitFeedback("Play a few songs to build On Repeat")
                    return@launch
                }
                pushCollectionPage(
                    CollectionPageState(
                        id = "col_on_repeat",
                        type = CollectionPageType.CURATED_PLAYLIST,
                        title = "On Repeat",
                        subtitle = "Songs you have been spinning non-stop",
                        badge = "ROTATION",
                        artworkUrl = list.firstOrNull()?.artworkUrl.orEmpty(),
                        mosaicUrls = list.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4),
                        tracks = list,
                        isLoading = false
                    )
                )
            }
            RecentTileKind.ALBUM -> {
                val seedTrack = TrackItem(
                    id = tile.referenceId.ifBlank { tile.id },
                    title = tile.title,
                    artist = tile.subtitle.takeIf { it.isNotBlank() && !it.equals("ALBUM", true) }.orEmpty(),
                    album = tile.title,
                    artworkUrl = tile.artworkUrl,
                    audioStreamUrl = null,
                    durationMs = 210_000L,
                    sourceType = AudioSourceType.YTM_ADFREE
                )
                openAlbumForTrack(seedTrack)
            }
            RecentTileKind.ARTIST -> {
                openArtistPage(
                    artistName = tile.title,
                    fallbackArtwork = tile.artworkUrl
                )
            }
            RecentTileKind.USER_PLAYLIST -> {
                val cleanRef = tile.referenceId.removePrefix("upl_")
                val found = userPlaylists.value.firstOrNull {
                    it.id == tile.referenceId || it.id == cleanRef
                }
                if (found != null) {
                    openUserPlaylist(found)
                } else {
                    openCarouselPlaylist(
                        SuggestedPlaylist(
                            id = tile.referenceId.ifBlank { tile.id },
                            title = tile.title,
                            subtitle = tile.subtitle.ifBlank { "Playlist" },
                            badge = "PLAYLIST",
                            artworkUrl = tile.artworkUrl,
                            trackCount = 20,
                            seedQuery = tile.title
                        )
                    )
                }
            }
            RecentTileKind.SPOTIFY_PLAYLIST -> {
                val cleanSpId = tile.referenceId
                    .removePrefix("sp_carousel_")
                    .removePrefix("sp_search_")
                    .removePrefix("sp_pl_")
                    .removePrefix("sp_")
                    .ifBlank { tile.id.removePrefix("sp_") }
                val sp = _uiState.value.spotifyPlaylists.firstOrNull {
                    it.id == tile.referenceId || it.id == cleanSpId
                } ?: SpotifyPlaylistSummary(
                    id = cleanSpId,
                    name = tile.title,
                    description = tile.subtitle,
                    imageUrl = tile.artworkUrl.takeIf { it.isNotBlank() },
                    trackCount = 20,
                    ownerName = tile.subtitle.ifBlank { "Spotify" }
                )
                openSpotifyPlaylist(sp)
            }
            RecentTileKind.CURATED_PLAYLIST -> {
                // Tiles saved from personal collections must reopen them, not search their name.
                smartKindFor(tile.referenceId)?.let {
                    openRecentGridTile(tile.copy(kind = it))
                    return
                }
                if (tile.referenceId.startsWith("album_lookup_")) {
                    val seedTrack = TrackItem(
                        id = tile.referenceId,
                        title = tile.title,
                        artist = tile.subtitle.takeUnless { it.equals("ALBUM", true) }.orEmpty(),
                        album = tile.title,
                        artworkUrl = tile.artworkUrl,
                        audioStreamUrl = null,
                        durationMs = 210_000L,
                        sourceType = AudioSourceType.YTM_ADFREE
                    )
                    openAlbumForTrack(seedTrack)
                    return
                }
                if (tile.referenceId.startsWith("artist_lookup_")) {
                    openArtistPage(tile.title, fallbackArtwork = tile.artworkUrl)
                    return
                }
                val all = _crates.value.values + _uiState.value.suggestedPlaylists +
                    _uiState.value.spotifyCratePlaylists +
                    _uiState.value.ytmSessionPlaylists +
                    _uiState.value.vinylPressingPlaylists +
                    _uiState.value.searchPlaylistsResults
                val cur = all.firstOrNull {
                    it.id == tile.referenceId || "cur_${it.id}" == tile.id
                } ?: SuggestedPlaylist(
                    id = tile.referenceId.ifBlank { tile.id.removePrefix("cur_") },
                    title = tile.title,
                    subtitle = tile.subtitle.ifBlank { "Curated Mix" },
                    badge = tile.subtitle.ifBlank { "MIX" },
                    artworkUrl = tile.artworkUrl,
                    trackCount = 20,
                    seedQuery = tile.title,
                    externalPlaylistId = tile.referenceId.takeIf {
                        it.startsWith("ytm_pl_") || it.startsWith("pl_saavn_") || it.startsWith("sp_")
                    },
                    isSpotifyPlaylist = tile.referenceId.startsWith("sp_"),
                    isYoutubePlaylist = tile.referenceId.startsWith("ytm_")
                )
                openCarouselPlaylist(cur)
            }
        }
    }

    fun playCarouselPlaylistImmediately(playlist: SuggestedPlaylist, shuffle: Boolean = false) {
        triggerConfirmHaptic()
        emitFeedback(if (shuffle) "Shuffling ${playlist.title}" else "Playing ${playlist.title}")
        viewModelScope.launch {
            repository.recordRecentCollectionPlay(
                id = "cur_${playlist.id}",
                title = playlist.title,
                subtitle = playlist.badge,
                artworkUrl = playlist.artworkUrl,
                kind = RecentTileKind.CURATED_PLAYLIST,
                referenceId = playlist.id
            )
            val rawTracks = if (playlist.preloadedTracks.isNotEmpty()) {
                playlist.preloadedTracks
            } else {
                repository.fetchCarouselPlaylistTracks(playlist)
            }
            if (rawTracks.isNotEmpty()) {
                val list = if (shuffle) rawTracks.shuffled() else rawTracks
                playTrackFromContext(list.first(), list, silentFeedback = true)
            }
        }
    }

    // =========================================================================
    // EXTENDED SONG MENU, QUEUE ACTIONS, & PLAYLIST MANAGEMENT
    // =========================================================================

    fun openTrackOptions(track: TrackItem, playlistContextId: String? = null) {
        triggerHaptic()
        _uiState.update {
            it.copy(
                contextMenuTrack = track,
                contextMenuPlaylistId = playlistContextId
            )
        }
    }

    fun dismissTrackOptions() {
        _uiState.update {
            it.copy(
                contextMenuTrack = null,
                contextMenuPlaylistId = null
            )
        }
    }

    fun openAddToPlaylistSheet(track: TrackItem) {
        triggerHaptic()
        _uiState.update { it.copy(addToPlaylistTargetTrack = track) }
    }

    fun dismissAddToPlaylistSheet() {
        _uiState.update { it.copy(addToPlaylistTargetTrack = null) }
    }

    fun addTrackToQueueEnd(track: TrackItem) {
        triggerConfirmHaptic()
        val currentQ = _uiState.value.queue
        if (currentQ.isEmpty() || audioState.value.currentTrack == null) {
            playTrackFromContext(track, listOf(track), silentFeedback = false)
            return
        }
        _uiState.update { it.withQueue(it.playQueue().addToQueue(track)) }
        model.learn(track, true, 0.3f, hour())
        emitFeedback("Added to Queue • ${track.title}")
        viewModelScope.launch { repository.prewarmTrackStream(track) }
    }

    fun playTrackNext(track: TrackItem) {
        triggerConfirmHaptic()
        val state = _uiState.value
        if (state.queue.isEmpty() || audioState.value.currentTrack == null) {
            playTrackFromContext(track, listOf(track), silentFeedback = false)
            return
        }
        _uiState.update { it.withQueue(it.playQueue().playNext(track)) }
        emitFeedback("Playing Next • ${track.title}")
        viewModelScope.launch { repository.prewarmTrackStream(track) }
    }

    fun startTrackRadio(seedTrack: TrackItem) = playRadio(seedTrack)

    // ---- Radio ----
    private var radioOn = false
    private var radioJob: Job? = null
    private var skipWhenRadioLands = false

    /** Play one song and let similar ones follow, instead of the list it was tapped in. */
    fun playRadio(seedTrack: TrackItem) {
        stopRadio()
        playTrackFromContext(seedTrack, listOf(seedTrack))
        radioOn = true
        extendRadio(seedTrack)
    }

    private fun stopRadio() {
        radioOn = false
        skipWhenRadioLands = false
        radioJob?.cancel()
        radioJob = null
    }

    private fun extendRadio(seed: TrackItem) {
        if (radioJob?.isActive == true) return
        radioJob = viewModelScope.launch {
            val picks = repository.radioFor(seed, _uiState.value.queue)
            if (!radioOn) return@launch
            if (picks.isEmpty()) emitFeedback("Couldn't load radio")
            else {
                _uiState.update { it.copy(queue = it.queue + picks) }
                emitFeedback("Radio • ${picks.size} songs up next")
            }
            if (skipWhenRadioLands) {
                skipWhenRadioLands = false
                if (picks.isNotEmpty()) skipNext()
            }
        }
    }

    fun createNewUserPlaylist(name: String, description: String, initialTrack: TrackItem? = null) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            val created = repository.createUserPlaylist(name, description, syncToSpotify = true)
            if (initialTrack != null) {
                repository.addTrackToUserPlaylist(created.id, initialTrack)
                emitFeedback("Added to ${created.name}")
            } else {
                emitFeedback("Created ${created.name}")
            }
        }
    }

    fun renameUserPlaylist(playlistId: String, name: String, description: String) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.renameUserPlaylist(playlistId, name, description)
            emitFeedback("Playlist updated")
        }
    }

    fun deleteUserPlaylist(playlistId: String) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.deleteUserPlaylist(playlistId)
            emitFeedback("Playlist deleted")
        }
    }

    private fun purgePlaylistFromUiLists(keys: Set<String>) {
        _uiState.update { state ->
            state.copy(
                suggestedPlaylists = state.suggestedPlaylists.filterNot { pl ->
                    pl.id in keys || "cur_${pl.id}" in keys || (pl.externalPlaylistId != null && pl.externalPlaylistId in keys)
                },
                spotifyCratePlaylists = state.spotifyCratePlaylists.filterNot { pl ->
                    pl.id in keys || "cur_${pl.id}" in keys || (pl.externalPlaylistId != null && pl.externalPlaylistId in keys)
                },
                ytmSessionPlaylists = state.ytmSessionPlaylists.filterNot { pl ->
                    pl.id in keys || "cur_${pl.id}" in keys || (pl.externalPlaylistId != null && pl.externalPlaylistId in keys)
                },
                vinylPressingPlaylists = state.vinylPressingPlaylists.filterNot { pl ->
                    pl.id in keys || "cur_${pl.id}" in keys || (pl.externalPlaylistId != null && pl.externalPlaylistId in keys)
                }
            )
        }
    }

    fun removeRecentTileFromHome(tile: RecentGridTile) {
        triggerConfirmHaptic()
        val ref = tile.referenceId.trim()
        val keys = buildSet {
            add(tile.id)
            if (ref.isNotEmpty()) {
                add(ref)
                add("cur_$ref")
                add("sp_$ref")
                add("upl_$ref")
            }
        }
        purgePlaylistFromUiLists(keys)
        viewModelScope.launch {
            repository.removePlaylistFromHome(
                keysToHide = keys,
                recentId = tile.id,
                referenceId = ref.ifEmpty { null }
            )
            emitFeedback("Removed from Home • ${tile.title}")
        }
    }

    fun deleteRecentTilePlaylist(tile: RecentGridTile) {
        triggerConfirmHaptic()
        val ref = tile.referenceId.trim()
        val userPlId = if (tile.kind == RecentTileKind.USER_PLAYLIST) {
            ref.ifBlank { tile.id.removePrefix("upl_") }
        } else null
        val keys = buildSet {
            add(tile.id)
            if (ref.isNotEmpty()) {
                add(ref)
                add("cur_$ref")
                add("sp_$ref")
                add("upl_$ref")
            }
        }
        purgePlaylistFromUiLists(keys)
        if (tile.kind == RecentTileKind.SPOTIFY_PLAYLIST) {
            val cleanSp = ref.removePrefix("sp_carousel_").removePrefix("sp_").ifBlank { tile.id.removePrefix("sp_") }
            _uiState.update { s ->
                s.copy(spotifyPlaylists = s.spotifyPlaylists.filterNot { it.id == cleanSp || it.id == ref })
            }
        }
        viewModelScope.launch {
            if (!userPlId.isNullOrBlank()) {
                repository.deleteUserPlaylist(userPlId)
                repository.removePlaylistFromHome(keysToHide = keys, recentId = tile.id, referenceId = userPlId)
            } else {
                repository.deleteExternalOrCuratedPlaylist(
                    keysToHide = keys,
                    recentId = tile.id,
                    referenceId = ref.ifEmpty { null },
                    pinKey = tile.id
                )
            }
            emitFeedback("Deleted playlist • ${tile.title}")
        }
    }

    fun removeCarouselPlaylistFromHome(playlist: SuggestedPlaylist) {
        triggerConfirmHaptic()
        val keys = buildSet {
            add(playlist.id)
            add("cur_${playlist.id}")
            add("sp_${playlist.id}")
            playlist.externalPlaylistId?.takeIf { it.isNotBlank() }?.let { ext ->
                add(ext)
                add("cur_$ext")
                add("sp_$ext")
            }
        }
        purgePlaylistFromUiLists(keys)
        viewModelScope.launch {
            repository.removePlaylistFromHome(
                keysToHide = keys,
                recentId = "cur_${playlist.id}",
                referenceId = playlist.id
            )
            emitFeedback("Removed from Home • ${playlist.title}")
        }
    }

    fun deleteCarouselPlaylistCompletely(playlist: SuggestedPlaylist) {
        triggerConfirmHaptic()
        val extId = playlist.externalPlaylistId?.trim().orEmpty()
        val cleanSp = extId.removePrefix("sp_").ifBlank { playlist.id.removePrefix("sp_carousel_").removePrefix("sp_") }
        val keys = buildSet {
            add(playlist.id)
            add("cur_${playlist.id}")
            add("sp_${playlist.id}")
            if (extId.isNotEmpty()) {
                add(extId)
                add("cur_$extId")
                add("sp_$extId")
            }
            if (cleanSp.isNotEmpty()) {
                add(cleanSp)
                add("sp_$cleanSp")
            }
        }
        purgePlaylistFromUiLists(keys)
        _uiState.update { s ->
            s.copy(spotifyPlaylists = s.spotifyPlaylists.filterNot { it.id == cleanSp || it.id == playlist.id })
        }
        viewModelScope.launch {
            userPlaylists.value.firstOrNull {
                it.id == playlist.id ||
                    (!it.spotifyPlaylistId.isNullOrBlank() && it.spotifyPlaylistId == cleanSp) ||
                    (!it.youtubePlaylistId.isNullOrBlank() && it.youtubePlaylistId == extId)
            }?.let { matchedUserPl ->
                repository.deleteUserPlaylist(matchedUserPl.id)
            }
            repository.deleteExternalOrCuratedPlaylist(
                keysToHide = keys,
                recentId = "cur_${playlist.id}",
                referenceId = playlist.id,
                pinKey = "cur_${playlist.id}"
            )
            emitFeedback("Deleted playlist • ${playlist.title}")
        }
    }

    fun removeOrDeleteActiveCollectionPage(page: CollectionPageState, deletePermanently: Boolean) {
        triggerConfirmHaptic()
        val userPid = page.userPlaylistId
        val spPid = page.spotifyPlaylistId
        val keys = buildSet {
            add(page.id)
            add("cur_${page.id}")
            add("sp_${page.id}")
            if (!userPid.isNullOrBlank()) {
                add(userPid)
                add("upl_$userPid")
            }
            if (!spPid.isNullOrBlank()) {
                add(spPid)
                add("sp_$spPid")
                add("sp_carousel_$spPid")
            }
        }
        purgePlaylistFromUiLists(keys)
        if (deletePermanently && !spPid.isNullOrBlank()) {
            _uiState.update { s ->
                s.copy(spotifyPlaylists = s.spotifyPlaylists.filterNot { it.id == spPid })
            }
        }
        viewModelScope.launch {
            if (deletePermanently && !userPid.isNullOrBlank()) {
                repository.deleteUserPlaylist(userPid)
            }
            if (deletePermanently) {
                repository.deleteExternalOrCuratedPlaylist(
                    keysToHide = keys,
                    recentId = page.id,
                    referenceId = userPid ?: spPid ?: page.id,
                    pinKey = if (!userPid.isNullOrBlank()) "upl_$userPid" else "sp_${spPid ?: page.id}"
                )
                emitFeedback("Deleted • ${page.title}")
            } else {
                repository.removePlaylistFromHome(
                    keysToHide = keys,
                    recentId = page.id,
                    referenceId = userPid ?: spPid ?: page.id
                )
                emitFeedback("Removed from Home • ${page.title}")
            }
        }
    }

    fun restoreHiddenHomePlaylists() {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.restoreHiddenHomePlaylists()
            loadInitialDiscoverFeeds()
            emitFeedback("Restored hidden Home playlists")
        }
    }

    fun addTrackToExistingUserPlaylist(playlist: UserPlaylist, track: TrackItem) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.addTrackToUserPlaylist(playlist.id, track)
            emitFeedback("Saved to ${playlist.name}")
        }
    }

    fun addTrackToConnectedSpotifyPlaylist(spPlaylist: SpotifyPlaylistSummary, track: TrackItem) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            val ok = repository.addTrackToSpotifyPlaylist(spPlaylist.id, track)
            emitFeedback(if (ok) "Synced to ${spPlaylist.name}" else "Unable to sync track to Spotify")
        }
    }

    fun removeTrackFromUserPlaylist(playlistId: String, trackId: String) {
        triggerHaptic()
        viewModelScope.launch {
            repository.removeTrackFromUserPlaylist(playlistId, trackId)
            emitFeedback("Removed from playlist")
        }
    }

    fun moveTrackInUserPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        triggerHaptic()
        viewModelScope.launch {
            repository.moveTrackInUserPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun saveCollectionToLibrary(page: CollectionPageState) {
        if (page.tracks.isEmpty()) return
        triggerConfirmHaptic()
        viewModelScope.launch {
            val saved = repository.cloneCollectionAsUserPlaylist(
                name = page.title,
                description = page.subtitle,
                artworkUrl = page.artworkUrl,
                tracks = page.tracks,
                spotifyPlaylistId = page.spotifyPlaylistId
            )
            emitFeedback("Saved ${saved.name} to Library")
        }
    }

    fun togglePinLibraryItem(itemKey: String, label: String = "Item") {
        viewModelScope.launch {
            when (repository.togglePinLibraryItem(itemKey)) {
                PinToggleOutcome.PINNED -> {
                    triggerConfirmHaptic()
                    emitFeedback("Pinned • $label")
                }
                PinToggleOutcome.UNPINNED -> {
                    triggerHaptic()
                    emitFeedback("Unpinned • $label")
                }
                PinToggleOutcome.LIMIT_REACHED -> {
                    triggerHaptic()
                    emitFeedback("Max 4 items can be pinned")
                }
            }
        }
    }

    // ---- Playlist menu: long press or swipe on any playlist -------------------

    private suspend fun tracksFor(ref: PlaylistRef): List<TrackItem> {
        val key = ref.key
        val tile = ref.tile
        return when {
            key == "smart_saved" -> savedTracks.value
            key == "smart_downloads" -> downloadedTracks.value
            key.startsWith("upl_") -> {
                val id = key.removePrefix("upl_")
                val found = userPlaylists.value.firstOrNull { it.id == id || it.id == key }
                found?.let { repository.observeUserPlaylistTracks(it.id).first() }.orEmpty()
            }
            key.startsWith("sp_") -> repository.fetchSpotifyPlaylistTracks(
                playlistId = key.removePrefix("sp_"),
                fallbackTitleHint = ref.title
            ).getOrDefault(emptyList())
            ref.curated != null -> ref.curated.preloadedTracks.ifEmpty {
                repository.fetchCarouselPlaylistTracks(ref.curated)
            }
            tile == null -> emptyList()
            tile.kind == RecentTileKind.ON_REPEAT || tile.referenceId == "on_repeat" -> {
                val history = repository.allScrobblesFlow.first()
                val byId = repository.recentScrobblesFlow.first().associateBy { it.id }
                com.example.domain.rankByPlayCount(history, { it.trackId }).map { byId[it.trackId] ?: it.toTrack() }
            }
            tile.kind == RecentTileKind.ARTIST || tile.referenceId.startsWith("artist_lookup_") ->
                repository.fetchArtistPage(tile.title, null, tile.artworkUrl).tracks
            tile.kind == RecentTileKind.ALBUM || tile.referenceId.startsWith("album_lookup_") ->
                repository.fetchAlbumPage(
                    TrackItem(
                        id = tile.referenceId.ifBlank { tile.id },
                        title = tile.title,
                        artist = tile.subtitle.takeUnless { it.equals("ALBUM", true) }.orEmpty(),
                        album = tile.title,
                        artworkUrl = tile.artworkUrl,
                        audioStreamUrl = null,
                        durationMs = 210_000L,
                        sourceType = AudioSourceType.YTM_ADFREE
                    )
                ).tracks
            else -> {
                val known = _crates.value.values + _uiState.value.suggestedPlaylists +
                    _uiState.value.spotifyCratePlaylists + _uiState.value.ytmSessionPlaylists +
                    _uiState.value.vinylPressingPlaylists + _uiState.value.searchPlaylistsResults
                val curated = known.firstOrNull { it.id == tile.referenceId || "cur_${it.id}" == tile.id }
                    ?: SuggestedPlaylist(
                        id = tile.referenceId.ifBlank { tile.id.removePrefix("cur_") },
                        title = tile.title,
                        subtitle = tile.subtitle.ifBlank { "Curated Mix" },
                        badge = "MIX",
                        artworkUrl = tile.artworkUrl,
                        trackCount = 20,
                        seedQuery = tile.title,
                        externalPlaylistId = tile.referenceId.takeIf {
                            it.startsWith("ytm_pl_") || it.startsWith("pl_saavn_")
                        },
                        isYoutubePlaylist = tile.referenceId.startsWith("ytm_")
                    )
                curated.preloadedTracks.ifEmpty { repository.fetchCarouselPlaylistTracks(curated) }
            }
        }
    }

    fun playPlaylist(ref: PlaylistRef, mode: PlaylistPlay) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            val tracks = tracksFor(ref).filter { it.isPlayable }
            if (tracks.isEmpty()) {
                emitFeedback("No songs in ${ref.title}")
                return@launch
            }
            val state = _uiState.value
            val idle = state.queue.getOrNull(state.currentQueueIndex) == null
            when {
                mode == PlaylistPlay.SHUFFLE -> {
                    val mixed = tracks.shuffled()
                    playTrackFromContext(mixed.first(), mixed, true, 0)
                }
                mode == PlaylistPlay.NOW || idle -> playTrackFromContext(tracks.first(), tracks, true, 0)
                else -> {
                    val next = mode == PlaylistPlay.NEXT
                    _uiState.update {
                        val q = it.playQueue()
                        it.withQueue(if (next) q.playNextAll(tracks) else q.addAllToQueue(tracks))
                    }
                    emitFeedback(if (next) "Playing next • ${ref.title}" else "Added to Queue • ${ref.title}")
                    repository.prewarmTrackStream(tracks.first())
                }
            }
        }
    }

    fun downloadPlaylist(ref: PlaylistRef) {
        viewModelScope.launch {
            val tracks = tracksFor(ref)
            if (tracks.isEmpty()) emitFeedback("No songs in ${ref.title}")
            else downloadCollectionOffline(tracks, ref.title)
        }
    }

    /** NChord playlists are edited for real; anything else gets a local label only. */
    fun editPlaylistDetails(ref: PlaylistRef, name: String, description: String) {
        if (name.isBlank()) return
        if (ref.key.startsWith("upl_")) {
            val id = ref.key.removePrefix("upl_")
            val found = userPlaylists.value.firstOrNull { it.id == id || it.id == ref.key } ?: return
            renameUserPlaylist(found.id, name.trim(), description.trim())
        } else {
            triggerConfirmHaptic()
            viewModelScope.launch {
                repository.setPlaylistOverride(ref.key, name.trim(), description.trim())
                _uiState.update { state ->
                    state.copy(collectionStack = state.collectionStack.map { page ->
                        if (overrideKeyFor(page) != ref.key) page
                        else page.copy(title = name.trim(), subtitle = description.trim().ifBlank { page.subtitle })
                    })
                }
                emitFeedback("Renamed in NChord")
            }
        }
    }

    /** Moves [key] one step within [sectionKeys], the order the library is currently showing. */
    fun moveLibraryItem(sectionKeys: List<String>, key: String, step: Int) {
        val from = sectionKeys.indexOf(key)
        val to = from + step
        if (from < 0 || to !in sectionKeys.indices) return
        triggerHaptic()
        val reordered = sectionKeys.toMutableList().apply { add(to, removeAt(from)) }
        viewModelScope.launch {
            repository.setLibraryOrder(reordered + libraryOrder.value.filterNot { it in sectionKeys })
        }
    }

    fun hideFromLibrary(ref: PlaylistRef) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.setLibraryHidden(libraryHidden.value + ref.key)
            emitFeedback("Removed from Library • ${ref.title}")
        }
    }

    fun restoreHiddenLibraryItems() {
        triggerHaptic()
        viewModelScope.launch { repository.setLibraryHidden(emptySet()) }
    }

    fun saveUserPlaylistOrder(playlistId: String, trackIds: List<String>) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            repository.setPlaylistTracks(playlistId, trackIds)
            emitFeedback("Order saved")
        }
    }

    // ---- Spotify liked songs, both ways (Spotify mode only) --------------------

    fun syncSpotifyLikes(force: Boolean = false) {
        if (!com.example.data.remote.PlaybackSources.spotifyOnly) return
        if (likesSyncJob?.isActive == true) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (!force && lastLikesSyncAt != 0L && now - lastLikesSyncAt < 60_000L) return
        lastLikesSyncAt = now
        likesSyncJob = viewModelScope.launch {
            repository.syncSpotifyLikes()?.let { emitFeedback(it) }
        }
    }

    fun downloadTrackOffline(track: TrackItem) {
        if (downloadProgress.value.containsKey(track.id)) return
        triggerConfirmHaptic()
        emitFeedback("Downloading • ${track.title}")
        viewModelScope.launch {
            val res = repository.downloadTrackForOffline(track)
            res.fold(
                onSuccess = {
                    emitFeedback("Downloaded for offline • ${track.title}")
                },
                onFailure = { err ->
                    emitFeedback(err.localizedMessage ?: "Download failed")
                }
            )
        }
    }

    fun removeOfflineDownload(track: TrackItem) {
        triggerHaptic()
        viewModelScope.launch {
            repository.removeOfflineDownload(track.id)
            emitFeedback("Removed offline copy • ${track.title}")
        }
    }

    fun downloadCollectionOffline(tracks: List<TrackItem>, collectionTitle: String) {
        val pending = tracks.filter { it.id !in downloadedTrackIds.value }
        if (pending.isEmpty()) {
            emitFeedback("All songs already downloaded")
            return
        }
        triggerConfirmHaptic()
        emitFeedback("Downloading ${pending.size} songs • $collectionTitle")
        viewModelScope.launch {
            var completed = 0
            pending.forEach { t ->
                if (repository.downloadTrackForOffline(t).isSuccess) {
                    completed++
                }
            }
            emitFeedback("Offline Vault ready • $completed/${pending.size} saved")
        }
    }

    fun clearPlaybackQueue() {
        triggerHaptic()
        val current = audioState.value.currentTrack
        _uiState.update {
            it.copy(
                queue = if (current != null) listOf(current) else emptyList(),
                currentQueueIndex = if (current != null) 0 else -1,
                userQueuedCount = 0
            )
        }
        emitFeedback("Queue cleared")
    }

    fun setSleepTimer(minutes: Int?) {
        triggerConfirmHaptic()
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingMinutes = minutes) }
        when {
            minutes == null -> emitFeedback("Sleep timer off")
            minutes == -1 -> emitFeedback("Sleep at end of track")
            minutes > 0 -> {
                emitFeedback("Sleep timer • ${minutes}m")
                sleepTimerJob = viewModelScope.launch {
                    var rem = minutes
                    while (rem > 0) {
                        delay(60_000L)
                        rem -= 1
                        _uiState.update { it.copy(sleepTimerRemainingMinutes = rem.takeIf { r -> r > 0 }) }
                    }
                    if (audioState.value.isPlaying) {
                        audioEngine.togglePlayPause()
                    }
                    _uiState.update { it.copy(sleepTimerRemainingMinutes = null) }
                    emitFeedback("Sleep timer paused playback")
                }
            }
        }
    }

    fun connectLastFm(username: String, passwordOptional: String) {
        triggerConfirmHaptic()
        _remoteScrobblerMeta.update { it.copy(isSyncing = true, statusMessage = "Connecting Last.fm…") }
        viewModelScope.launch {
            val res = repository.connectLastFmAccount(username, passwordOptional)
            res.fold(
                onSuccess = { snap ->
                    _remoteScrobblerMeta.update {
                        it.copy(
                            remotePlayCount = snap.totalPlayCount,
                            remoteTopArtists = snap.topArtists,
                            remoteRecentTracks = snap.recentTracks,
                            isSyncing = false,
                            statusMessage = snap.statusSummary
                        )
                    }
                    emitFeedback("Last.fm Connected • ${username.trim()}")
                },
                onFailure = { err ->
                    _remoteScrobblerMeta.update {
                        it.copy(isSyncing = false, statusMessage = err.localizedMessage ?: "Last.fm error")
                    }
                    emitFeedback(err.localizedMessage ?: "Last.fm connection failed")
                }
            )
        }
    }

    fun connectListenBrainz(username: String, tokenOptional: String) {
        triggerConfirmHaptic()
        _remoteScrobblerMeta.update { it.copy(isSyncing = true, statusMessage = "Connecting ListenBrainz…") }
        viewModelScope.launch {
            val res = repository.connectListenBrainzAccount(username, tokenOptional)
            res.fold(
                onSuccess = { snap ->
                    _remoteScrobblerMeta.update {
                        it.copy(
                            remotePlayCount = snap.totalPlayCount,
                            remoteTopArtists = snap.topArtists,
                            remoteRecentTracks = snap.recentTracks,
                            isSyncing = false,
                            statusMessage = snap.statusSummary
                        )
                    }
                    emitFeedback("ListenBrainz Connected • ${username.trim()}")
                },
                onFailure = { err ->
                    _remoteScrobblerMeta.update {
                        it.copy(isSyncing = false, statusMessage = err.localizedMessage ?: "ListenBrainz error")
                    }
                    emitFeedback(err.localizedMessage ?: "ListenBrainz connection failed")
                }
            )
        }
    }

    fun syncScrobblerNow(silent: Boolean = false) {
        if (!silent) triggerHaptic()
        _remoteScrobblerMeta.update { it.copy(isSyncing = true) }
        viewModelScope.launch {
            val snap = repository.refreshScrobblerRemoteSnapshot()
            _remoteScrobblerMeta.update {
                it.copy(
                    remotePlayCount = snap.totalPlayCount,
                    remoteTopArtists = snap.topArtists,
                    remoteRecentTracks = snap.recentTracks,
                    isSyncing = false,
                    statusMessage = snap.statusSummary.ifBlank { "Synced" }
                )
            }
            if (!silent) emitFeedback("Scrobbler & Insights synced")
        }
    }

    fun disconnectScrobbler() {
        triggerHaptic()
        viewModelScope.launch {
            repository.disconnectScrobbler()
            _remoteScrobblerMeta.value = ScrobblerConfigAndState()
            emitFeedback("Scrobbler disconnected")
        }
    }

    fun importPlaylistFromUrl(url: String) {
        triggerConfirmHaptic()
        emitFeedback("Syncing playlist…")
        viewModelScope.launch {
            val res = repository.importExternalPlaylistUrl(url)
            res.fold(
                onSuccess = { pl ->
                    emitFeedback("Synced • ${pl.name}")
                    openUserPlaylist(pl)
                },
                onFailure = { err ->
                    emitFeedback(err.localizedMessage ?: "Playlist import failed")
                }
            )
        }
    }

    // =========================================================================
    // NAVIGATION & SEARCH (ALL / SONGS / PLAYLISTS / SPOTIFY)
    // =========================================================================

    fun selectTab(tab: NothingTab) {
        if (_uiState.value.isAccountPageOpen) {
            _uiState.update { it.copy(isAccountPageOpen = false) }
        }
        if (_uiState.value.activeCollectionPage != null) {
            activeUserPlaylistObserverJob?.cancel()
            _uiState.update { it.copy(collectionStack = emptyList()) }
            if (_uiState.value.activeTab == tab) {
                if (tab == NothingTab.SEARCH) {
                    triggerHaptic()
                    _uiState.update { it.copy(searchKeyboardRequestNonce = it.searchKeyboardRequestNonce + 1) }
                }
                return
            }
        }
        if (_uiState.value.activeTab == tab) {
            if (tab == NothingTab.SEARCH) {
                triggerHaptic()
                _uiState.update { it.copy(searchKeyboardRequestNonce = it.searchKeyboardRequestNonce + 1) }
            }
            return
        }
        triggerHaptic()
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun setAccountPageOpen(open: Boolean) {
        triggerHaptic()
        _uiState.update {
            it.copy(
                isAccountPageOpen = open,
                isFullPlayerOpen = if (open) false else it.isFullPlayerOpen
            )
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        triggerHaptic()
        val updated = (_uiState.value.lyricsOffsetMs + deltaMs).coerceIn(-10_000L, 10_000L)
        _uiState.update { it.copy(lyricsOffsetMs = updated) }
        val sec = updated / 1000.0
        val sign = if (sec > 0) "+" else ""
        emitFeedback("Lyrics sync • ${sign}${"%.1f".format(sec)}s")
    }

    fun resetLyricsOffset() {
        triggerHaptic()
        _uiState.update { it.copy(lyricsOffsetMs = 0L) }
        emitFeedback("Lyrics sync reset")
    }

    fun setFullPlayerOpen(open: Boolean) {
        triggerHaptic()
        _uiState.update { it.copy(isFullPlayerOpen = open) }
    }

    suspend fun smartFind(query: String, limit: Int): List<TrackItem> =
        repository.searchStreamingCatalog(query, limit).getOrDefault(emptyList())

    fun saveCrate(name: String, tracks: List<TrackItem>) {
        viewModelScope.launch {
            val playlist = repository.createUserPlaylist(name, "Smart search crate", syncToSpotify = false)
            tracks.forEach { repository.addTrackToUserPlaylist(playlist.id, it) }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query, searchError = null, searchNotice = null) }
        searchDebounceJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    searchPlaylistsResults = emptyList(),
                    isSearching = false
                )
            }
            return
        }
        searchDebounceJob = viewModelScope.launch {
            delay(260L)
            executeSearch(query.trim())
        }
    }

    fun setSearchFilter(filter: SearchFilter) {
        triggerHaptic()
        _uiState.update { it.copy(searchFilter = filter) }
    }

    fun toggleSearchSource(useSpotify: Boolean) {
        triggerHaptic()
        _uiState.update { it.copy(searchUseSpotify = useSpotify, searchError = null, searchNotice = null) }
        val q = _uiState.value.searchQuery.trim()
        if (q.length >= 2) {
            viewModelScope.launch { executeSearch(q) }
        }
    }

    private suspend fun executeSearch(query: String) {
        _uiState.update { it.copy(isSearching = true, searchError = null, searchNotice = null) }
        val useSp = _uiState.value.searchUseSpotify

        if (useSp) {
            val spRes = repository.searchSpotifyCatalogRich(query)
            spRes.fold(
                onSuccess = { payload ->
                    _uiState.update {
                        it.copy(
                            searchResults = payload.tracks,
                            searchPlaylistsResults = payload.playlists,
                            isSearching = false,
                            searchNotice = if (!payload.usedLiveSpotifyApi && !it.spotifyProfile.isConnected) {
                                "Showing open catalog • Connect your Spotify Client ID in Studio for personal Spotify sync"
                            } else null,
                            searchError = if (payload.tracks.isEmpty() && payload.playlists.isEmpty()) {
                                "No matches for \"$query\""
                            } else null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            searchResults = emptyList(),
                            searchPlaylistsResults = emptyList(),
                            isSearching = false,
                            searchError = err.localizedMessage ?: "Search unavailable"
                        )
                    }
                }
            )
        } else {
            coroutineScope {
                val tracksDeferred = async { repository.searchStreamingCatalog(query, limit = 24) }
                val playlistsDeferred = async { repository.searchPlaylists(query, limit = 8) }
                val tracksRes = tracksDeferred.await()
                val playlists = playlistsDeferred.await()

                tracksRes.fold(
                    onSuccess = { tracks ->
                        _uiState.update {
                            it.copy(
                                searchResults = tracks,
                                searchPlaylistsResults = playlists,
                                isSearching = false,
                                searchError = if (tracks.isEmpty() && playlists.isEmpty()) {
                                    "No matches for \"$query\""
                                } else null
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update {
                            it.copy(
                                searchResults = emptyList(),
                                searchPlaylistsResults = playlists,
                                isSearching = false,
                                searchError = if (playlists.isEmpty()) {
                                    err.localizedMessage ?: "Search unavailable"
                                } else null
                            )
                        }
                    }
                )
            }
        }
    }

    // =========================================================================
    // SPOTIFY PKCE OAUTH & TWO-WAY ACCOUNT SYNC
    // =========================================================================

    fun launchSpotifyOAuth(clientIdInput: String, onLaunchBrowser: (Uri) -> Unit) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            val uri = repository.prepareSpotifyAuthUri(clientIdInput)
            if (uri != null) {
                onLaunchBrowser(uri)
            } else {
                _uiState.update {
                    it.copy(spotifyStatusBanner = "Enter a valid Spotify Client ID first.")
                }
            }
        }
    }

    /** Saves the artist picks first: finishing the Spotify round trip also finishes onboarding. */
    fun connectSpotifyFromOnboarding(clientId: String, picks: List<String>, onLaunchBrowser: (Uri) -> Unit) {
        viewModelScope.launch { repository.setFavoriteArtists(picks) }
        if (clientId.isBlank()) emitFeedback("Paste your Spotify client ID first")
        else launchSpotifyOAuth(clientId, onLaunchBrowser)
    }

    fun handleIncomingOAuthIntent(uri: Uri?) {
        if (uri == null) return
        if (uri.scheme == "nothingchord" && uri.host == "callback") {
            val error = uri.getQueryParameter("error")
            val code = uri.getQueryParameter("code")
            val returnedState = uri.getQueryParameter("state")
            if (!error.isNullOrBlank()) {
                viewModelScope.launch { repository.abortSpotifyHandshake() }
                _uiState.update {
                    it.copy(
                        isAccountPageOpen = true,
                        isSpotifyLoading = false,
                        spotifyStatusBanner = "Authorization cancelled ($error)"
                    )
                }
                return
            }
            if (!code.isNullOrBlank()) {
                viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isAccountPageOpen = true,
                            isSpotifyLoading = true,
                            spotifyStatusBanner = "Connecting Spotify PKCE…"
                        )
                    }
                    val exchange = repository.handleSpotifyOAuthCode(
                        code = code,
                        returnedState = returnedState
                    )
                    if (exchange.isSuccess) {
                        repository.completeOnboarding()
                        emitFeedback("Spotify Connected & Syncing")
                        syncSpotifyData()
                    } else {
                        val err = exchange.exceptionOrNull()
                        val banner = if (err is SecurityException) {
                            "Security check failed (state mismatch). Please start Connect Spotify again."
                        } else {
                            "Token exchange failed. Verify Redirect URI nothingchord://callback"
                        }
                        _uiState.update {
                            it.copy(
                                isSpotifyLoading = false,
                                spotifyStatusBanner = banner
                            )
                        }
                    }
                }
            }
        }
    }

    fun syncSpotifyData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSpotifyLoading = true, spotifyStatusBanner = null) }
            val result = repository.fetchSpotifyDashboard()
            result.fold(
                onSuccess = { (profile, playlists, topTracks) ->
                    _uiState.update { state ->
                        val pureCrates = state.spotifyCratePlaylists.filterNot { it.isSpotifyPlaylist }
                        state.copy(
                            spotifyProfile = profile,
                            spotifyPlaylists = playlists,
                            spotifyTopTracks = topTracks,
                            spotifyCratePlaylists = mergeSpotifyIntoCarousel(playlists, pureCrates),
                            isSpotifyLoading = false,
                            spotifyStatusBanner = null
                        )
                    }
                    syncSpotifyLikes()
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSpotifyLoading = false,
                            spotifyProfile = SpotifyProfileState(isConnected = false),
                            spotifyStatusBanner = err.localizedMessage ?: "Spotify sync failed"
                        )
                    }
                }
            )
        }
    }

    fun disconnectSpotifyAccount() {
        triggerConfirmHaptic()
        emitFeedback("Spotify Disconnected")
        viewModelScope.launch {
            repository.disconnectSpotify()
            _uiState.update { state ->
                state.copy(
                    spotifyProfile = SpotifyProfileState(isConnected = false),
                    spotifyPlaylists = emptyList(),
                    spotifyTopTracks = emptyList(),
                    suggestedPlaylists = state.suggestedPlaylists.filterNot { it.isSpotifyPlaylist },
                    spotifyStatusBanner = "Disconnected"
                )
            }
        }
    }

    fun triggerSpotifyRemoteAction(action: String) {
        triggerHaptic()
        viewModelScope.launch {
            val ok = repository.sendSpotifyRemoteTransport(action)
            if (ok) {
                delay(350L)
                syncSpotifyData()
            } else {
                _uiState.update {
                    it.copy(spotifyStatusBanner = "Requires an active Spotify Premium device")
                }
            }
        }
    }

    // =========================================================================
    // AUDIO ENGINE PLAYBACK & BITCHORD QUALITY TIERS
    // =========================================================================

    fun playTrackFromContext(
        track: TrackItem,
        contextQueue: List<TrackItem> = listOf(track),
        silentFeedback: Boolean = false,
        startIndex: Int? = null,
        preparedQueue: com.example.domain.PlayQueue<TrackItem>? = null
    ) {
        triggerConfirmHaptic()
        playTrackJob?.cancel()
        retryJob?.cancel()
        if (!autoSkipping) autoSkips = 0
        val newIds = contextQueue.map { it.id }
        val oldIds = _uiState.value.queue.map { it.id }
        // Appending to the queue keeps shuffle history; a different queue resets it.
        if (preparedQueue == null && newIds.take(oldIds.size) != oldIds) {
            shufflePlayed.clear()
            stopRadio()
        }
        lyricsResyncJob?.cancel()
        streamRetryAttempt = 0
        lastLyricsTrackId = track.id
        lastLyricsDurationMs = track.durationMs

        val effectiveQueue = if (contextQueue.isEmpty()) listOf(track) else contextQueue
        val spotify = com.example.data.remote.PlaybackSources.spotifyOnly
        // Explicit index keeps duplicate queue entries from jumping back to the first copy.
        val idx = startIndex?.takeIf { effectiveQueue.getOrNull(it)?.id == track.id }
            ?: effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val currentSettings = glyphSettings.value

        if (spotify) {
            // Spotify's own quality, not our analysis copy: Premium 320k, free 160k.
            val premium = _uiState.value.spotifyProfile.productTier.equals("premium", ignoreCase = true)
            audioEngine.prepareRemote(track, spotifyPremium = premium)
        }
        else audioEngine.prepareImmediateFeedback(track, currentSettings.audioQualityTier)
        if (!silentFeedback) {
            emitFeedback("Playing • ${track.title}")
        }

        val order = preparedQueue ?: _uiState.value.playQueue().jumpTo(effectiveQueue, idx)
        _uiState.update {
            it.withQueue(order).copy(
                previousTrack = playHistory.lastOrNull { t -> t.id != track.id },
                lyrics = emptyList(),
                isLyricsLoading = true,
                lyricsOffsetMs = 0L
            )
        }

        playTrackJob = viewModelScope.launch {
            // Fetch synced lyrics immediately in parallel with stream resolution
            val lyricsJob = launch {
                val fetchedLyrics = repository.fetchSyncedLyrics(
                    trackTitle = track.title,
                    artistName = track.artist,
                    durationMs = track.durationMs
                )
                _uiState.update {
                    it.copy(
                        lyrics = fetchedLyrics,
                        isLyricsLoading = false
                    )
                }
            }

            if (spotify) {
                val uri = repository.spotifyUri(track)
                val error = if (uri == null) {
                    "Couldn't find it on Spotify. Check you're connected"
                } else {
                    audioEngine.expectRemote(uri)
                    refreshSpotifyAnalysis(track)
                    repository.playOnSpotify(uri)
                }
                if (error != null) {
                    audioEngine.fail(error)
                    emitFeedback(error)
                    return@launch
                }
                if (playHistory.lastOrNull()?.id != track.id) {
                    playHistory.addLast(track)
                    if (playHistory.size > 200) playHistory.removeFirst()
                }
                launch { repository.recordScrobbleAndSync(track, isOfflinePlay = false) }
                val settings = glyphSettings.value
                if (order.index == order.tracks.lastIndex && _uiState.value.repeatMode == RepeatModeState.OFF &&
                    (settings.automixEnabled || settings.endlessFlowEnabled || _uiState.value.flowShuffle)
                ) {
                    triggerAutomixExtension(track, playWhenFound = false)
                }
                _uiState.value.let { s -> s.queue.getOrNull(s.currentQueueIndex + 1) }?.let { next ->
                    launch { repository.spotifyUri(next) }
                }
                return@launch
            }

            var resolved = kotlinx.coroutines.withTimeoutOrNull(8_500L) {
                repository.resolvePlayableStream(track, forceAlternate = false, attemptIndex = 0)
            }
            if (resolved == null || resolved.url.isNullOrBlank()) {
                streamRetryAttempt = 1
                // Another engine and another upload of the same song, whichever answers first.
                resolved = firstPlayable(
                    { repository.resolvePlayableStream(track, forceAlternate = true, attemptIndex = 1) },
                    { repository.resolveFromOtherUploads(track) }
                )
            }
            if (resolved == null || resolved.url.isNullOrBlank()) {
                streamRetryAttempt = 2
                resolved = kotlinx.coroutines.withTimeoutOrNull(16_000L) {
                    repository.resolvePlayableStream(track, forceAlternate = true, attemptIndex = 2)
                }
            }
            if (resolved == null || resolved.url.isNullOrBlank()) {
                // Usually a network blip: one more full pass before giving up.
                kotlinx.coroutines.delay(2_000L)
                resolved = kotlinx.coroutines.withTimeoutOrNull(16_000L) {
                    repository.resolvePlayableStream(track)
                }
            }
            if (resolved == null || resolved.url.isNullOrBlank()) {
                lyricsJob.cancel()
                giveUpOn(track)
                return@launch
            }

            if (track.id in unplayableTrackIds.value) {
                launch { repository.clearTrackUnplayable(track.id) }
            }

            val isOfflineVaultPlay = resolved.containerLabel == "IN-APP VAULT" ||
                track.id in downloadedTrackIds.value
            val enrichedTrack = track.copy(
                audioStreamUrl = resolved.url ?: track.audioStreamUrl,
                durationMs = resolved.durationMs.coerceAtLeast(30_000L),
                streamQualityBadge = if (isOfflineVaultPlay) {
                    "OFFLINE • ${resolved.codecLabel}"
                } else {
                    "${resolved.codecLabel} • ${resolved.bitrateKbps}k"
                },
                isDownloaded = isOfflineVaultPlay,
                isPlayable = true
            )
            audioEngine.playTrack(
                track = enrichedTrack,
                resolved = resolved,
                qualityTier = currentSettings.audioQualityTier,
                bitPerfectUsb = currentSettings.bitPerfectUsbDac,
                allowRetryCallback = true
            )
            if (!isOfflineVaultPlay && track.sourceType != AudioSourceType.LOCAL_FILE &&
                !resolved.codecLabel.startsWith("FLAC") &&
                resolved.containerLabel != com.example.player.PlayCache.LABEL
            ) {
                launch {
                    val better = repository.findLosslessUpgrade(track) ?: return@launch
                    kotlinx.coroutines.withTimeoutOrNull(20_000L) {
                        audioState.first { it.currentTrack?.id == track.id && !it.isBuffering }
                    } ?: return@launch
                    audioEngine.upgradeStream(track.id, better, currentSettings.audioQualityTier, currentSettings.bitPerfectUsbDac)
                }
            }
            if (playHistory.lastOrNull()?.id != track.id) {
                playHistory.addLast(track)
                if (playHistory.size > 200) playHistory.removeFirst()
            }

            // Record recent playlist/collection tile when playing inside a collection page
            _uiState.value.activeCollectionPage?.let { activePage ->
                val (tileId, kind, refId) = when (activePage.type) {
                    CollectionPageType.USER_PLAYLIST -> Triple(
                        "upl_${activePage.userPlaylistId}",
                        RecentTileKind.USER_PLAYLIST,
                        activePage.userPlaylistId.orEmpty()
                    )
                    CollectionPageType.SPOTIFY_PLAYLIST -> Triple(
                        "sp_${activePage.spotifyPlaylistId}",
                        RecentTileKind.SPOTIFY_PLAYLIST,
                        activePage.spotifyPlaylistId.orEmpty()
                    )
                    CollectionPageType.ALBUM -> Triple(
                        "alb_${activePage.id.removePrefix("album_lookup_")}",
                        RecentTileKind.ALBUM,
                        activePage.id
                    )
                    CollectionPageType.ARTIST -> Triple(
                        "art_${activePage.id.removePrefix("artist_lookup_")}",
                        RecentTileKind.ARTIST,
                        activePage.id
                    )
                    else -> Triple(
                        "cur_${activePage.id.removePrefix("col_")}",
                        RecentTileKind.CURATED_PLAYLIST,
                        activePage.id.removePrefix("col_")
                    )
                }
                if (refId.isNotBlank() && smartKindFor(refId) == null) {
                    val subtitleToSave = when (activePage.type) {
                        CollectionPageType.ALBUM -> activePage.artistNameForNav ?: activePage.subtitle
                        CollectionPageType.ARTIST -> "ARTIST"
                        else -> activePage.badge
                    }
                    launch {
                        repository.recordRecentCollectionPlay(
                            id = tileId,
                            title = activePage.title,
                            subtitle = subtitleToSave,
                            artworkUrl = activePage.artworkUrl.ifBlank { enrichedTrack.artworkUrl },
                            kind = kind,
                            referenceId = refId
                        )
                    }
                }
            }

            // Unified play tracking: records in Nchord Insights DB + Last.fm/ListenBrainz + Spotify stats sync
            launch {
                repository.recordScrobbleAndSync(enrichedTrack, isOfflinePlay = isOfflineVaultPlay)
                if (_uiState.value.spotifyProfile.isConnected) {
                    repository.fetchSpotifyDashboard().onSuccess { (profile, _, topTracks) ->
                        _uiState.update { s ->
                            s.copy(spotifyProfile = profile, spotifyTopTracks = topTracks)
                        }
                    }
                }
            }

            // On the last track, extend the queue now so there is no gap at the end.
            val settings = glyphSettings.value
            if (order.index == order.tracks.lastIndex && _uiState.value.repeatMode == RepeatModeState.OFF &&
                (settings.automixEnabled || settings.endlessFlowEnabled || _uiState.value.flowShuffle)
            ) {
                triggerAutomixExtension(track, playWhenFound = false)
            }

            _uiState.value.let { s -> s.queue.getOrNull(s.currentQueueIndex + 1) }?.let { nextTrack ->
                launch { repository.prewarmTrackStream(nextTrack) }
            }

            lyricsJob.join()
        }
    
        if (radioOn) {
            val s = _uiState.value
            if (s.queue.lastIndex - s.currentQueueIndex <= 2) s.queue.lastOrNull()?.let(::extendRadio)
        }
    }

    private fun retryWithAlternateEngine(failedTrack: TrackItem) {
        retryJob?.cancel()
        retryJob = viewModelScope.launch {
            val currentSettings = glyphSettings.value
            val neverStarted = audioState.value.currentPositionMs < 5_000L
            while (streamRetryAttempt < 3) {
                val attempt = ++streamRetryAttempt
                val alt = repository.resolvePlayableStream(failedTrack, forceAlternate = true, attemptIndex = attempt)
                if (alt.url.isNullOrBlank()) continue
                audioEngine.playTrack(
                    track = failedTrack.copy(
                        audioStreamUrl = alt.url,
                        durationMs = alt.durationMs.coerceAtLeast(30_000L),
                        streamQualityBadge = "${alt.codecLabel} • ${alt.bitrateKbps}k"
                    ),
                    resolved = alt,
                    qualityTier = currentSettings.audioQualityTier,
                    bitPerfectUsb = currentSettings.bitPerfectUsbDac,
                    allowRetryCallback = true
                )
                return@launch
            }
            if (neverStarted) {
                repository.resolveFromOtherUploads(failedTrack)?.takeIf { !it.url.isNullOrBlank() }?.let { other ->
                    audioEngine.playTrack(
                        track = failedTrack.copy(audioStreamUrl = other.url),
                        resolved = other,
                        qualityTier = currentSettings.audioQualityTier,
                        bitPerfectUsb = currentSettings.bitPerfectUsbDac,
                        allowRetryCallback = false
                    )
                    return@launch
                }
                giveUpOn(failedTrack)
            } else {
                // It was already playing, so this is the connection, not the song. Stay on it.
                audioEngine.fail("Couldn't play. Tap play to retry")
                emitFeedback("Couldn't play • ${failedTrack.title}. Tap play to retry")
            }
        }
    }

    /** First non-empty stream from two attempts run side by side, within 10s. */
    private suspend fun firstPlayable(
        first: suspend () -> com.example.data.remote.ResolvedStreamResult?,
        second: suspend () -> com.example.data.remote.ResolvedStreamResult?
    ): com.example.data.remote.ResolvedStreamResult? = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
        kotlinx.coroutines.coroutineScope {
            val results = kotlinx.coroutines.channels.Channel<com.example.data.remote.ResolvedStreamResult?>(2)
            val jobs = listOf(first, second).map { attempt ->
                launch { results.send(runCatching { attempt() }.getOrNull()) }
            }
            var found: com.example.data.remote.ResolvedStreamResult? = null
            var received = 0
            while (found == null && received < jobs.size) {
                found = results.receive()?.takeIf { !it.url.isNullOrBlank() }
                received++
            }
            jobs.forEach { it.cancel() }
            found
        }
    }

    private fun isOnline(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        return manager?.activeNetwork != null
    }

    /**
     * Every route to [track] failed. Say so, and move on only if that is safe: online, something
     * is next, and we haven't already skipped twice in a row.
     */
    private suspend fun giveUpOn(track: TrackItem) {
        val state = _uiState.value
        val hasNext = state.queue.size > 1 &&
            (state.currentQueueIndex < state.queue.lastIndex || state.repeatMode == RepeatModeState.ALL)
        if (!isOnline() || !hasNext || autoSkips >= 2) {
            audioEngine.fail("Couldn't load. Tap play to retry")
            emitFeedback("Couldn't load • ${track.title}. Tap play to retry")
            return
        }
        audioEngine.fail("Couldn't play this song. Skipping…")
        emitFeedback("Can't play ${track.title} • skipping")
        delay(3_000L)
        // Anything the listener did meanwhile wins.
        if (audioState.value.errorMessage == null) return
        autoSkips++
        autoSkipping = true
        skipNext()
        autoSkipping = false
    }

    fun setAudioQualityTier(tier: AudioQualityTier) {
        triggerConfirmHaptic()
        emitFeedback("Quality • ${tier.title}")
        viewModelScope.launch {
            repository.setAudioQualityTier(tier)
        }
    }

    fun setMobileAudioQualityTier(tier: AudioQualityTier) {
        triggerHaptic()
        viewModelScope.launch { repository.setMobileAudioQualityTier(tier) }
    }

    fun setBitPerfectUsbDac(enabled: Boolean) {
        triggerHaptic()
        emitFeedback(if (enabled) "Bit-Perfect USB DAC On" else "USB Direct Off")
        viewModelScope.launch { repository.setBitPerfectUsbDac(enabled) }
    }

    fun setPlaybackSpeed(speed: Float) {
        triggerHaptic()
        val clamped = speed.coerceIn(0.5f, 2.0f)
        audioEngine.setPlaybackSpeed(clamped)
        viewModelScope.launch { repository.setPlaybackSpeed(clamped) }
    }

    fun togglePlayPause() {
        triggerHaptic()
        if (audioEngine.state.value.errorMessage != null) {
            val s = _uiState.value
            s.queue.getOrNull(s.currentQueueIndex)?.let {
                playTrackFromContext(it, s.queue, true, s.currentQueueIndex)
                return
            }
        }
        audioEngine.togglePlayPause()
    }

    fun seekToPosition(positionMs: Long) {
        triggerHaptic()
        audioEngine.seekTo(positionMs)
    }

    fun skipNext() {
        triggerHaptic()
        val state = _uiState.value
        val q = state.queue
        if (q.isEmpty()) return
        val unplayable = unplayableTrackIds.value
        val downloaded = downloadedTrackIds.value

        fun isPlayableCandidate(index: Int): Boolean {
            val item = q[index]
            return (item.isPlayable && item.id !in unplayable) || item.id in downloaded
        }

        // Queued songs beat shuffle.
        val queuedIdx = (state.currentQueueIndex + 1..state.currentQueueIndex + state.userQueuedCount)
            .firstOrNull { it in q.indices && isPlayableCandidate(it) }
        val nextIdx = if (queuedIdx != null) {
            if (state.shuffleEnabled) q.getOrNull(state.currentQueueIndex)?.let { shufflePlayed.addLast(it.id) }
            queuedIdx
        } else if (state.shuffleEnabled && q.size > 1) {
            q.getOrNull(state.currentQueueIndex)?.let { shufflePlayed.addLast(it.id) }
            val others = q.indices.filter { it != state.currentQueueIndex && isPlayableCandidate(it) }
            var pool = others.filter { q[it].id !in shufflePlayed }
            if (pool.isEmpty() && state.repeatMode == RepeatModeState.ALL) {
                shufflePlayed.clear()
                pool = others
            }
            if (pool.isNotEmpty()) pool.random() else return
        } else {
            var candidate = state.currentQueueIndex + 1
            while (candidate < q.size && !isPlayableCandidate(candidate)) {
                candidate++
            }
            if (candidate < q.size) {
                candidate
            } else if (state.repeatMode == RepeatModeState.ALL) {
                val wrapped = q.indices.firstOrNull { isPlayableCandidate(it) } ?: return
                wrapped
            } else {
                if (radioOn) {
                    skipWhenRadioLands = true
                    extendRadio(q.last())
                } else if (glyphSettings.value.automixEnabled || glyphSettings.value.endlessFlowEnabled || state.flowShuffle) {
                    triggerAutomixExtension(q.last())
                }
                return
            }
        }
        playTrackFromContext(q[nextIdx], q, true, nextIdx)
    }

    fun skipPrevious() {
        triggerHaptic()
        if (audioState.value.currentPositionMs > 3_500L) {
            audioEngine.seekTo(0L)
            return
        }
        val state = _uiState.value
        val current = state.queue.getOrNull(state.currentQueueIndex) ?: return
        while (playHistory.lastOrNull()?.id == current.id) playHistory.removeLast()
        val previous = playHistory.lastOrNull() ?: state.queue.getOrNull(state.currentQueueIndex - 1)
        if (previous == null) {
            audioEngine.seekTo(0L)
            return
        }
        val order = state.playQueue().backTo(previous)
        playTrackFromContext(previous, order.tracks, true, order.index, preparedQueue = order)
    }

    /** A song that died for lack of network picks up where it stopped when the network returns. */
    private fun resumeWhenBackOnline() {
        var failedAt = 0L
        viewModelScope.launch {
            audioState.map { it.errorMessage != null }.distinctUntilChanged().collect { failed ->
                failedAt = if (failed) android.os.SystemClock.elapsedRealtime() else 0L
            }
        }
        val network = appContext.getSystemService(android.content.Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager ?: return
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: android.net.Network) {
                viewModelScope.launch {
                    delay(1_500L)
                    val s = _uiState.value
                    val track = s.queue.getOrNull(s.currentQueueIndex) ?: return@launch
                    // Old failures stay put: music starting much later would be a surprise.
                    if (failedAt == 0L || android.os.SystemClock.elapsedRealtime() - failedAt > 10 * 60_000L) return@launch
                    val at = audioState.value.currentPositionMs
                    failedAt = 0L
                    playTrackFromContext(track, s.queue, true, s.currentQueueIndex)
                    audioEngine.resumeFrom(at)
                }
            }
        }
        runCatching { network.registerDefaultNetworkCallback(callback) }
        addCloseable(AutoCloseable { runCatching { network.unregisterNetworkCallback(callback) } })
    }

    private var playerDeckVisible = false
    private var analysisTrackId: String? = null
    private var analysisJob: Job? = null

    /**
     * Spotify mode: our player never receives the audio, so analyse a cheap copy of the same
     * song for its beat map. Only runs while the now-playing screen is on screen.
     */
    private fun refreshSpotifyAnalysis(track: TrackItem? = null) {
        val active = track ?: audioState.value.currentTrack ?: return
        if (!com.example.data.remote.PlaybackSources.spotifyOnly || !playerDeckVisible) return
        if (analysisTrackId == active.id) return
        analysisTrackId = active.id
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            val resolved = repository.resolveAnalysisStream(active) ?: return@launch
            // Spotify's own metadata carries the duration, so the match is checked at once.
            // A different master would put every beat in the wrong place: skip it.
            val playingDur = active.durationMs.takeIf { it > 0L }
                ?: audioState.value.durationMs.takeIf { it > 0L } ?: 0L
            if (playingDur > 0L && kotlin.math.abs(resolved.durationMs - playingDur) > 2_500L) return@launch
            audioEngine.startRemoteAnalysis(active, resolved)
        }
    }

    /** Called by the now-playing screen as it opens and closes. */
    fun setPlayerDeckVisible(visible: Boolean) {
        playerDeckVisible = visible
        if (visible) {
            refreshSpotifyAnalysis()
        } else {
            analysisJob?.cancel()
            analysisTrackId = null
            audioEngine.stopRemoteAnalysis()
        }
    }

    private fun handleTrackCompleted() {
        val state = _uiState.value
        if (state.sleepTimerRemainingMinutes == -1) {
            _uiState.update { it.copy(sleepTimerRemainingMinutes = null) }
            emitFeedback("Sleep timer ended playback")
            return
        }
        if (state.repeatMode == RepeatModeState.ONE) {
            // Replay the prepared player: no re-resolve, no re-buffer.
            audioEngine.seekTo(0L)
            audioEngine.togglePlayPause()
            return
        }
        skipNext()
    }

    fun shuffleLikedSongs() {
        val queue = savedTracks.value.shuffled()
        if (queue.isEmpty()) emitFeedback("No liked songs yet")
        else playTrackFromContext(queue.first(), queue)
    }

    private fun triggerAutomixExtension(seedTrack: TrackItem, playWhenFound: Boolean = true) {
        // Skip pressed while a prefetch is running: replace it with one that plays.
        if (!playWhenFound && radioOn) return
        if (extendJob?.isActive == true && !playWhenFound) return
        extendJob?.cancel()
        extendJob = viewModelScope.launch {
            val tasteLead = userTasteProfile.value.topAffinityArtists
                .firstOrNull { !it.equals(seedTrack.artist.substringBefore(",").trim(), ignoreCase = true) }
            val seedRes = repository.searchStreamingCatalog(seedTrack.artist, limit = 10).getOrDefault(emptyList())
            val tasteRes = if (!tasteLead.isNullOrBlank()) {
                repository.searchStreamingCatalog(tasteLead, limit = 6).getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val existingIds = _uiState.value.queue.map { it.id }.toSet()
            val candidatePool = (seedRes + tasteRes).filter { it.id !in existingIds }
            val freshTracks = com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                tracks = candidatePool,
                profile = userTasteProfile.value,
                unplayableIds = unplayableTrackIds.value
            )
            // Queue changed meanwhile: drop the result.
            if (_uiState.value.queue.none { it.id == seedTrack.id }) return@launch
            if (freshTracks.isNotEmpty() && !playWhenFound) {
                _uiState.update { it.copy(queue = it.queue + freshTracks) }
            } else if (freshTracks.isNotEmpty()) {
                val expandedQueue = _uiState.value.queue + freshTracks
                playTrackFromContext(freshTracks.first(), expandedQueue, silentFeedback = true)
            }
        }
    }

    /** Off (in order) -> Shuffle -> Flow -> Off. The current song is never touched. */
    fun toggleShuffle() {
        triggerHaptic()
        val state = _uiState.value
        val shuffle = !state.shuffleEnabled && !state.flowShuffle
        val flow = state.shuffleEnabled
        _uiState.update { it.copy(shuffleEnabled = shuffle, flowShuffle = flow) }
        viewModelScope.launch {
            repository.setShuffleEnabled(shuffle)
            repository.setFlowShuffle(flow)
        }
        emitFeedback(if (shuffle) "Shuffle" else if (flow) "Flow Shuffle" else "Playing in order")
        // Nothing to shuffle in a one-song queue: pull from Liked.
        if (shuffle && state.queue.size <= 1) {
            val ids = state.queue.map { it.id }.toSet()
            val extra = savedTracks.value.filter { it.id !in ids }.shuffled().take(30)
            _uiState.update { it.copy(queue = it.queue + extra) }
        }
        if (flow) queueFlowPicks()
    }

    private var flowJob: Job? = null

    /** Slots algorithm picks in right after the current song. */
    private fun queueFlowPicks() {
        val seed = _uiState.value.queue.getOrNull(_uiState.value.currentQueueIndex) ?: return
        flowJob?.cancel()
        flowJob = viewModelScope.launch {
            val artists = (listOf(seed.artist.substringBefore(",").trim()) +
                userTasteProfile.value.topAffinityArtists.shuffled().take(2)).distinct()
            val pool = artists.flatMap { repository.searchStreamingCatalog(it, limit = 10).getOrDefault(emptyList()) }
            val queued = _uiState.value.queue.map { it.title.lowercase() }.toSet()
            val picks = com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                tracks = pool.filter { it.title.lowercase() !in queued }.distinctBy { it.title.lowercase() },
                profile = userTasteProfile.value,
                unplayableIds = unplayableTrackIds.value
            ).take(10)
            if (!_uiState.value.flowShuffle || picks.isEmpty()) return@launch
            _uiState.update { st ->
                val at = (st.currentQueueIndex + 1 + st.userQueuedCount).coerceIn(0, st.queue.size)
                st.copy(queue = st.queue.toMutableList().apply { addAll(at, picks) })
            }
            emitFeedback("Flow • ${picks.size} songs up next")
        }
    }

    fun cycleRepeatMode() {
        triggerHaptic()
        val next = when (_uiState.value.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        viewModelScope.launch { repository.setRepeatMode(next) }
        emitFeedback(
            when (next) {
                RepeatModeState.OFF -> "Repeat Off"
                RepeatModeState.ALL -> "Repeat Queue"
                RepeatModeState.ONE -> "Repeat One"
            }
        )
    }

    // ---- Swipe deck ----
    private val model = com.example.domain.SwipeModel.shared
    private val previews = com.example.player.PreviewPlayer(appContext)
    private val _deck = MutableStateFlow<List<PreviewCard>>(emptyList())
    val deck: StateFlow<List<PreviewCard>> = _deck
    private class Undo(val card: PreviewCard, val restore: () -> Unit, val saved: Boolean, val queued: Boolean)
    private val undos = ArrayDeque<Undo>()
    private val shown = HashSet<String>()
    private var deckJob: Job? = null
    private val random = java.util.Random()
    private var genreTurn = (0..20).random()
    private fun hour() = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)

    init { viewModelScope.launch { trackListening() } }

    /** Counts audible time, not position, so seeking ahead earns nothing. */
    private suspend fun trackListening() {
        var track: TrackItem? = null
        var heard = 0L
        var last = 0L
        var dur = 0L
        suspend fun flush() {
            val t = track ?: return
            if (dur <= 0L || com.example.data.remote.PlaybackSources.spotifyOnly) return
            // Instant skips are stored but too noisy to train on.
            if (heard < 2_000L) return repository.setListened(t.id, heard)
            val w = com.example.domain.TasteAndSearchRankingEngine.listenWeight(heard, dur)
            model.learn(t, w > 0f && heard >= dur / 2, 0.5f * kotlin.math.abs(w), hour())
            repository.setListened(t.id, heard.coerceAtMost(dur))
        }
        audioEngine.state.collect { s ->
            val t = s.currentTrack
            val pos = s.currentPositionMs
            // A restart near the end is a replay: a new play.
            val replay = t?.id == track?.id && pos < 3_000L && dur > 0L && last > dur * 0.8
            if (t?.id != track?.id || replay) {
                flush()
                track = t
                heard = 0L
                dur = 0L
            } else if (s.isPlaying && pos - last in 1L..2_500L) {
                heard += pos - last
            }
            last = pos
            if (s.durationMs > 0L) dur = s.durationMs
        }
    }

    fun tasteStats() = model.stats()
    fun matchScore(t: TrackItem) = model.match(t, hour(), userTasteProfile.value)

    class TasteMeter(val value: Float, val delta: Float, val swipes: Int)
    private val _taste = MutableStateFlow(TasteMeter(0.5f, 0f, 0))
    val taste: StateFlow<TasteMeter> = _taste

    fun enterSwipe() {
        val s = model.stats()
        _taste.value = TasteMeter(model.confidence, 0f, s.likes + s.mids + s.hates)
        if (audioEngine.state.value.isPlaying) audioEngine.togglePlayPause()
        loadDeck()
    }

    fun loadDeck() {
        if (_deck.value.size >= 8 || deckJob?.isActive == true) return
        deckJob = viewModelScope.launch {
            val genres = listOf("pop", "hip hop", "indie", "electronic", "rock", "r&b", "bollywood", "jazz",
                "punjabi", "k-pop", "latin", "metal", "folk", "classical", "afrobeats", "lofi", "soul", "country")
            val stats = model.stats()
            val profile = userTasteProfile.value
            val top = (stats.phaseNow.map { it.first } + profile.topAffinityArtists).distinct().shuffled().take(3)
            // One artist strung to a favourite, so the deck walks outward along the board.
            val linked = top.flatMap { profile.graph.neighbours(com.example.domain.TasteAndSearchRankingEngine.normalizeText(it), 3) }
                .map(profile::nameOf).shuffled().take(1)
            val liked = (top + linked).distinct()
            // Rotating genres guarantee range over time, whatever the taste says.
            val explore = List(if (liked.isEmpty()) 6 else 3) { genres[genreTurn++ % genres.size] } +
                stats.genres.map { it.first }.shuffled().take(1)
            val owned = savedTracks.value.map { com.example.domain.songKey(it.title, it.artist) }.toHashSet()
            val (known, fresh) = withContext(Dispatchers.IO) {
                suspend fun fetch(terms: List<String>) = coroutineScope {
                    terms.map { async { PreviewApi.search(it, (0..3).random() * 15) } }.awaitAll().flatten()
                }
                fetch(liked) to fetch(explore)
            }
            val artists = _deck.value.map { it.track.artist.lowercase() }.toHashSet()
            fun pick(pool: List<PreviewCard>, n: Int): List<PreviewCard> {
                pool.forEach { model.traits[it.track.id] = listOf("g:" + it.genre, "e:" + it.year) }
                return pool.filter {
                        it.track.id !in model.seen && it.track.id !in shown &&
                            com.example.domain.songKey(it.track.title, it.track.artist) !in owned &&
                            it.track.artist.substringBefore(",").trim().lowercase() !in stats.avoided
                    }
                    .map { it to model.sample(it.track, hour(), userTasteProfile.value, random) }
                    .sortedByDescending { it.second }
                    .map { it.first }
                    .filter { artists.add(it.track.artist.lowercase()) }
                    .take(n)
            }
            val mine = pick(known, 8)
            val new = pick(fresh, 12 - mine.size).shuffled()
            // Every third card explores.
            val mixed = ArrayList<PreviewCard>()
            val m = mine.iterator()
            val x = new.iterator()
            while (m.hasNext() || x.hasNext()) {
                repeat(2) { if (m.hasNext()) mixed.add(m.next()) }
                if (x.hasNext()) mixed.add(x.next())
            }
            shown.addAll(mixed.map { it.track.id })
            _deck.value = _deck.value + mixed
        }
    }

    fun showCards() = previews.show(_deck.value)
    fun togglePreview() = previews.toggle()
    fun previewState() = previews.state()
    fun pausePreview() = previews.pause()
    fun leaveSwipe() = previews.release()

    fun queueSwipe(card: PreviewCard) = swipe(card, true, queue = true)

    fun swipe(card: PreviewCard, liked: Boolean?, queue: Boolean = false) {
        triggerHaptic()
        // A verdict after hearing more of the clip counts for more.
        val weight = (if (queue) 0.8f else 1f) * (0.7f + 0.6f * previews.state().first)
        val restore = model.checkpoint()
        val save = !queue && liked == true && glyphSettings.value.swipeRightAddsToLiked && card.track.id !in savedTrackIds.value
        undos.addLast(Undo(card, restore, save, queue))
        if (undos.size > 20) undos.removeFirst()
        model.judge(card.track, liked, hour())
        if (liked != null) model.learn(card.track, liked, weight, hour())
        model.tally(liked)
        model.markSeen(card.track.id)
        _taste.value = TasteMeter(model.confidence, model.confidence - _taste.value.value, _taste.value.swipes + 1)
        if (save) viewModelScope.launch {
            if (repository.toggleSaveTrack(card.track)) downloadIfLiked(card.track)
            emitFeedback("Added to Liked")
        }
        if (queue) {
            if (audioState.value.currentTrack == null || _uiState.value.queue.isEmpty()) {
                // Nothing loaded: park it in the player without talking over the preview.
                _uiState.update { it.copy(queue = listOf(card.track), currentQueueIndex = 0, userQueuedCount = 0) }
                audioEngine.prepareImmediateFeedback(card.track, glyphSettings.value.audioQualityTier)
                audioEngine.fail("Queued. Tap play")
                emitFeedback("Queued • ${card.track.title}")
            } else addTrackToQueueEnd(card.track)
        }
        // The three preloaded cards stay; the rest re-rank on what was just learned.
        val left = _deck.value.filterNot { it.track.id == card.track.id }
        val rest = left.drop(3)
            .filterNot { liked == false && it.track.artist.equals(card.track.artist, ignoreCase = true) }
            .map { it to model.sample(it.track, hour(), userTasteProfile.value, random) }
            .sortedByDescending { it.second }
            .map { it.first }
        _deck.value = left.take(3) + rest
        loadDeck()
    }

    fun undoSwipe() {
        val u = undos.removeLastOrNull() ?: return
        triggerHaptic()
        u.restore()
        if (u.queued) _uiState.update { state ->
            val q = state.playQueue()
            val at = q.tracks.indices.firstOrNull { it > q.index && q.tracks[it].id == u.card.track.id }
            if (at == null) state else state.withQueue(
                q.copy(
                    tracks = q.tracks.filterIndexed { i, _ -> i != at },
                    queued = if (at <= q.index + q.queued) (q.queued - 1).coerceAtLeast(0) else q.queued
                )
            )
        }
        _taste.value = TasteMeter(model.confidence, 0f, (_taste.value.swipes - 1).coerceAtLeast(0))
        if (u.saved) viewModelScope.launch {
            if (u.card.track.id in savedTrackIds.value) repository.toggleSaveTrack(u.card.track)
        }
        _deck.value = listOf(u.card) + _deck.value
    }

    fun shuffleDeck() {
        triggerConfirmHaptic()
        deckJob?.cancel()
        previews.release()
        _deck.value = emptyList()
        loadDeck()
    }

    fun toggleSaveTrack(track: TrackItem) {
        triggerConfirmHaptic()
        // Liking teaches more than un-liking takes back.
        val liking = track.id !in savedTrackIds.value
        model.learn(track, liking, if (liking) 0.8f else 0.4f, hour())
        viewModelScope.launch {
            val nowSaved = repository.toggleSaveTrack(track)
            if (nowSaved) downloadIfLiked(track)
            val syncSuffix = if (_uiState.value.spotifyProfile.isConnected) " & Spotify" else ""
            emitFeedback(if (nowSaved) "Saved to Library$syncSuffix" else "Removed from Saved")
        }
    }

    fun importLocalAudioUri(uri: Uri) {
        triggerConfirmHaptic()
        viewModelScope.launch {
            try {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }

            var displayName = "Local Track"
            runCatching {
                appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && cursor.moveToFirst()) {
                        displayName = cursor.getString(nameIdx)
                            ?.substringBeforeLast(".")
                            ?: displayName
                    }
                }
            }

            val importedTrack = TrackItem(
                id = "local_${uri.toString().hashCode()}",
                title = displayName,
                artist = "Device Storage",
                album = "Local",
                artworkUrl = "",
                audioStreamUrl = uri.toString(),
                durationMs = 180_000L,
                sourceType = AudioSourceType.LOCAL_FILE
            )

            _uiState.update { state ->
                val updated = listOf(importedTrack) + state.localImportedTracks.filter { it.id != importedTrack.id }
                state.copy(localImportedTracks = updated)
            }
            emitFeedback("Imported • $displayName")
            playTrackFromContext(
                importedTrack,
                listOf(importedTrack) + _uiState.value.localImportedTracks,
                silentFeedback = true
            )
        }
    }

    fun setOledDarkMode(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch { repository.setOledDarkMode(enabled) }
    }

    fun setGlyphReactive(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch { repository.setGlyphReactive(enabled) }
    }

    fun setAutomixEnabled(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch { repository.setAutomixEnabled(enabled) }
    }

    fun setTactileHaptics(enabled: Boolean) {
        audioEngine.triggerDetentHaptic(true)
        viewModelScope.launch { repository.setTactileHaptics(enabled) }
    }

    fun setHideUnplayableSongs(enabled: Boolean) {
        triggerHaptic()
        emitFeedback(if (enabled) "Unplayable songs hidden" else "Unplayable songs dimmed")
        viewModelScope.launch { repository.setHideUnplayableSongs(enabled) }
    }

    fun setDisplayRefreshPolicy(policy: com.example.data.model.DisplayRefreshPolicy) {
        triggerHaptic()
        emitFeedback("Refresh rate • ${policy.label}")
        viewModelScope.launch { repository.setDisplayRefreshPolicy(policy) }
    }

    fun setPlayerTheme(theme: com.example.data.model.PlayerThemeMode) {
        triggerHaptic()
        emitFeedback("Theme • ${theme.title}")
        viewModelScope.launch { repository.setPlayerTheme(theme) }
    }

    fun setKaraokeSingEnabled(enabled: Boolean) {
        triggerHaptic()
        emitFeedback(if (enabled) "Sing Mode On • Lead Vocals Reduced" else "Sing Mode Off")
        viewModelScope.launch { repository.setKaraokeSingEnabled(enabled) }
    }

    fun setEndlessFlowEnabled(enabled: Boolean) {
        triggerHaptic()
        emitFeedback(if (enabled) "Endless FLOW Station On" else "FLOW Off")
        viewModelScope.launch { repository.setEndlessFlowEnabled(enabled) }
    }

    fun setSwipeRightAddsToLiked(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch { repository.setSwipeRightAddsToLiked(enabled) }
    }

    fun setDownloadLiked(enabled: Boolean) {
        triggerHaptic()
        viewModelScope.launch { repository.setDownloadLiked(enabled) }
    }

    fun setDownloadQualityTier(tier: AudioQualityTier) {
        triggerHaptic()
        viewModelScope.launch { repository.setDownloadQualityTier(tier) }
    }

    /** "Download if liked": only for a like made here, never a bulk sync. */
    private fun downloadIfLiked(track: TrackItem) {
        if (glyphSettings.value.downloadLiked && !com.example.data.remote.PlaybackSources.spotifyOnly &&
            track.sourceType != AudioSourceType.LOCAL_FILE && track.id !in downloadedTrackIds.value
        ) downloadTrackOffline(track)
    }

    fun setSpatialEnabled(enabled: Boolean) {
        triggerHaptic()
        AudioDsp.applySpatial(enabled)
        viewModelScope.launch { repository.setSpatialEnabled(enabled) }
    }

    fun setLoudnessEnabled(enabled: Boolean) {
        triggerHaptic()
        AudioDsp.applyLoudness(enabled)
        viewModelScope.launch { repository.setLoudnessEnabled(enabled) }
    }

    fun setEqEnabled(enabled: Boolean) {
        triggerHaptic()
        _eqEnabled.value = enabled
        AudioDsp.applyEq(enabled, _eqBands.value)
        viewModelScope.launch { repository.setEqEnabled(enabled) }
    }

    /** Applies straight away (the processor glides); the store is written after the drag pauses. */
    fun setEqBand(index: Int, gainDb: Float) {
        val current = _eqBands.value
        if (index !in current.indices) return
        val next = current.toMutableList().also { it[index] = gainDb.coerceIn(-12f, 12f) }
        _eqBands.value = next
        AudioDsp.applyEq(_eqEnabled.value, next)
        eqPersistJob?.cancel()
        eqPersistJob = viewModelScope.launch {
            delay(350L)
            repository.setEqBands(next)
        }
    }

    fun resetEq() {
        triggerHaptic()
        val flat = List(7) { 0f }
        _eqBands.value = flat
        AudioDsp.applyEq(_eqEnabled.value, flat)
        viewModelScope.launch { repository.setEqBands(flat) }
    }

    fun setAutomixCrossfadeDuration(sec: Int) {
        triggerHaptic()
        emitFeedback("Crossfade • ${sec}s")
        viewModelScope.launch { repository.setAutomixCrossfadeDuration(sec) }
    }

    fun startEndlessFlowStation() {
        triggerConfirmHaptic()
        emitFeedback("FLOW Mix • Generating station")
        viewModelScope.launch {
            repository.setEndlessFlowEnabled(true)
            val profile = userTasteProfile.value
            val leadSeed = profile.topAffinityArtists.firstOrNull() ?: "Daft Punk"
            val secondSeed = profile.topAffinityArtists.getOrNull(1) ?: "The Weeknd"
            val res1 = repository.searchStreamingCatalog(leadSeed, limit = 12).getOrDefault(emptyList())
            val res2 = repository.searchStreamingCatalog(secondSeed, limit = 8).getOrDefault(emptyList())
            val pool = (res1 + res2).distinctBy { it.id }
            val ranked = com.example.domain.TasteAndSearchRankingEngine.rankDiscoveryTracks(
                tracks = pool,
                profile = profile,
                unplayableIds = unplayableTrackIds.value
            )
            if (ranked.isNotEmpty()) {
                playTrackFromContext(ranked.first(), ranked, silentFeedback = true)
                emitFeedback("FLOW Mix • Station Live")
            } else {
                emitFeedback("Unable to launch FLOW mix")
            }
        }
    }


    fun triggerHaptic() {
        audioEngine.triggerDetentHaptic(glyphSettings.value.tactileHaptics)
    }

    fun triggerConfirmHaptic() {
        audioEngine.triggerConfirmHaptic(glyphSettings.value.tactileHaptics)
    }

    override fun onCleared() {
        previews.release()
        super.onCleared()
        audioEngine.release()
    }

    companion object {
        private const val HOME_CACHE_TTL_MS = 6 * 60 * 60 * 1000L
        fun provideFactory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appCtx = context.applicationContext
                    com.example.data.remote.NetworkModule.initializeRuntimeCaches(appCtx)
                    val db = NothingChordDatabase.getInstance(appCtx)
                    val prefs = NothingPreferencesStore(appCtx)
                    val dlManager = InAppDownloadManager(appCtx)
                    val connectivity = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                    val repo = NothingMusicRepository(db.musicDao(), prefs, dlManager) {
                        connectivity?.isActiveNetworkMetered == true
                    }
                    val engine = NothingAudioEngine(appCtx)
                    return NothingChordViewModel(appCtx, repo, engine) as T
                }
            }
    }

    suspend fun spotifyLive(range: String) = repository.spotifyLive(range)
}
