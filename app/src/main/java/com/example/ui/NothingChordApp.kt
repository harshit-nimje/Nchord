package com.example.ui

import com.example.data.model.SuggestedPlaylist
import com.example.ui.components.PlaylistActions
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.isSpecified
import androidx.lifecycle.repeatOnLifecycle
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.BuildConfig
import com.example.data.update.UpdateChecker
import com.example.data.update.UpdateInfo
import com.example.data.model.GlyphSettings
import com.example.data.model.InsightsSnapshot
import com.example.data.model.RecentGridTile
import com.example.data.model.ScrobblerConfigAndState
import com.example.data.model.TrackItem
import com.example.data.model.UserPlaylist
import com.example.player.AudioEngineState
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.EqualizerSheet
import com.example.ui.components.FrostedGlassCapsule
import com.example.ui.components.LocalGlassBackdrop
import com.example.ui.components.LocalInsideBackdropRecording
import com.example.ui.components.LocalMarqueePaused
import com.example.ui.components.NothingCleanHeader
import com.example.ui.components.NothingFeedbackPill
import com.example.ui.components.NothingTrackOptionsSheet
import com.example.ui.components.PlaylistEditorDialog
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.components.recordGlassBackdrop
import com.example.ui.components.rememberGlassBackdropRig
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FullScreenNothingPlayer
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NothingMiniPlayerPill
import com.example.ui.screens.NothingOnboardingScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SourcesAndGlyphScreen

private data class DockItemSpec(
    val tab: NothingTab,
    val headerRes: Int,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val contentDesc: String,
    val testTag: String,
    /** Material glyphs fill their box differently; this makes them look the same size. */
    val iconSize: Dp = 26.dp
)

private val DOCK_ITEMS = listOf(
    DockItemSpec(
        NothingTab.HOME,
        R.string.header_home,
        Icons.Filled.Home,
        Icons.Outlined.Home,
        "Home",
        "nav_tab_discover"
    ),
    DockItemSpec(
        NothingTab.SEARCH,
        R.string.header_search,
        Icons.Filled.Search,
        Icons.Outlined.Search,
        "Search",
        "nav_tab_search"
    ),
    DockItemSpec(
        NothingTab.LIBRARY,
        R.string.header_library,
        Icons.Filled.LibraryMusic,
        Icons.Outlined.LibraryMusic,
        "Library",
        "nav_tab_library",
        23.5.dp
    ),
    DockItemSpec(
        NothingTab.SWIPE,
        R.string.header_swipe,
        Icons.Filled.Style,
        Icons.Outlined.Style,
        "Swipe",
        "nav_tab_swipe",
        23.5.dp
    ),
    DockItemSpec(
        NothingTab.SOURCES,
        R.string.header_sources,
        Icons.Filled.GraphicEq,
        Icons.Outlined.GraphicEq,
        "Studio",
        "nav_tab_sources"
    )
)

