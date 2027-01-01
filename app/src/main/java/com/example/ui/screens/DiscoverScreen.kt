package com.example.ui.screens

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import androidx.compose.runtime.key
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.HomeFeedFilter
import com.example.data.model.RecentGridTile
import com.example.data.model.RecentTileKind
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import com.example.domain.TasteAndSearchRankingEngine
import com.example.domain.UserTasteProfile
import com.example.ui.DEFAULT_MOOD_CHANNELS
import com.example.ui.MoodChannel
import com.example.ui.NothingUiState
import com.example.ui.components.NothingPlaylistMosaicCover
import com.example.ui.components.NothingSlowMarqueeText
import com.example.ui.components.NothingTrackRow
import com.example.ui.theme.MonoFontFamily

@Composable
fun DiscoverScreen(
    uiState: NothingUiState,
    recentGridTiles: List<RecentGridTile>,
    downloadedTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    offlineTracks: List<TrackItem>,
    currentTrackId: String?,
    isPlaying: Boolean,
    savedIds: Set<String>,
    unplayableTrackIds: Set<String> = emptySet(),
    hideUnplayableSongs: Boolean = false,
    hiddenPlaylistKeys: Set<String> = emptySet(),
    tasteProfile: UserTasteProfile = UserTasteProfile(),
    onSelectHomeFilter: (HomeFeedFilter) -> Unit,
    onSelectMood: (MoodChannel) -> Unit,
    onOpenRecentTile: (RecentGridTile) -> Unit,
    onOpenCarouselPlaylist: (SuggestedPlaylist) -> Unit,
    onPlayCarouselPlaylist: (SuggestedPlaylist, Boolean) -> Unit,
    onRemoveRecentTileFromHome: (RecentGridTile) -> Unit = {},
    onDeleteRecentTilePlaylist: (RecentGridTile) -> Unit = {},
    onRemoveCarouselPlaylistFromHome: (SuggestedPlaylist) -> Unit = {},
    onDeleteCarouselPlaylist: (SuggestedPlaylist) -> Unit = {},
    crates: Map<String, SuggestedPlaylist> = emptyMap(),
    onFillCrate: (SuggestedPlaylist) -> Unit = {},
    onOpenAlbumForTrack: (TrackItem) -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onToggleSave: (TrackItem) -> Unit,
    onSwipeAddToQueue: (TrackItem) -> Unit,
    onLongClickTrack: (TrackItem) -> Unit,
    onRetryLoad: () -> Unit,
    onRefreshNeedleDrops: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeFilter = HomeFeedFilter.ALL
    var managedRecentTile by remember { mutableStateOf<RecentGridTile?>(null) }
    var managedCarouselPlaylist by remember { mutableStateOf<SuggestedPlaylist?>(null) }

    val visibleRecentTiles = remember(recentGridTiles, hiddenPlaylistKeys) {
        if (hiddenPlaylistKeys.isEmpty()) {
            recentGridTiles
        } else {
            recentGridTiles.filterNot { tile -> isRecentTileHidden(tile, hiddenPlaylistKeys) }
        }
    }

    val nchordMixes = remember(
        uiState.suggestedPlaylists,
        uiState.featuredTracks,
        uiState.activeMoodLabel,
        uiState.selectedMoodId,
        hiddenPlaylistKeys
    ) {
        val raw = if (uiState.suggestedPlaylists.isNotEmpty()) {
            uiState.suggestedPlaylists
        } else if (uiState.featuredTracks.isNotEmpty()) {
            uiState.featuredTracks.chunked(4).mapIndexed { index, chunk ->
                val first = chunk.first()
                SuggestedPlaylist(
                    id = "fallback_mix_${uiState.selectedMoodId}_$index",
                    title = if (index == 0) "${uiState.activeMoodLabel} Mix" else "Night Rotation ${index + 1}",
                    subtitle = chunk.map { it.artist.substringBefore(",").trim() }.distinct().joinToString(", "),
                    badge = "NCHORD",
                    artworkUrl = first.artworkUrl,
                    trackCount = chunk.size,
                    preloadedTracks = chunk,
                    accentHex = if (index % 2 == 0) 0xFFD71921 else 0xFF1ED760
                )
            }
        } else {
            emptyList()
        }
        raw.filterNot { isSuggestedPlaylistHidden(it, hiddenPlaylistKeys) }
    }

    val visibleSpotifyCrates = remember(uiState.spotifyCratePlaylists, hiddenPlaylistKeys) {
        uiState.spotifyCratePlaylists.filterNot { isSuggestedPlaylistHidden(it, hiddenPlaylistKeys) }
    }
    val visibleYtmSessions = remember(uiState.ytmSessionPlaylists, hiddenPlaylistKeys) {
        uiState.ytmSessionPlaylists.filterNot { isSuggestedPlaylistHidden(it, hiddenPlaylistKeys) }
    }
    val visibleVinylPressings = remember(uiState.vinylPressingPlaylists, hiddenPlaylistKeys) {
        uiState.vinylPressingPlaylists.filterNot { isSuggestedPlaylistHidden(it, hiddenPlaylistKeys) }
    }

    managedRecentTile?.let { targetTile ->
        val canDelete = targetTile.kind == RecentTileKind.USER_PLAYLIST ||
            targetTile.kind == RecentTileKind.SPOTIFY_PLAYLIST ||
            targetTile.kind == RecentTileKind.CURATED_PLAYLIST
        HomePlaylistManageSheet(
            title = targetTile.title,
            subtitle = when (targetTile.kind) {
                RecentTileKind.USER_PLAYLIST -> "Personal Playlist • Library & Home"
                RecentTileKind.SPOTIFY_PLAYLIST -> "Spotify Crate • Home Shelf"
                RecentTileKind.CURATED_PLAYLIST -> "Curated Mix • Home Shelf"
                else -> "Pinned Shortcut • Home Grid"
            },
            badge = targetTile.kind.name.replace('_', ' '),
            canShuffle = false,
            canDeletePermanently = canDelete,
            onDismiss = { managedRecentTile = null },
            onPlayNow = {
                managedRecentTile = null
                onOpenRecentTile(targetTile)
            },
            onShufflePlay = {},
            onRemoveFromHome = {
                managedRecentTile = null
                onRemoveRecentTileFromHome(targetTile)
            },
            onDeletePlaylist = {
                managedRecentTile = null
                onDeleteRecentTilePlaylist(targetTile)
            }
        )
    }

    managedCarouselPlaylist?.let { targetPl ->
        HomePlaylistManageSheet(
            title = targetPl.title,
            subtitle = targetPl.subtitle.ifBlank { "${targetPl.trackCount} tracks" },
            badge = targetPl.badge.ifBlank { "PLAYLIST" },
            canShuffle = true,
            canDeletePermanently = true,
            onDismiss = { managedCarouselPlaylist = null },
            onPlayNow = {
                managedCarouselPlaylist = null
                onPlayCarouselPlaylist(targetPl, false)
            },
            onShufflePlay = {
                managedCarouselPlaylist = null
                onPlayCarouselPlaylist(targetPl, true)
            },
            onRemoveFromHome = {
                managedCarouselPlaylist = null
                onRemoveCarouselPlaylistFromHome(targetPl)
            },
            onDeletePlaylist = {
                managedCarouselPlaylist = null
                onDeleteCarouselPlaylist(targetPl)
            }
        )
    }

    val pickedSpotlightTrack = remember(
        uiState.featuredTracks,
        uiState.moodTracks,
        offlineTracks,
        activeFilter,
        unplayableTrackIds,
        downloadedTrackIds,
        hideUnplayableSongs,
        tasteProfile
    ) {
        when (activeFilter) {
            HomeFeedFilter.OFFLINE -> offlineTracks.firstOrNull()
            else -> {
                val combined = uiState.featuredTracks + uiState.moodTracks
                val ranked = TasteAndSearchRankingEngine.rankDiscoveryTracks(
                    tracks = combined,
                    profile = tasteProfile,
                    unplayableIds = unplayableTrackIds
                )
                val playableFirst = ranked.firstOrNull { tr ->
                    (tr.isPlayable && tr.id !in unplayableTrackIds) ||
                        tr.id in downloadedTrackIds ||
                        tr.isDownloaded
                }
                playableFirst ?: if (hideUnplayableSongs) null else ranked.firstOrNull()
            }
        }
    }

    val pickedTracks = remember(pickedSpotlightTrack, uiState.featuredTracks, uiState.moodTracks, unplayableTrackIds) {
        val first = pickedSpotlightTrack ?: return@remember emptyList<TrackItem>()
        val rest = TasteAndSearchRankingEngine.rankDiscoveryTracks(
            tracks = uiState.featuredTracks + uiState.moodTracks,
            profile = tasteProfile,
            unplayableIds = unplayableTrackIds
        ).filter { it.isPlayable && it.id !in unplayableTrackIds }
        (listOf(first) + rest).distinctBy { it.id }.take(6)
    }

    val shelves = remember(tasteProfile.topAffinityArtists, hiddenPlaylistKeys) {
        val clock = java.util.Calendar.getInstance()
        com.example.domain.HomeShelves.build(
            clock.get(java.util.Calendar.HOUR_OF_DAY),
            clock.get(java.util.Calendar.DAY_OF_WEEK),
            clock.get(java.util.Calendar.MONTH),
            tasteProfile.topAffinityArtists
        ).map { shelf -> shelf.copy(playlists = shelf.playlists.filterNot { isSuggestedPlaylistHidden(it, hiddenPlaylistKeys) }) }
            .filter { it.playlists.isNotEmpty() }
    }

    val visibleMoodTracks = remember(
        uiState.moodTracks,
        unplayableTrackIds,
        downloadedTrackIds,
        hideUnplayableSongs
    ) {
        if (!hideUnplayableSongs) {
            uiState.moodTracks
        } else {
            uiState.moodTracks.filter { track ->
                (track.isPlayable && track.id !in unplayableTrackIds) ||
                    track.id in downloadedTrackIds ||
                    track.isDownloaded
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("discover_screen_list"),
        contentPadding = PaddingValues(bottom = 196.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {

        // 1. Genre pills
        item(key = "home_collector_filter_bar", contentType = "home_filter_bar") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Subtle Genre / Crate Selector Row
                if (activeFilter != HomeFeedFilter.OFFLINE) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = DEFAULT_MOOD_CHANNELS,
                            key = { it.id },
                            contentType = { "mood_chip" }
                        ) { channel ->
                            val selected = channel.id == uiState.selectedMoodId
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = 0.75.dp,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f)
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { onSelectMood(channel) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("mood_chip_${channel.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = channel.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                if (uiState.isMoodRefreshing) {
                    LinearProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(1.5.dp)
                    )
                }
            }
        }

        // 2. Top 2-Column × (2–4 Row) Recently Played Playlists Grid (replaces big container)
        if (visibleRecentTiles.isNotEmpty()) {
            item(key = "home_recent_playlists_grid", contentType = "recent_grid") {
                RecentPlaylistsCompactGrid(
                    tiles = visibleRecentTiles,
                    onClickTile = onOpenRecentTile,
                    onLongPressTile = { tile ->
                        if (tile.kind != RecentTileKind.LIKED_SONGS) {
                            managedRecentTile = tile
                        }
                    },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }

        // 3. Offline Filter Dedicated View
        if (activeFilter == HomeFeedFilter.OFFLINE) {
            item(key = "offline_vault_header", contentType = "section_header") {
                SectionShelfHeader(
                    title = "Offline Vinyl Vault"
                )
            }
            if (offlineTracks.isEmpty()) {
                item(key = "offline_empty_state", contentType = "empty_state") {
                    Text(
                        text = stringResource(R.string.lib_empty_downloads),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 16.dp)
                    )
                }
            } else {
                items(
                    items = offlineTracks,
                    key = { "home_dl_${it.id}" },
                    contentType = { "track_row" }
                ) { track ->
                    NothingTrackRow(
                        track = track,
                        isCurrentTrack = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isSaved = track.id in savedIds,
                        isDownloaded = true,
                        downloadProgress = downloadProgress[track.id],
                        onPlayClick = { onPlayTrack(track, offlineTracks) },
                        onToggleSave = { onToggleSave(track) },
                        onSwipeAddToQueue = { onSwipeAddToQueue(track) },
                        onLongClick = { onLongClickTrack(track) },
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
            return@LazyColumn
        }

        // 4. "Picked for you": one card at a time
        if (pickedTracks.isNotEmpty()) {
            item(key = "picked_for_you_spotlight", contentType = "picked_spotlight") {
                PickedForYouDeck(pickedTracks) { track ->
                    PickedForYouVinylCard(
                        track = track,
                        isSaved = track.id in savedIds,
                        onOpenRelease = { onOpenAlbumForTrack(track) },
                        onPlayNow = { onPlayTrack(track, (listOf(track) + uiState.featuredTracks).distinctBy { it.id }) },
                        onToggleSave = { onToggleSave(track) },
                        onMoreOptions = { onLongClickTrack(track) }
                    )
                }
            }
        }

        // 5. Loading / Error States
        if (uiState.isDiscoverLoading && nchordMixes.isEmpty() && uiState.moodTracks.isEmpty()) {
            item(key = "discover_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onBackground,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else if (uiState.discoverError != null && uiState.moodTracks.isEmpty()) {
            item(key = "discover_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = uiState.discoverError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onRetryLoad,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier.testTag("discover_retry_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Retry", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        // 6. Square-Tile Playlist Carousels (Nchord Engine, Spotify Crates, YouTube Music Sessions, Vinyl Pressings)
        val showNchord = activeFilter == HomeFeedFilter.ALL || activeFilter == HomeFeedFilter.PLAYLISTS
        val showSpotify = activeFilter == HomeFeedFilter.ALL ||
            activeFilter == HomeFeedFilter.PLAYLISTS ||
            activeFilter == HomeFeedFilter.SPOTIFY
        val showYoutube = activeFilter == HomeFeedFilter.ALL ||
            activeFilter == HomeFeedFilter.PLAYLISTS ||
            activeFilter == HomeFeedFilter.YOUTUBE

        // Right now and this part of the week lead the shelves.
        items(shelves.take(2), key = { "shelf_" + it.title }, contentType = { "playlist_carousel" }) { shelf ->
            SquarePlaylistCarouselSection(
                title = shelf.title, tag = shelf.title, playlists = shelf.playlists,
                    crates = crates, onFillCrate = onFillCrate,
                onOpenPlaylist = onOpenCarouselPlaylist,
                onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
            )
        }

        if (showNchord && nchordMixes.isNotEmpty()) {
            item(key = "carousel_nchord_soundtrack", contentType = "playlist_carousel") {
                SquarePlaylistCarouselSection(
                    title = stringResource(R.string.section_soundtrack),
                    tag = "NCHORD ENGINE",
                    playlists = nchordMixes,
                    crates = crates, onFillCrate = onFillCrate,
                    onOpenPlaylist = onOpenCarouselPlaylist,
                    onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
                )
            }
        }

        if (showSpotify && visibleSpotifyCrates.isNotEmpty()) {
            item(key = "carousel_spotify_crates", contentType = "playlist_carousel") {
                SquarePlaylistCarouselSection(
                    title = stringResource(R.string.section_spotify_crates),
                    tag = if (uiState.spotifyProfile.isConnected) "SPOTIFY SYNCED" else "SPOTIFY CURATED",
                    playlists = visibleSpotifyCrates,
                    onOpenPlaylist = onOpenCarouselPlaylist,
                    onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
                )
            }
        }

        if (showYoutube && visibleYtmSessions.isNotEmpty()) {
            item(key = "carousel_ytm_sessions", contentType = "playlist_carousel") {
                SquarePlaylistCarouselSection(
                    title = stringResource(R.string.section_ytm_sessions),
                    tag = "YOUTUBE MUSIC",
                    playlists = visibleYtmSessions,
                    onOpenPlaylist = onOpenCarouselPlaylist,
                    onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
                )
            }
        }

        if (showNchord && visibleVinylPressings.isNotEmpty()) {
            item(key = "carousel_vinyl_pressings", contentType = "playlist_carousel") {
                SquarePlaylistCarouselSection(
                    title = stringResource(R.string.section_vinyl_pressings),
                    tag = "33⅓ RPM SLEEVES",
                    playlists = visibleVinylPressings,
                    onOpenPlaylist = onOpenCarouselPlaylist,
                    onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
                )
            }
        }

        // 7. Concise Needle-Drop Track Selection at Bottom of Collector Shelf
        if (activeFilter == HomeFeedFilter.ALL && visibleMoodTracks.isNotEmpty()) {
            item(key = "needle_drops_header", contentType = "section_header") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionShelfHeader(
                        title = if (uiState.isNeedleRefreshing) "Digging for new drops" else stringResource(R.string.section_featured),
                        onRefresh = onRefreshNeedleDrops,
                        refreshing = uiState.isNeedleRefreshing
                    )
                    if (uiState.isNeedleRefreshing) {
                        LinearProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(3.dp)
                        )
                    }
                }
            }
            val tracksSubset = visibleMoodTracks.take(8)
            items(
                items = tracksSubset,
                key = { "home_track_${it.id}" },
                contentType = { "track_row" }
            ) { track ->
                val isDownloaded = track.id in downloadedTrackIds || track.isDownloaded
                val isUnplayable = (!track.isPlayable || track.id in unplayableTrackIds) && !isDownloaded
                NothingTrackRow(
                    track = track,
                    isCurrentTrack = track.id == currentTrackId,
                    isPlaying = isPlaying && track.id == currentTrackId,
                    isSaved = track.id in savedIds,
                    isDownloaded = isDownloaded,
                    isUnplayable = isUnplayable,
                    downloadProgress = downloadProgress[track.id],
                    onPlayClick = { onPlayTrack(track, visibleMoodTracks) },
                    onToggleSave = { onToggleSave(track) },
                    onSwipeAddToQueue = { onSwipeAddToQueue(track) },
                    onLongClick = { onLongClickTrack(track) },
                    modifier = Modifier
                        .padding(horizontal = 10.dp)
                        .graphicsLayer { alpha = if (uiState.isNeedleRefreshing) 0.35f else 1f }
                )
            }
        }

        // 8. The rest of the situational shelves keep the page going.
        items(shelves.drop(2), key = { "shelf_" + it.title }, contentType = { "playlist_carousel" }) { shelf ->
            SquarePlaylistCarouselSection(
                title = shelf.title, tag = shelf.title, playlists = shelf.playlists,
                    crates = crates, onFillCrate = onFillCrate,
                onOpenPlaylist = onOpenCarouselPlaylist,
                onManagePlaylist = { pl -> managedCarouselPlaylist = pl }
            )
        }
    }
}

/**
 * Compact 2-Column × (2–4 Row) Recently Played Playlists Grid.
 * Inspired by Spotify's quick-resume shelf, distilled into crisp Nothing OS monochrome + red hardware accents.
 */
@Composable
private fun RecentPlaylistsCompactGrid(
    tiles: List<RecentGridTile>,
    onClickTile: (RecentGridTile) -> Unit,
    onLongPressTile: (RecentGridTile) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember(tiles) { tiles.take(8).chunked(2) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_recent_grid"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEachIndexed { _, pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pair.forEach { tile ->
                    RecentCompactPlaylistTile(
                        tile = tile,
                        onClick = { onClickTile(tile) },
                        onLongPress = { onLongPressTile(tile) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentCompactPlaylistTile(
    tile: RecentGridTile,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "recent_tile_scale"
    )
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .height(56.dp)
            .scale(scale)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            .border(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.10f),
                shape = shape
            )
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                }
            )
            .testTag("recent_grid_tile_${tile.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Square Cover Art (56dp flush)
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    when (tile.kind) {
                        RecentTileKind.LIKED_SONGS -> Brush.linearGradient(
                            listOf(Color(0xFFD71921), Color(0xFF431116))
                        )
                        RecentTileKind.ON_REPEAT -> Brush.linearGradient(
                            listOf(Color(0xFF1F2430), Color(0xFF0E1015))
                        )
                        RecentTileKind.DOWNLOADS -> Brush.linearGradient(
                            listOf(Color(0xFF182920), Color(0xFF0C120F))
                        )
                        else -> Brush.linearGradient(
                            listOf(Color(0xFF1E2026), Color(0xFF121318))
                        )
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                tile.kind == RecentTileKind.LIKED_SONGS && tile.artworkUrl.isBlank() -> {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                tile.kind == RecentTileKind.ON_REPEAT && tile.artworkUrl.isBlank() -> {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                tile.kind == RecentTileKind.DOWNLOADS && tile.artworkUrl.isBlank() -> {
                    Icon(
                        imageVector = Icons.Filled.DownloadDone,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                else -> {
                    NothingPlaylistMosaicCover(
                        artworkUrl = tile.artworkUrl,
                        mosaicUrls = tile.mosaicUrls,
                        sizeDp = 56.dp,
                        cornerRadiusDp = 0.dp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = tile.title,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 6.dp)
        )

        if (tile.isPinned) {
            Icon(
                imageVector = Icons.Filled.PushPin,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(12.dp)
            )
        }
    }
}

/**
 * A stack seen from above: the current card is the peak and its neighbours tuck underneath on both
 * sides. Loops forever and turns itself every four seconds unless a finger is on it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickedForYouDeck(tracks: List<TrackItem>, card: @Composable (TrackItem) -> Unit) {
    val count = tracks.size
    val loops = if (count > 1) 1000 else 1
    val pager = key(count) { rememberPagerState(initialPage = count * (loops / 2)) { count * loops } }
    val dragged by pager.interactionSource.collectIsDraggedAsState()
    var byHand by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val scrim = MaterialTheme.colorScheme.background

    LaunchedEffect(dragged) { if (dragged) byHand = true }
    LaunchedEffect(pager.currentPage) {
        if (byHand && pager.isScrollInProgress) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    if (count > 1) {
        LaunchedEffect(pager, pager.settledPage, dragged, lifecycle) {
            if (!dragged) lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay(4_000)
                byHand = false
                pager.animateScrollToPage(pager.settledPage + 1, animationSpec = tween(700, easing = FastOutSlowInEasing))
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = stringResource(R.string.section_picked_for_you),
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 44.dp),
            beyondViewportPageCount = 2
        ) { page ->
            fun distance() = (page - pager.currentPage) - pager.currentPageOffsetFraction
            Box(
                Modifier
                    .zIndex(-kotlin.math.abs(page - pager.currentPage).toFloat())
                    .graphicsLayer {
                        val d = distance()
                        val a = kotlin.math.abs(d)
                        val side = if (d < 0f) -1f else 1f
                        // Resting spot relative to centre, as a share of card width.
                        val rest = if (a <= 1f) 0.145f * a else 0.145f + 0.115f * (a - 1f)
                        // Mid-turn the two cards part, so one rises through without popping.
                        val part = if (a < 1f) 0.3f * kotlin.math.sin(a * Math.PI).toFloat() else 0f
                        translationX = (side * (rest + part) - d) * size.width
                        scaleX = 1f - 0.14f * a.coerceAtMost(2f)
                        scaleY = scaleX
                        alpha = (2.6f - a).coerceIn(0f, 1f)
                    }
                    .drawWithContent {
                        drawContent()
                        val shade = 0.42f * kotlin.math.abs(distance()).coerceAtMost(1.6f)
                        if (shade > 0f) drawRoundRect(scrim.copy(alpha = shade), cornerRadius = CornerRadius(12.dp.toPx()))
                    }
            ) { card(tracks[page % count]) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            val current = pager.currentPage % count.coerceAtLeast(1)
            repeat(count) { i ->
                Box(
                    Modifier.size(width = if (i == current) 18.dp else 6.dp, height = 4.dp)
                        .background(
                            MaterialTheme.colorScheme.onBackground.copy(alpha = if (i == current) 1f else 0.25f),
                            CircleShape
                        )
                )
            }
        }
    }
}

/**
 * "Picked for you" Vinyl Collector Spotlight Card.
 * Directly inspired by the reference screenshot: bold section heading, square sleeve on left with subtle
 * vinyl disc edge peek, release type + title + artist, `+` save button, `⋮` menu, and crisp white circular Play button.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PickedForYouVinylCard(
    track: TrackItem,
    isSaved: Boolean,
    onOpenRelease: () -> Unit,
    onPlayNow: () -> Unit,
    onToggleSave: () -> Unit,
    onMoreOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val artReq = remember(track.artworkUrl) {
        ImageRequest.Builder(context)
            .data(track.artworkUrl)
            .size(360)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .build()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 0.85.dp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.11f),
                    shape = RoundedCornerShape(12.dp)
                )
                .combinedClickable(onClick = onOpenRelease, onLongClick = onMoreOptions)
                .testTag("home_picked_for_you_card"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Square Sleeve + Minimal Vinyl Rim Peek
            Box(
                modifier = Modifier
                    .width(154.dp)
                    .height(148.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                // Vinyl disc rim peeking 12dp out from behind the square sleeve
                Canvas(
                    modifier = Modifier
                        .size(132.dp)
                        .offset(x = 20.dp)
                ) {
                    val r = size.minDimension / 2f
                    drawCircle(color = Color(0xFF090A0D), radius = r)
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = r * 0.86f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    drawCircle(
                        color = Color(0xFFD71921),
                        radius = r * 0.24f
                    )
                    drawCircle(color = Color.Black, radius = r * 0.06f)
                }

                Box(
                    modifier = Modifier
                        .size(142.dp)
                        .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp, topEnd = 6.dp, bottomEnd = 6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (track.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = artReq,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(34.dp)
                        )
                    }
                }
            }

            // Right Collector Metadata & Tactile Controls
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 10.dp, end = 12.dp, top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (track.album.isNotBlank()) "ALBUM • VINYL CUT" else "SINGLE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                letterSpacing = 1.1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        NothingSlowMarqueeText(
                            text = track.album.ifBlank { track.title },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        NothingSlowMarqueeText(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                }

                Spacer(modifier = Modifier.height(10.dp))

                // Right-aligned action cluster: clean containerless `+` button directly beside Play
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("picked_card_save")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Check else Icons.Filled.Add,
                            contentDescription = stringResource(R.string.cd_like_track),
                            tint = if (isSaved) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onBackground)
                            .clickable(onClick = onPlayNow)
                            .testTag("picked_card_play"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.background,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Horizontal Square-Tile Playlist Carousel Shelf (Spotify / YouTube Music / Nchord Engine / Vinyl Pressings).
 */
@Composable
private fun SquarePlaylistCarouselSection(
    title: String,
    tag: String,
    playlists: List<SuggestedPlaylist>,
    onOpenPlaylist: (SuggestedPlaylist) -> Unit,
    onManagePlaylist: (SuggestedPlaylist) -> Unit,
    crates: Map<String, SuggestedPlaylist> = emptyMap(),
    onFillCrate: (SuggestedPlaylist) -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionShelfHeader(title = title)

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(
                items = playlists,
                key = { idx, pl -> "${tag}_${pl.id}_$idx" },
                contentType = { _, _ -> "square_playlist_tile" }
            ) { _, original ->
                val playlist = crates[original.id] ?: original
                if (original.badge == "NCHORD") LaunchedEffect(original.id) { onFillCrate(original) }
                SquareVinylPlaylistTile(
                    playlist = playlist,
                    onClick = { onOpenPlaylist(playlist) },
                    onOpenManage = { onManagePlaylist(playlist) }
                )
            }
        }
    }
}

@Composable
private fun SectionShelfHeader(
    title: String,
    onRefresh: (() -> Unit)? = null,
    refreshing: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = MonoFontFamily,
                letterSpacing = 2.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (onRefresh != null) {
            Spacer(modifier = Modifier.weight(1f))
            val spin = if (refreshing) {
                rememberInfiniteTransition(label = "refresh").animateFloat(
                    0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing)), label = "spin"
                ).value
            } else 0f
            IconButton(onClick = onRefresh, enabled = !refreshing) {
                Icon(
                    Icons.Filled.Refresh, "New suggestions",
                    tint = if (refreshing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.graphicsLayer { rotationZ = spin }
                )
            }
        }
    }
}

/**
 * Practical Minimal Square Sleeve Playlist Tile (`154.dp × 154.dp` square cover):
 * - Clean source badge (`SPOTIFY`, `YTM`, `NCHORD`, `VINYL LP`) top-left
 * - Quick `⋮` manage menu pill top-right + long-press anywhere to Play / Shuffle / Remove from Home / Delete
 * - Signature color bar + title overlay at bottom of sleeve
 * - Descriptive 2-line artist/curator caption below
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SquareVinylPlaylistTile(
    playlist: SuggestedPlaylist,
    onClick: () -> Unit,
    onOpenManage: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "square_tile_scale"
    )
    val accentColor = remember(playlist.accentHex) { Color(playlist.accentHex) }

    val imageReq = remember(playlist.artworkUrl) {
        ImageRequest.Builder(context)
            .data(playlist.artworkUrl)
            .size(360)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .build()
    }

    Column(
        modifier = Modifier
            .width(154.dp)
            .scale(scale)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onOpenManage()
                }
            )
            .testTag("square_playlist_tile_${playlist.id}")
    ) {
        Box(
            modifier = Modifier
                .size(154.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            if (playlist.artworkUrl.isNotBlank()) {
                AsyncImage(
                    model = imageReq,
                    contentDescription = playlist.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Architectural dot-matrix fallback sleeve
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFF15171D))
                    val step = size.width / 8f
                    for (r in 1..6) {
                        for (c in 1..6) {
                            drawCircle(
                                color = accentColor.copy(alpha = 0.28f),
                                radius = 2.dp.toPx(),
                                center = Offset(c * step, r * step)
                            )
                        }
                    }
                }
            }

            // Bottom gradient scrim for crisp sleeve title legibility
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.24f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.84f)
                        )
                    )
            )

            // Source Micro-Tag (Top Left)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.68f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = playlist.badge.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.7.sp
                        ),
                        color = Color.White
                    )
                }
            }

            // Minimal `⋮` Crate Action Trigger (Top Right, 48dp accessible hit target)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenManage
                    )
                    .testTag("square_playlist_more_${playlist.id}"),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.6.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Manage ${playlist.title}",
                        tint = Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Sleeve Title + Signature Left Bar + Bottom Accent Strip
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(start = 0.dp, end = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(22.dp)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = playlist.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        lineHeight = 17.sp
                    ),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(accentColor)
            )
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = playlist.subtitle.ifBlank { "${playlist.trackCount} tracks" },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun isRecentTileHidden(tile: RecentGridTile, hiddenKeys: Set<String>): Boolean {
    if (tile.id in hiddenKeys) return true
    val pid = tile.referenceId.takeIf { it.isNotBlank() } ?: return false
    return pid in hiddenKeys || "upl_$pid" in hiddenKeys || "sp_$pid" in hiddenKeys || "cur_$pid" in hiddenKeys
}

private fun isSuggestedPlaylistHidden(pl: SuggestedPlaylist, hiddenKeys: Set<String>): Boolean {
    if (hiddenKeys.isEmpty()) return false
    if (pl.id in hiddenKeys || "cur_${pl.id}" in hiddenKeys) return true
    val ext = pl.externalPlaylistId
    return ext != null && (ext in hiddenKeys || "sp_$ext" in hiddenKeys)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomePlaylistManageSheet(
    title: String,
    subtitle: String,
    badge: String,
    canShuffle: Boolean,
    canDeletePermanently: Boolean,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onShufflePlay: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onDeletePlaylist: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF111216),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("home_playlist_manage_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    letterSpacing = 1.2.sp
                ),
                color = Color(0xFFD71921)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            PlaylistSheetActionRow(
                icon = Icons.Filled.PlayArrow,
                label = "Play Now",
                sublabel = "Start immediate playback from first track",
                tint = Color.White,
                tag = "home_playlist_action_play",
                onClick = onPlayNow
            )

            if (canShuffle) {
                PlaylistSheetActionRow(
                    icon = Icons.Filled.Shuffle,
                    label = "Shuffle Crate",
                    sublabel = "Randomize order and start playing",
                    tint = Color.White,
                    tag = "home_playlist_action_shuffle",
                    onClick = onShufflePlay
                )
            }

            PlaylistSheetActionRow(
                icon = Icons.Filled.RemoveCircleOutline,
                label = "Remove from Home",
                sublabel = "Dismiss this playlist from your Home screen shelves",
                tint = Color.White.copy(alpha = 0.90f),
                tag = "home_playlist_action_remove_home",
                onClick = onRemoveFromHome
            )

            if (canDeletePermanently) {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                PlaylistSheetActionRow(
                    icon = Icons.Filled.DeleteOutline,
                    label = "Delete Playlist",
                    sublabel = "Permanently remove this playlist from NChord & Library",
                    tint = Color(0xFFD71921),
                    tag = "home_playlist_action_delete",
                    onClick = onDeletePlaylist
                )
            }
        }
    }
}

@Composable
private fun PlaylistSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    sublabel: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.56f)
            )
        }
    }
}