@Composable
fun NothingChordApp(viewModel: NothingChordViewModel) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bannerAudioState by viewModel.playbackBannerState.collectAsStateWithLifecycle()
    val unplayableTrackIds by viewModel.unplayableTrackIds.collectAsStateWithLifecycle()
    val hiddenHomePlaylistKeys by viewModel.hiddenHomePlaylistKeys.collectAsStateWithLifecycle()
    val userTasteProfile by viewModel.userTasteProfile.collectAsStateWithLifecycle()
    val savedTracks by viewModel.savedTracks.collectAsStateWithLifecycle()
    val dotArtwork = bannerAudioState.currentTrack?.artworkUrl.orEmpty()
    androidx.compose.runtime.LaunchedEffect(dotArtwork) {
        val found = if (dotArtwork.isBlank()) null else kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.example.ui.screens.extractVibrantArtworkAccent(context, dotArtwork)?.first
        }
        // Black-and-white art reports near-white: keep grey.
        dotAccent = found?.takeIf { it != Color(0xFFF5F5F7) } ?: Color.Unspecified
    }
    val savedIds by viewModel.savedTrackIds.collectAsStateWithLifecycle()
    val recentScrobbles by viewModel.recentScrobbles.collectAsStateWithLifecycle()
    val userPlaylists by viewModel.userPlaylists.collectAsStateWithLifecycle()
    val totalScrobbles by viewModel.totalScrobbles.collectAsStateWithLifecycle()
    val totalStreamedMs by viewModel.totalStreamedMs.collectAsStateWithLifecycle()
    val downloadedTracks by viewModel.downloadedTracks.collectAsStateWithLifecycle()
    val downloadedTrackIds by viewModel.downloadedTrackIds.collectAsStateWithLifecycle()
    val downloadProgress by viewModel.downloadProgress.collectAsStateWithLifecycle()
    val pinnedItemKeys by viewModel.pinnedItemKeys.collectAsStateWithLifecycle()
    val recentGridTiles by viewModel.homeRecentGridTiles.collectAsStateWithLifecycle()
    val scrobblerState by viewModel.scrobblerState.collectAsStateWithLifecycle()
    val insightsSnapshot by viewModel.insightsSnapshot.collectAsStateWithLifecycle()
    val glyphSettings by viewModel.glyphSettings.collectAsStateWithLifecycle()
    val eqEnabled by viewModel.eqEnabled.collectAsStateWithLifecycle()
    val eqBands by viewModel.eqBands.collectAsStateWithLifecycle()
    val isInitialPrefsLoaded by viewModel.isInitialPrefsLoaded.collectAsStateWithLifecycle()

    var editingPlaylistIdFromSheet by remember { mutableStateOf<String?>(null) }
    var showEqSheet by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    // The update the app found on launch, if GitHub has a newer release than this build.
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateDownloaded by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var updateInstalling by remember { mutableStateOf(false) }
    var updatePromptMessage by remember { mutableStateOf<String?>(null) }
    val updateScope = rememberCoroutineScope()
    val checkForUpdate: () -> Unit = {
        updateScope.launch {
            updateStatus = "Checking…"
            val info = UpdateChecker.latest()
            if (info == null) {
                updateStatus = "Couldn't reach GitHub"
            } else if (!UpdateChecker.isNewer(info.version, BuildConfig.VERSION_NAME)) {
                updateStatus = "Up to date · v${BuildConfig.VERSION_NAME}"
            } else {
                updateStatus = "v${info.version} available"
                updatePromptMessage = null
                pendingUpdate = info
            }
        }
    }
    var playerDismissedBySwipe by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.isFullPlayerOpen) {
        if (uiState.isFullPlayerOpen) {
            playerDismissedBySwipe = false
        }
    }

    if (!isInitialPrefsLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val safeLaunchExternalUri: (Uri) -> Unit = { uri ->
        val launched = runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
        }.isSuccess
        if (!launched) {
            viewModel.emitFeedback("No browser available on this device")
        }
    }

    if (!glyphSettings.onboardingCompleted) {
        NothingOnboardingScreen(
            settings = glyphSettings,
            onWifiQuality = { viewModel.setAudioQualityTier(it) },
            onMobileQuality = { viewModel.setMobileAudioQualityTier(it) },
            onTheme = { viewModel.setOledDarkMode(it) },
            onFinishOnboarding = { viewModel.completeOnboarding(it) },
            onConnectSpotify = { clientId, picks -> viewModel.connectSpotifyFromOnboarding(clientId, picks) { uri ->
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            } }
        )
        return
    }

    // Once per app load, after setup is done: ask GitHub for the latest release and offer it.
    LaunchedEffect(Unit) {
        val info = UpdateChecker.latest() ?: return@LaunchedEffect
        if (UpdateChecker.isNewer(info.version, BuildConfig.VERSION_NAME)) {
            pendingUpdate = info
        }
    }

    pendingUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            installing = updateInstalling,
            message = updatePromptMessage,
            downloaded = updateDownloaded,
            onLater = {
                if (!updateInstalling) {
                    pendingUpdate = null
                    updatePromptMessage = null
                }
            },
            onInstallNow = {
                if (!updateInstalling) updateScope.launch {
                    updateInstalling = true
                    updatePromptMessage = "Downloading v${info.version}…"
                    val apk = UpdateChecker.download(context, info) { done, total -> updateDownloaded = done to total }
                    updateDownloaded = null
                    if (apk == null) {
                        updatePromptMessage = "Download failed. Check your connection and try again."
                    } else if (UpdateChecker.install(context, apk)) {
                        pendingUpdate = null
                        updatePromptMessage = null
                        updateStatus = "Installer opened for v${info.version}"
                    } else {
                        updatePromptMessage = "Allow installs for Nchord, then tap Install now again."
                    }
                    updateInstalling = false
                }
            }
        )
    }

    if (!uiState.isFullPlayerOpen &&
        !uiState.isAccountPageOpen &&
        uiState.activeCollectionPage == null &&
        uiState.activeTab != NothingTab.HOME
    ) {
        BackHandler {
            viewModel.selectTab(NothingTab.HOME)
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalAudioUri(uri)
        }
    }

    val openSystemEqualizer: () -> Unit = {
        val eqLaunched = runCatching {
            val eqIntent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
                putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                putExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
            }
            context.startActivity(eqIntent)
        }.isSuccess
        if (!eqLaunched) {
            viewModel.emitFeedback("System EQ panel unavailable on this ROM")
        }
    }

    val shareTrack: (TrackItem) -> Unit = { track ->
        val shareText = buildString {
            append("${track.title} — ${track.artist}")
            val spId = track.spotifyTrackId ?: track.externalSpotifyUri?.substringAfterLast(":")
            if (!spId.isNullOrBlank()) {
                append("\nhttps://open.spotify.com/track/$spId")
            } else if (!track.youtubeVideoId.isNullOrBlank()) {
                append("\nhttps://music.youtube.com/watch?v=${track.youtubeVideoId}")
            }
        }
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, track.title)
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share Song"))
        }
    }

    var showAudioStatsHud by remember { mutableStateOf(false) }
    val currentTrackId by remember { derivedStateOf { bannerAudioState.currentTrack?.id } }
    val isPlaying by remember { derivedStateOf { bannerAudioState.isPlaying } }
    val hasActiveTrack by remember { derivedStateOf { bannerAudioState.currentTrack != null } }

    val previousQueueTrack = uiState.previousTrack
    val nextQueueTrack = remember(uiState.queue, uiState.currentQueueIndex) {
        if (uiState.currentQueueIndex >= 0) uiState.queue.getOrNull(uiState.currentQueueIndex + 1) else null
    }

    val activeSpec = DOCK_ITEMS.firstOrNull { it.tab == uiState.activeTab } ?: DOCK_ITEMS.first()

    // Global Edit Playlist Dialog triggered from long-press sheet
    val editingPlaylist = editingPlaylistIdFromSheet?.let { targetId ->
        userPlaylists.firstOrNull { it.id == targetId }
    }
    if (showEqSheet) {
        EqualizerSheet(
            enabled = eqEnabled,
            bands = eqBands,
            onToggle = { viewModel.setEqEnabled(it) },
            onBandChange = { index, gainDb -> viewModel.setEqBand(index, gainDb) },
            onReset = { viewModel.resetEq() },
            onOpenSystemEq = openSystemEqualizer,
            onDismiss = { showEqSheet = false },
        )
    }

    if (editingPlaylist != null) {
        PlaylistEditorDialog(
            isEditMode = true,
            initialName = editingPlaylist.name,
            initialDescription = editingPlaylist.description,
            onDismiss = { editingPlaylistIdFromSheet = null },
            onConfirm = { newName, newDesc ->
                viewModel.renameUserPlaylist(editingPlaylist.id, newName, newDesc)
            },
            onDeletePlaylist = {
                viewModel.deleteUserPlaylist(editingPlaylist.id)
                if (uiState.activeCollectionPage?.userPlaylistId == editingPlaylist.id) {
                    viewModel.popCollectionPage()
                }
            }
        )
    }

    // Global Extended Long-Press Song Options Sheet (works on every screen + Full-Screen Player)
    uiState.contextMenuTrack?.let { menuTrack ->
        val ctxPid = uiState.contextMenuPlaylistId
        val activeCol = uiState.activeCollectionPage
        val idxInPlaylist = if (ctxPid != null && activeCol?.userPlaylistId == ctxPid) {
            activeCol.tracks.indexOfFirst { it.id == menuTrack.id }
        } else -1
        val totalInPlaylist = if (ctxPid != null && activeCol?.userPlaylistId == ctxPid) {
            activeCol.tracks.size
        } else 0

        val isNowPlayingMenu = uiState.isFullPlayerOpen && menuTrack.id == currentTrackId
        // The exact track when we know it; with Spotify connected, a search otherwise.
        val spotifyLink = (menuTrack.spotifyTrackId
            ?: menuTrack.externalSpotifyUri?.takeIf { it.startsWith("spotify:track:") }?.substringAfterLast(":")
            ?: menuTrack.id.takeIf { it.startsWith("sp_") }?.removePrefix("sp_"))
            ?.takeIf { it.isNotBlank() }
            ?.let { "https://open.spotify.com/track/$it" }
            ?: "https://open.spotify.com/search/${Uri.encode("${menuTrack.title} ${menuTrack.artist}")}"
                .takeIf { uiState.spotifyProfile.isConnected }
        NothingTrackOptionsSheet(
            track = menuTrack,
            qualityLabel = if (isNowPlayingMenu) {
                val tel = bannerAudioState.streamTelemetry
                if (tel.bitrateKbps > 0 && !tel.codecLabel.startsWith("Resolving")) {
                    "${tel.codecLabel} • ${tel.bitrateKbps}k"
                } else {
                    "Resolving…"
                }
            } else null,
            onToggleAudioStats = { showAudioStatsHud = !showAudioStatsHud },
            isSaved = menuTrack.id in savedIds,
            isDownloaded = menuTrack.id in downloadedTrackIds,
            isDownloading = downloadProgress.containsKey(menuTrack.id),
            downloadProgress = downloadProgress[menuTrack.id],
            sleepTimerRemainingMinutes = uiState.sleepTimerRemainingMinutes,
            playlistContextId = ctxPid,
            trackIndexInPlaylist = idxInPlaylist,
            playlistTotalCount = totalInPlaylist,
            onDismiss = { viewModel.dismissTrackOptions() },
            onOpenInSpotify = spotifyLink?.let { link -> { safeLaunchExternalUri(link.toUri()) } },
            onToggleSave = { viewModel.toggleSaveTrack(menuTrack) },
            onDownloadOffline = { viewModel.downloadTrackOffline(menuTrack) },
            onRemoveOffline = { viewModel.removeOfflineDownload(menuTrack) },
            onSetSleepTimer = { viewModel.setSleepTimer(it) },
            onPlayNow = { viewModel.playRadio(menuTrack) },
            onPlayNext = { viewModel.playTrackNext(menuTrack) },
            onAddToQueue = { viewModel.addTrackToQueueEnd(menuTrack) },
            onOpenAddToPlaylist = { viewModel.openAddToPlaylistSheet(menuTrack) },
            onShareTrack = { shareTrack(menuTrack) },
            onStartTrackRadio = { viewModel.startTrackRadio(menuTrack) },
            onGoToAlbum = { viewModel.openAlbumForTrack(menuTrack) },
            onGoToArtist = {
                viewModel.openArtistPage(
                    artistName = menuTrack.artist,
                    artistIdHint = menuTrack.artistId,
                    fallbackArtwork = menuTrack.artworkUrl
                )
            },
            onMoveTrackUp = if (ctxPid != null && idxInPlaylist > 0) {
                { viewModel.moveTrackInUserPlaylist(ctxPid, idxInPlaylist, idxInPlaylist - 1) }
            } else null,
            onMoveTrackDown = if (ctxPid != null && idxInPlaylist in 0 until (totalInPlaylist - 1)) {
                { viewModel.moveTrackInUserPlaylist(ctxPid, idxInPlaylist, idxInPlaylist + 1) }
            } else null,
            onRemoveFromPlaylist = if (ctxPid != null) {
                { viewModel.removeTrackFromUserPlaylist(ctxPid, menuTrack.id) }
            } else null,
            onEditPlaylistDetails = if (ctxPid != null) {
                { editingPlaylistIdFromSheet = ctxPid }
            } else null
        )
    }

    // Global Add-to-Playlist Sheet
    uiState.addToPlaylistTargetTrack?.let { targetTrack ->
        AddToPlaylistSheet(
            track = targetTrack,
            userPlaylists = userPlaylists,
            spotifyPlaylists = uiState.spotifyPlaylists,
            onDismiss = { viewModel.dismissAddToPlaylistSheet() },
            onSelectUserPlaylist = { pl ->
                viewModel.addTrackToExistingUserPlaylist(pl, targetTrack)
            },
            onSelectSpotifyPlaylist = { sp ->
                viewModel.addTrackToConnectedSpotifyPlaylist(sp, targetTrack)
            },
            onCreateNewPlaylistWithTrack = { name, desc ->
                viewModel.createNewUserPlaylist(name, desc, initialTrack = targetTrack)
            }
        )
    }

    val isExpandedLayout = LocalConfiguration.current.screenWidthDp >= 720
    val isMainStageOccluded = (uiState.isFullPlayerOpen && hasActiveTrack) || uiState.isAccountPageOpen

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (isExpandedLayout) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    NavigationRailItem(
                        selected = uiState.isAccountPageOpen,
                        onClick = { viewModel.setAccountPageOpen(!uiState.isAccountPageOpen) },
                        icon = {
                            Icon(
                                imageVector = if (uiState.isAccountPageOpen) Icons.Filled.Person else Icons.Outlined.Person,
                                contentDescription = stringResource(R.string.header_account)
                            )
                        },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.background,
                            indicatorColor = MaterialTheme.colorScheme.onBackground,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.testTag("nav_rail_account")
                    )
                    DOCK_ITEMS.forEach { spec ->
                        val selected = !uiState.isAccountPageOpen &&
                            uiState.activeTab == spec.tab &&
                            uiState.activeCollectionPage == null
                        NavigationRailItem(
                            selected = selected,
                            onClick = { viewModel.selectTab(spec.tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) spec.activeIcon else spec.inactiveIcon,
                                    contentDescription = spec.contentDesc
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.background,
                                indicatorColor = MaterialTheme.colorScheme.onBackground,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag(spec.testTag)
                        )
                    }
                }
                VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), thickness = 1.dp)

                ExpandedMainStage(
                    headerTitle = stringResource(activeSpec.headerRes),
                    uiState = uiState,
                    bannerAudioState = bannerAudioState,
                    isMainStageOccluded = isMainStageOccluded,
                    unplayableTrackIds = unplayableTrackIds,
                    hiddenHomePlaylistKeys = hiddenHomePlaylistKeys,
                    userTasteProfile = userTasteProfile,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    hasActiveTrack = hasActiveTrack,
                    recentGridTiles = recentGridTiles,
                    userPlaylists = userPlaylists,
                    downloadedTracks = downloadedTracks,
                    downloadedTrackIds = downloadedTrackIds,
                    downloadProgress = downloadProgress,
                    pinnedItemKeys = pinnedItemKeys,
                    savedTracks = savedTracks,
                    savedIds = savedIds,
                    recentScrobbles = recentScrobbles,
                    totalScrobbles = totalScrobbles,
                    totalStreamedMs = totalStreamedMs,
                    scrobblerState = scrobblerState,
                    insightsSnapshot = insightsSnapshot,
                    glyphSettings = glyphSettings,
                    viewModel = viewModel,
                    onLaunchUri = safeLaunchExternalUri,
                    onPickLocalAudio = {
                        runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
                    },
                    onOpenSystemEqualizer = { showEqSheet = true },
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        } else {
            val mainBackdropRig = rememberGlassBackdropRig(blurRadius = 44.dp)
            val bgColor = MaterialTheme.colorScheme.background

            Box(modifier = Modifier.fillMaxSize()) {
                // Underlying stage recorded into dual sharp + quarter-res blurred GraphicsLayers (skipped when occluded!)
                CompositionLocalProvider(
                    LocalInsideBackdropRecording provides true,
                    LocalGlassBackdrop provides null,
                    LocalMarqueePaused provides isMainStageOccluded
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(bgColor)
                            .recordGlassBackdrop(mainBackdropRig, bgColor, occluded = isMainStageOccluded)
                    ) {
                        // Static faint dot-matrix architectural depth layer (never moves on scroll or tab swipe)
                        NothingStaticDotMatrixBackdrop()

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            val activeCollection = uiState.activeCollectionPage
                        if (activeCollection != null) {
                            CollectionDetailScreen(
                                page = activeCollection,
                                likedTracks = savedTracks,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                savedIds = savedIds,
                                downloadedTrackIds = downloadedTrackIds,
                                downloadProgress = downloadProgress,
                                unplayableTrackIds = unplayableTrackIds,
                                hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                                onBack = { viewModel.popCollectionPage() },
                                onPlayTrack = { track, list -> viewModel.playTrackFromContext(track, list) },
                                onToggleSave = { viewModel.toggleSaveTrack(it) },
                                onSwipeAddToQueue = { viewModel.addTrackToQueueEnd(it) },
                                onLongClickTrack = { track, pid -> viewModel.openTrackOptions(track, pid) },
                                onDownloadAll = {
                                    viewModel.downloadCollectionOffline(activeCollection.tracks, activeCollection.title)
                                },
                                onSaveCollectionToLibrary = { viewModel.saveCollectionToLibrary(it) },
                                onOpenRelatedPlaylist = { viewModel.openCarouselPlaylist(it) },
                                onOpenArtist = { artist -> viewModel.openArtistPage(artist) },
                                onRenameUserPlaylist = { pid, name, desc -> viewModel.renameUserPlaylist(pid, name, desc) },
                                onDeleteUserPlaylist = { pid -> viewModel.deleteUserPlaylist(pid) },
                                onSavePlaylistOrder = { pid, ids -> viewModel.saveUserPlaylistOrder(pid, ids) },
                                onRemoveCollectionFromHome = { page ->
                                    viewModel.removeOrDeleteActiveCollectionPage(page, deletePermanently = false)
                                },
                                onDeleteCollectionPermanently = { page ->
                                    viewModel.removeOrDeleteActiveCollectionPage(page, deletePermanently = true)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            NothingCleanHeader(
                                title = stringResource(activeSpec.headerRes),
                                isPlaying = isPlaying,
                                isSpotifyLinked = uiState.spotifyProfile.isConnected,
                                isYtmEnabled = glyphSettings.ytmEngineEnabled,
                                audioQualityTier = glyphSettings.audioQualityTier,
                                spectrum = bannerAudioState.glyphSpectrum,
                                glyphReactive = glyphSettings.glyphReactiveLeds,
                                avatarUrl = uiState.spotifyProfile.avatarUrl,
                                isScrobblerLinked = scrobblerState.lastFmConnected || scrobblerState.listenBrainzConnected,
                                onAccountClick = { viewModel.setAccountPageOpen(true) },
                                onStatusClick = { viewModel.setAccountPageOpen(true) }
                            )
                            AnimatedTabContent(
                                uiState = uiState,
                                currentTrackId = currentTrackId,
                                isPlaying = isPlaying,
                                unplayableTrackIds = unplayableTrackIds,
                                hiddenHomePlaylistKeys = hiddenHomePlaylistKeys,
                                userTasteProfile = userTasteProfile,
                                recentGridTiles = recentGridTiles,
                                userPlaylists = userPlaylists,
                                downloadedTracks = downloadedTracks,
                                downloadedTrackIds = downloadedTrackIds,
                                downloadProgress = downloadProgress,
                                pinnedItemKeys = pinnedItemKeys,
                                savedTracks = savedTracks,
                                savedIds = savedIds,
                                recentScrobbles = recentScrobbles,
                                totalScrobbles = totalScrobbles,
                                totalStreamedMs = totalStreamedMs,
                                scrobblerState = scrobblerState,
                                insightsSnapshot = insightsSnapshot,
                                glyphSettings = glyphSettings,
                                viewModel = viewModel,
                                onLaunchUri = safeLaunchExternalUri,
                                onPickLocalAudio = {
                                    runCatching { audioPickerLauncher.launch(arrayOf("audio/*")) }
                                },
                                onOpenSystemEqualizer = { showEqSheet = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        }
                    }
                }

                // Active Pure-White Frosted Glass Floating Overlay (Dock + Mini-Player)
                CompositionLocalProvider(
                    LocalGlassBackdrop provides mainBackdropRig.toState(
                        extraTick = uiState.activeTab.ordinal * 37 +
                            uiState.collectionStack.size * 19
                    ),
                    LocalMarqueePaused provides isMainStageOccluded
                ) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        FeedbackToast(uiState.feedbackMessage)

                        AnimatedVisibility(
                            visible = hasActiveTrack && uiState.activeTab != NothingTab.SWIPE,
                            enter = fadeIn(tween(220, easing = com.example.ui.theme.SoftEase)) + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 2 },
                            exit = fadeOut(tween(160, easing = com.example.ui.theme.SoftEase)) + slideOutVertically { it / 2 }
                        ) {
                            Column {
                                NothingMiniPlayerPill(
                                    audioState = bannerAudioState,
                                    progressFlow = viewModel.miniProgressFraction,
                                    glyphReactive = glyphSettings.glyphReactiveLeds,
                                    isSaved = bannerAudioState.currentTrack?.id in savedIds,
                                    previousTrack = previousQueueTrack,
                                    nextTrack = nextQueueTrack,
                                    onToggleSave = bannerAudioState.currentTrack?.let { tr -> { viewModel.toggleSaveTrack(tr) } },
                                    onExpand = { viewModel.setFullPlayerOpen(true) },
                                    onTogglePlay = { viewModel.togglePlayPause() },
                                    onSkipNext = { viewModel.skipNext() },
                                    onSkipPrevious = { viewModel.skipPrevious() }
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                        }

                        if (!uiState.isAccountPageOpen) {
                            FrostedGlassDock(
                                activeTab = uiState.activeTab,
                                onSelectTab = { viewModel.selectTab(it) }
                            )
                        }
                    }
                }
            }
        }

        // Dedicated Full-Screen Account & Settings Page (triggered from top-left Account button)
        AnimatedVisibility(
            visible = uiState.isAccountPageOpen,
            enter = fadeIn(tween(180, easing = com.example.ui.theme.SoftEase)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it / 10 }
            ),
            exit = fadeOut(tween(140, easing = com.example.ui.theme.SoftEase)) + slideOutVertically(
                animationSpec = tween(180, easing = com.example.ui.theme.SoftEase),
                targetOffsetY = { it / 12 }
            )
        ) {
            val accountBg = MaterialTheme.colorScheme.background
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accountBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("account_settings_overlay")
            ) {
                CompositionLocalProvider(
                    LocalInsideBackdropRecording provides true,
                    LocalGlassBackdrop provides null
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        NothingStaticDotMatrixBackdrop()
                        SourcesAndGlyphScreen(
                            uiState = uiState,
                            settings = glyphSettings,
                            scrobblerState = scrobblerState,
                            totalScrobbles = totalScrobbles,
                            totalStreamedMs = totalStreamedMs,
                            savedCount = savedTracks.size,
                            onSaveClientId = { viewModel.updateUserSpotifyClientId(it) },
                            onConnectSpotify = { clientId ->
                                viewModel.launchSpotifyOAuth(clientId, safeLaunchExternalUri)
                            },
                            onOpenSpotifyDashboard = {
                                safeLaunchExternalUri("https://developer.spotify.com/dashboard".toUri())
                            },
                            onSyncSpotify = { viewModel.syncSpotifyData() },
                            onPlaybackSourceChanged = { viewModel.syncSpotifyLikes(force = true) },
                            onToggleDownloadLiked = { viewModel.setDownloadLiked(it) },
                            onSelectDownloadQuality = { viewModel.setDownloadQualityTier(it) },
                            onDisconnectSpotify = { viewModel.disconnectSpotifyAccount() },
                            onConnectLastFm = { user, pass -> viewModel.connectLastFm(user, pass) },
                            onConnectListenBrainz = { user, token -> viewModel.connectListenBrainz(user, token) },
                            onSyncScrobblerNow = { viewModel.syncScrobblerNow(false) },
                            onDisconnectScrobbler = { viewModel.disconnectScrobbler() },
                            onOpenPlaylist = { sp ->
                                viewModel.setAccountPageOpen(false)
                                viewModel.openSpotifyPlaylist(sp)
                            },
                            onOpenArtist = { artist ->
                                viewModel.setAccountPageOpen(false)
                                viewModel.openArtistPage(artist)
                            },
                            onRemoteAction = { viewModel.triggerSpotifyRemoteAction(it) },
                            onSelectAudioQuality = { viewModel.setAudioQualityTier(it) },
                            onOpenSystemEqualizer = { showEqSheet = true },
                            onImportPlaylistUrl = { viewModel.importPlaylistFromUrl(it) },
                            onToggleYtmEngine = { viewModel.setYtmEngineEnabled(it) },
                            onUpdatePipedInstance = { viewModel.updatePipedInstance(it) },
                            onToggleOled = { viewModel.setOledDarkMode(it) },
                            onToggleGlyphReactive = { viewModel.setGlyphReactive(it) },
                            onToggleAutomix = { viewModel.setAutomixEnabled(it) },
                            onToggleHideUnplayable = { viewModel.setHideUnplayableSongs(it) },
                            onSelectDisplayRefreshPolicy = { viewModel.setDisplayRefreshPolicy(it) },
                            onSelectPlayerTheme = { viewModel.setPlayerTheme(it) },
                            onToggleKaraokeSing = { viewModel.setKaraokeSingEnabled(it) },
                            onToggleEndlessFlow = { viewModel.setEndlessFlowEnabled(it) },
                            onToggleSpatial = { viewModel.setSpatialEnabled(it) },
                            onToggleLoudness = { viewModel.setLoudnessEnabled(it) },
                            onToggleSwipeRightAddsToLiked = { viewModel.setSwipeRightAddsToLiked(it) },
                            onChangeAutomixCrossfade = { viewModel.setAutomixCrossfadeDuration(it) },
                            onToggleHaptics = { viewModel.setTactileHaptics(it) },
                            onReopenOnboarding = { viewModel.reopenOnboardingGuide() },
                            updateStatus = updateStatus,
                            onCheckForUpdate = checkForUpdate,
                            onBack = { viewModel.setAccountPageOpen(false) },
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        )
                    }
                }
            }
        }

        // Spotify mode only analyses a song's beat map while the deck is actually on screen.
        LaunchedEffect(uiState.isFullPlayerOpen) { viewModel.setPlayerDeckVisible(uiState.isFullPlayerOpen) }

        // Full-Screen Immersive Nchord Deck (collects 12Hz audioState strictly inside this scope!)
        AnimatedVisibility(
            visible = uiState.isFullPlayerOpen && hasActiveTrack,
            enter = fadeIn(tween(200, easing = com.example.ui.theme.SoftEase)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it }
            ),
            exit = if (playerDismissedBySwipe) {
                // Sheet already slid completely off-screen during swipe release — avoid duplicate slide-out bounce
                fadeOut(tween(40, easing = com.example.ui.theme.SoftEase))
            } else {
                fadeOut(tween(160, easing = com.example.ui.theme.SoftEase)) + slideOutVertically(
                    animationSpec = tween(220, easing = com.example.ui.theme.SoftEase),
                    targetOffsetY = { it }
                )
            }
        ) {
            val activeTrack = bannerAudioState.currentTrack
            FullScreenNothingPlayer(
                uiState = uiState,
                audioState = bannerAudioState,
                showAudioStatsHud = showAudioStatsHud,
                liveAudioStateFlow = viewModel.audioState,
                isSaved = activeTrack != null && activeTrack.id in savedIds,
                savedIds = savedIds,
                downloadedTrackIds = downloadedTrackIds,
                downloadProgress = downloadProgress,
                unplayableTrackIds = unplayableTrackIds,
                hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                glyphReactive = glyphSettings.glyphReactiveLeds,
                playerThemeMode = glyphSettings.playerTheme,
                karaokeSingEnabled = false,
                endlessFlowEnabled = glyphSettings.endlessFlowEnabled,
                onStartEndlessFlow = { viewModel.startEndlessFlowStation() },
                onCollapse = {
                    playerDismissedBySwipe = false
                    viewModel.setFullPlayerOpen(false)
                },
                onSwipeDismiss = {
                    playerDismissedBySwipe = true
                    viewModel.setFullPlayerOpen(false)
                },
                onTogglePlay = { viewModel.togglePlayPause() },
                onSkipPrev = { viewModel.skipPrevious() },
                onSkipNext = { viewModel.skipNext() },
                onSeekMs = { viewModel.seekToPosition(it) },
                onToggleShuffle = { viewModel.toggleShuffle() },
                onCycleRepeat = { viewModel.cycleRepeatMode() },
                onToggleSave = { viewModel.toggleSaveTrack(it) },
                onToggleDownloadTrack = { tr ->
                    if (tr.id in downloadedTrackIds) {
                        viewModel.removeOfflineDownload(tr)
                    } else {
                        viewModel.downloadTrackOffline(tr)
                    }
                },
                onClearQueue = { viewModel.clearPlaybackQueue() },
                onPlayQueueItem = { qTrack ->
                    viewModel.playTrackFromContext(qTrack, uiState.queue)
                },
                onOpenTrackOptions = { track ->
                    viewModel.openTrackOptions(track)
                },
                onOpenArtist = { artistName ->
                    viewModel.openArtistPage(
                        artistName = artistName,
                        artistIdHint = activeTrack?.artistId,
                        fallbackArtwork = activeTrack?.artworkUrl.orEmpty()
                    )
                },
                onChangePlaybackSpeed = { speed ->
                    viewModel.setPlaybackSpeed(speed)
                },
                onAdjustLyricsOffset = { deltaMs ->
                    viewModel.adjustLyricsOffset(deltaMs)
                },
                onResetLyricsOffset = {
                    viewModel.resetLyricsOffset()
                }
            )
        }
    }
}

@Composable
private fun ExpandedMainStage(
    headerTitle: String,
    uiState: NothingUiState,
    bannerAudioState: AudioEngineState,
    isMainStageOccluded: Boolean,
    unplayableTrackIds: Set<String>,
    hiddenHomePlaylistKeys: Set<String>,
    userTasteProfile: com.example.domain.UserTasteProfile,
    currentTrackId: String?,
    isPlaying: Boolean,
    hasActiveTrack: Boolean,
    recentGridTiles: List<RecentGridTile>,
    userPlaylists: List<UserPlaylist>,
    downloadedTracks: List<TrackItem>,
    downloadedTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    pinnedItemKeys: List<String>,
    savedTracks: List<TrackItem>,
    savedIds: Set<String>,
    recentScrobbles: List<TrackItem>,
    totalScrobbles: Int,
    totalStreamedMs: Long,
    scrobblerState: ScrobblerConfigAndState,
    insightsSnapshot: InsightsSnapshot,
    glyphSettings: GlyphSettings,
    viewModel: NothingChordViewModel,
    onLaunchUri: (Uri) -> Unit,
    onPickLocalAudio: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expandedBackdropRig = rememberGlassBackdropRig(blurRadius = 44.dp)
    val bgColor = MaterialTheme.colorScheme.background

    Box(modifier = modifier) {
        CompositionLocalProvider(
            LocalInsideBackdropRecording provides true,
            LocalGlassBackdrop provides null,
            LocalMarqueePaused provides isMainStageOccluded
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .recordGlassBackdrop(expandedBackdropRig, bgColor, occluded = isMainStageOccluded)
            ) {
                NothingStaticDotMatrixBackdrop()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                ) {
                    val activeCollection = uiState.activeCollectionPage
                if (activeCollection != null) {
                    CollectionDetailScreen(
                        page = activeCollection,
                        likedTracks = savedTracks,
                        currentTrackId = currentTrackId,
                        isPlaying = isPlaying,
                        savedIds = savedIds,
                        downloadedTrackIds = downloadedTrackIds,
                        downloadProgress = downloadProgress,
                        unplayableTrackIds = unplayableTrackIds,
                        hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                        onBack = { viewModel.popCollectionPage() },
                        onPlayTrack = { track, list -> viewModel.playTrackFromContext(track, list) },
                        onToggleSave = { viewModel.toggleSaveTrack(it) },
                        onSwipeAddToQueue = { viewModel.addTrackToQueueEnd(it) },
                        onLongClickTrack = { track, pid -> viewModel.openTrackOptions(track, pid) },
                        onDownloadAll = {
                            viewModel.downloadCollectionOffline(activeCollection.tracks, activeCollection.title)
                        },
                        onSaveCollectionToLibrary = { viewModel.saveCollectionToLibrary(it) },
                        onOpenRelatedPlaylist = { viewModel.openCarouselPlaylist(it) },
                        onOpenArtist = { artist -> viewModel.openArtistPage(artist) },
                        onRenameUserPlaylist = { pid, name, desc -> viewModel.renameUserPlaylist(pid, name, desc) },
                        onDeleteUserPlaylist = { pid -> viewModel.deleteUserPlaylist(pid) },
                        onSavePlaylistOrder = { pid, ids -> viewModel.saveUserPlaylistOrder(pid, ids) },
                        onRemoveCollectionFromHome = { page ->
                            viewModel.removeOrDeleteActiveCollectionPage(page, deletePermanently = false)
                        },
                        onDeleteCollectionPermanently = { page ->
                            viewModel.removeOrDeleteActiveCollectionPage(page, deletePermanently = true)
                        },
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .align(Alignment.CenterHorizontally)
                            .fillMaxSize()
                    )
                } else {
                    NothingCleanHeader(
                        title = headerTitle,
                        isPlaying = isPlaying,
                        isSpotifyLinked = uiState.spotifyProfile.isConnected,
                        isYtmEnabled = glyphSettings.ytmEngineEnabled,
                        audioQualityTier = glyphSettings.audioQualityTier,
                        spectrum = bannerAudioState.glyphSpectrum,
                        glyphReactive = glyphSettings.glyphReactiveLeds,
                        avatarUrl = uiState.spotifyProfile.avatarUrl,
                        isScrobblerLinked = scrobblerState.lastFmConnected || scrobblerState.listenBrainzConnected,
                        onAccountClick = { viewModel.setAccountPageOpen(true) },
                        onStatusClick = { viewModel.setAccountPageOpen(true) }
                    )
                    AnimatedTabContent(
                        uiState = uiState,
                        currentTrackId = currentTrackId,
                        isPlaying = isPlaying,
                        unplayableTrackIds = unplayableTrackIds,
                        hiddenHomePlaylistKeys = hiddenHomePlaylistKeys,
                        userTasteProfile = userTasteProfile,
                        recentGridTiles = recentGridTiles,
                        userPlaylists = userPlaylists,
                        downloadedTracks = downloadedTracks,
                        downloadedTrackIds = downloadedTrackIds,
                        downloadProgress = downloadProgress,
                        pinnedItemKeys = pinnedItemKeys,
                        savedTracks = savedTracks,
                        savedIds = savedIds,
                        recentScrobbles = recentScrobbles,
                        totalScrobbles = totalScrobbles,
                        totalStreamedMs = totalStreamedMs,
                        scrobblerState = scrobblerState,
                        insightsSnapshot = insightsSnapshot,
                        glyphSettings = glyphSettings,
                        viewModel = viewModel,
                        onLaunchUri = onLaunchUri,
                        onPickLocalAudio = onPickLocalAudio,
                        onOpenSystemEqualizer = onOpenSystemEqualizer,
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .align(Alignment.CenterHorizontally)
                    )
                }
                }
            }
        }

        CompositionLocalProvider(
            LocalGlassBackdrop provides expandedBackdropRig.toState(
                extraTick = uiState.activeTab.ordinal * 37 +
                    uiState.collectionStack.size * 19
            ),
            LocalMarqueePaused provides isMainStageOccluded
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .widthIn(max = 560.dp)
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FeedbackToast(uiState.feedbackMessage)

                AnimatedVisibility(
                    visible = hasActiveTrack && uiState.activeTab != NothingTab.SWIPE,
                    enter = fadeIn(tween(220, easing = com.example.ui.theme.SoftEase)) + slideInVertically(spring(stiffness = Spring.StiffnessMediumLow)) { it / 2 },
                    exit = fadeOut(tween(160, easing = com.example.ui.theme.SoftEase)) + slideOutVertically { it / 2 }
                ) {
                    val expPrevTrack = uiState.previousTrack
                    val expNextTrack = if (uiState.currentQueueIndex >= 0) {
                        uiState.queue.getOrNull(uiState.currentQueueIndex + 1)
                    } else null
                    NothingMiniPlayerPill(
                        audioState = bannerAudioState,
                        progressFlow = viewModel.miniProgressFraction,
                        glyphReactive = glyphSettings.glyphReactiveLeds,
                        isSaved = bannerAudioState.currentTrack?.id in savedIds,
                        previousTrack = expPrevTrack,
                        nextTrack = expNextTrack,
                        onToggleSave = bannerAudioState.currentTrack?.let { tr -> { viewModel.toggleSaveTrack(tr) } },
                        onExpand = { viewModel.setFullPlayerOpen(true) },
                        onTogglePlay = { viewModel.togglePlayPause() },
                        onSkipNext = { viewModel.skipNext() },
                        onSkipPrevious = { viewModel.skipPrevious() }
                    )
                }
            }
        }
    }
}

/** Keeps the last message while leaving, so the pill never shrinks empty on its way out. */
@Composable
private fun FeedbackToast(message: String?) {
    var last by remember { mutableStateOf("") }
    if (message != null) last = message
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow)) { it } +
            fadeIn(tween(380)) + scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow), initialScale = 0.85f),
        exit = slideOutVertically(tween(460, easing = FastOutSlowInEasing)) { it / 2 } +
            fadeOut(tween(420)) + scaleOut(tween(460), targetScale = 0.92f)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = last,
                transitionSpec = { fadeIn(tween(300, delayMillis = 90)) togetherWith fadeOut(tween(160)) },
                label = "toast_text"
            ) { NothingFeedbackPill(message = it) }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Pure-White Native Translucent Heavy-Blur Floating Dock:
 * - Uses [FrostedGlassCapsule] (heavy 44dp Clamp-blurred backdrop + pure white translucency + subtle micrograin).
 * - Active tab glides inside a crisp pure-white circular pill with high-contrast dark icon.
 */
@Composable
private fun FrostedGlassDock(
    activeTab: NothingTab,
    onSelectTab: (NothingTab) -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val activeIndex = DOCK_ITEMS.indexOfFirst { it.tab == activeTab }.coerceAtLeast(0)
    val itemSize = 48.dp
    val itemSpacing = 4.dp

    // Only the puck moves: it slides on a spring and shrinks while in flight.
    val position = remember { Animatable(activeIndex.toFloat()) }
    val squeeze = remember { Animatable(0f) }
    LaunchedEffect(activeIndex) {
        if (position.value != activeIndex.toFloat()) {
            // The new page composes on the first frames; starting after them avoids a visible jump.
            withFrameNanos { }
            withFrameNanos { }
            launch {
                squeeze.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
                squeeze.animateTo(0f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
            }
            position.animateTo(activeIndex.toFloat(), spring(dampingRatio = 0.82f, stiffness = 340f))
        }
        squeeze.animateTo(0f)
    }

    val activePillColor = if (isDark) Color.White else Color(0xFF0A0A0C)
    val activeIconColor = if (isDark) Color(0xFF09090B) else Color.White

    FrostedGlassCapsule(
        shape = CircleShape,
        modifier = Modifier.testTag("nothing_floating_dock")
    ) {
        Box(modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        translationX = position.value * (itemSize + itemSpacing).toPx()
                        scaleX = 1f - 0.28f * squeeze.value
                        scaleY = scaleX
                    }
                    .size(itemSize)
                    .clip(CircleShape)
                    .background(activePillColor)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DOCK_ITEMS.forEachIndexed { index, spec ->
                    val selected = activeTab == spec.tab
                    val idleTint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.80f)
                    val painter = rememberVectorPainter(if (selected) spec.activeIcon else spec.inactiveIcon)

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(itemSize)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectTab(spec.tab) }
                            )
                            .testTag(spec.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        // Tint is read at draw time, so the puck's travel never recomposes the dock.
                        Spacer(
                            Modifier
                                .size(spec.iconSize)
                                .semantics { contentDescription = spec.contentDesc }
                                .drawBehind {
                                    val under = (1f - kotlin.math.abs(position.value - index)).coerceIn(0f, 1f)
                                    val tint = androidx.compose.ui.graphics.lerp(idleTint, activeIconColor, under)
                                    with(painter) { draw(size, colorFilter = ColorFilter.tint(tint)) }
                                }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedTabContent(
    uiState: NothingUiState,
    currentTrackId: String?,
    isPlaying: Boolean,
    unplayableTrackIds: Set<String>,
    hiddenHomePlaylistKeys: Set<String>,
    userTasteProfile: com.example.domain.UserTasteProfile,
    recentGridTiles: List<RecentGridTile>,
    userPlaylists: List<UserPlaylist>,
    downloadedTracks: List<TrackItem>,
    downloadedTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    pinnedItemKeys: List<String>,
    savedTracks: List<TrackItem>,
    savedIds: Set<String>,
    recentScrobbles: List<TrackItem>,
    totalScrobbles: Int,
    totalStreamedMs: Long,
    scrobblerState: ScrobblerConfigAndState,
    insightsSnapshot: InsightsSnapshot,
    glyphSettings: GlyphSettings,
    viewModel: NothingChordViewModel,
    onLaunchUri: (Uri) -> Unit,
    onPickLocalAudio: () -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = uiState.activeTab,
        transitionSpec = {
            (fadeIn(tween(200, easing = com.example.ui.theme.SoftEase)) + slideInVertically(tween(220, easing = com.example.ui.theme.SoftEase)) { it / 32 }) togetherWith
                fadeOut(tween(140, easing = com.example.ui.theme.SoftEase))
        },
        label = "tab_page_transition",
        modifier = modifier
    ) { tab ->
        val overrides = viewModel.playlistOverrides.collectAsStateWithLifecycle().value
        val playlistActions = remember(viewModel) {
            PlaylistActions(viewModel::playPlaylist, viewModel::downloadPlaylist, viewModel::editPlaylistDetails)
        }
        when (tab) {
            NothingTab.HOME -> DiscoverScreen(
                uiState = remember(uiState, overrides) { uiState.withPlaylistNames(overrides) },
                playlistActions = playlistActions,
                recentGridTiles = remember(recentGridTiles, overrides) {
                    recentGridTiles.map { tile ->
                        overrides[tile.toRef().key]?.let { tile.copy(title = it.first) } ?: tile
                    }
                },
                downloadedTrackIds = downloadedTrackIds,
                downloadProgress = downloadProgress,
                offlineTracks = downloadedTracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                savedIds = savedIds,
                unplayableTrackIds = unplayableTrackIds,
                hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                hiddenPlaylistKeys = hiddenHomePlaylistKeys,
                tasteProfile = userTasteProfile,
                onSelectHomeFilter = { viewModel.setHomeFeedFilter(it) },
                onSelectMood = { viewModel.selectMoodChannel(it) },
                onOpenRecentTile = { viewModel.openRecentGridTile(it) },
                onOpenCarouselPlaylist = { viewModel.openCarouselPlaylist(it) },
                onPlayCarouselPlaylist = { pl, shuffle ->
                    viewModel.playCarouselPlaylistImmediately(pl, shuffle)
                },
                onRemoveRecentTileFromHome = { viewModel.removeRecentTileFromHome(it) },
                onDeleteRecentTilePlaylist = { viewModel.deleteRecentTilePlaylist(it) },
                onRemoveCarouselPlaylistFromHome = { viewModel.removeCarouselPlaylistFromHome(it) },
                crates = viewModel.crates.collectAsState().value,
                onFillCrate = { viewModel.fillCrate(it) },
                onDeleteCarouselPlaylist = { viewModel.deleteCarouselPlaylistCompletely(it) },
                onOpenAlbumForTrack = { viewModel.openAlbumForTrack(it) },
                // Home rows send one song (radio); Offline sends its list (in order).
                onPlayTrack = { track, list ->
                    if (list.size == 1) viewModel.playRadio(track) else viewModel.playTrackFromContext(track, list)
                },
                onToggleSave = { viewModel.toggleSaveTrack(it) },
                onSwipeAddToQueue = { viewModel.addTrackToQueueEnd(it) },
                onLongClickTrack = { viewModel.openTrackOptions(it) },
                onRetryLoad = { viewModel.loadInitialDiscoverFeeds() },
                onRefreshNeedleDrops = viewModel::refreshNeedleDrops,
                modifier = Modifier.fillMaxSize()
            )

            NothingTab.SEARCH -> SearchScreen(
                uiState = uiState,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                savedIds = savedIds,
                downloadedTrackIds = downloadedTrackIds,
                downloadProgress = downloadProgress,
                unplayableTrackIds = unplayableTrackIds,
                hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                tasteProfile = userTasteProfile,
                onSmartFind = { q, n -> viewModel.smartFind(q, n) },
                onSaveCrate = { name, tracks -> viewModel.saveCrate(name, tracks) },
                onQueryChange = { viewModel.onSearchQueryChanged(it) },
                onToggleSource = { viewModel.toggleSearchSource(it) },
                onSelectFilter = { viewModel.setSearchFilter(it) },
                onOpenPlaylist = { viewModel.openCarouselPlaylist(it) },
                onImportPlaylistUrl = { viewModel.importPlaylistFromUrl(it) },
                onOpenArtist = { viewModel.openArtistPage(it) },
                onPlayTrack = { track, _ -> viewModel.playRadio(track) },
                onToggleSave = { viewModel.toggleSaveTrack(it) },
                onSwipeAddToQueue = { viewModel.addTrackToQueueEnd(it) },
                onLongClickTrack = { viewModel.openTrackOptions(it) },
                modifier = Modifier.fillMaxSize()
            )

            NothingTab.LIBRARY -> LibraryScreen(
                playlistActions = playlistActions,
                libraryOrder = viewModel.libraryOrder.collectAsStateWithLifecycle().value,
                libraryHidden = viewModel.libraryHidden.collectAsStateWithLifecycle().value,
                playlistOverrides = overrides,
                onMoveItem = viewModel::moveLibraryItem,
                onHideItem = viewModel::hideFromLibrary,
                onRestoreHidden = viewModel::restoreHiddenLibraryItems,
                userPlaylists = userPlaylists,
                spotifyPlaylists = uiState.spotifyPlaylists,
                downloadedTracks = downloadedTracks,
                downloadedTrackIds = downloadedTrackIds,
                downloadProgress = downloadProgress,
                pinnedItemKeys = pinnedItemKeys,
                savedTracks = savedTracks,
                recentScrobbles = recentScrobbles,
                localImportedTracks = uiState.localImportedTracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                savedIds = savedIds,
                unplayableTrackIds = unplayableTrackIds,
                hideUnplayableSongs = glyphSettings.hideUnplayableSongs,
                onTogglePinItem = { key, label -> viewModel.togglePinLibraryItem(key, label) },
                onDeleteUserPlaylist = { viewModel.deleteUserPlaylist(it.id) },
                onOpenUserPlaylist = { viewModel.openUserPlaylist(it) },
                onOpenSpotifyPlaylist = { viewModel.openSpotifyPlaylist(it) },
                onCreatePlaylist = { name, desc -> viewModel.createNewUserPlaylist(name, desc) },
                onImportPlaylistUrl = { viewModel.importPlaylistFromUrl(it) },
                onImportLocalAudio = onPickLocalAudio,
                onPlayTrack = { track, list -> viewModel.playTrackFromContext(track, list) },
                onToggleSave = { viewModel.toggleSaveTrack(it) },
                onSwipeAddToQueue = { viewModel.addTrackToQueueEnd(it) },
                onLongClickTrack = { viewModel.openTrackOptions(it) },
                modifier = Modifier.fillMaxSize()
            )

            NothingTab.SWIPE -> com.example.ui.screens.SwipeScreen(
                deck = viewModel.deck.collectAsStateWithLifecycle().value,
                onEnter = viewModel::enterSwipe,
                onLoad = viewModel::loadDeck,
                onShow = viewModel::showCards,
                onSwipe = { card, liked -> viewModel.swipe(card, liked) },
                onQueue = viewModel::queueSwipe,
                onToggle = viewModel::togglePreview,
                playback = viewModel::previewState,
                onPause = viewModel::pausePreview,
                onUndo = viewModel::undoSwipe,
                onShuffle = viewModel::shuffleDeck,
                onLeave = viewModel::leaveSwipe,
                stats = viewModel::tasteStats,
                match = viewModel::matchScore,
                profile = viewModel.userTasteProfile.collectAsStateWithLifecycle().value,
                taste = viewModel.taste.collectAsStateWithLifecycle().value,
                modifier = Modifier.fillMaxSize()
            )

            // Studio Tab: Minimal Nothing OS Acoustic Atelier & Telemetry (No Playback Speed Controls)
            NothingTab.SOURCES -> com.example.ui.screens.StudioScreen(
                loadSpotify = viewModel::spotifyLive,
                history = viewModel.studioHistory.collectAsStateWithLifecycle().value,
                snapshot = insightsSnapshot,
                scrobblerState = scrobblerState,
                spotifyProfile = uiState.spotifyProfile,
                isPlaying = isPlaying,
                onOpenEqualizer = onOpenSystemEqualizer,
                onPlayTopTrack = { crown ->
                    viewModel.playTrackFromContext(crown, listOf(crown))
                },
                onOpenArtist = { viewModel.openArtistPage(it) },
                onConnectLastFm = { user, pass -> viewModel.connectLastFm(user, pass) },
                onConnectListenBrainz = { user, token -> viewModel.connectListenBrainz(user, token) },
                onSyncScrobblerNow = { viewModel.syncScrobblerNow(false) },
                onDisconnectScrobbler = { viewModel.disconnectScrobbler() },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/** Accent of the playing artwork; unspecified means plain grey dots. */
private var dotAccent by androidx.compose.runtime.mutableStateOf(Color.Unspecified)

/**
 * Static faint dot-matrix architectural backdrop sitting directly above the theme surface.
 * Rendered via a cached tiled GPU [ShaderBrush] (single GPU quad draw call instead of ~1,000 circles).
 */
@Composable
fun NothingStaticDotMatrixBackdrop(modifier: Modifier = Modifier) {
    val onBg = MaterialTheme.colorScheme.onBackground
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val grey = onBg.copy(alpha = if (isDark) 0.088f else 0.072f)
    val tint by androidx.compose.animation.animateColorAsState(
        if (com.example.ui.screens.SmartSearch.visible) Color(0xFFE10600).copy(alpha = 0.42f)
        else if (dotAccent.isSpecified) dotAccent.copy(alpha = if (isDark) 0.17f else 0.14f) else grey,
        androidx.compose.animation.core.tween(900), label = "dot_tint"
    )
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val tileSizePx = 18.dp.toPx().roundToInt().coerceAtLeast(10)
                val radiusPx = 1.05.dp.toPx()
                val bitmap = ImageBitmap(tileSizePx, tileSizePx)
                val tileCanvas = ComposeCanvas(bitmap)
                val paint = Paint().apply {
                    isAntiAlias = true
                    color = Color.White
                }
                val center = Offset(tileSizePx * 0.5f, tileSizePx * 0.5f)
                tileCanvas.drawCircle(center, radiusPx, paint)
                val tiledBrush = ShaderBrush(
                    ImageShader(
                        image = bitmap,
                        tileModeX = TileMode.Repeated,
                        tileModeY = TileMode.Repeated
                    )
                )
                onDrawBehind {
                    drawRect(brush = tiledBrush, colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(tint))
                }
            }
    )
}

/** Local names for playlists NChord doesn't own, applied to every Home shelf. */
private fun NothingUiState.withPlaylistNames(overrides: Map<String, Pair<String, String>>): NothingUiState {
    if (overrides.isEmpty()) return this
    fun List<SuggestedPlaylist>.named() = map { pl ->
        overrides[pl.toRef().key]?.let { pl.copy(title = it.first) } ?: pl
    }
    return copy(
        suggestedPlaylists = suggestedPlaylists.named(),
        spotifyCratePlaylists = spotifyCratePlaylists.named(),
        ytmSessionPlaylists = ytmSessionPlaylists.named(),
        vinylPressingPlaylists = vinylPressingPlaylists.named()
    )
}
