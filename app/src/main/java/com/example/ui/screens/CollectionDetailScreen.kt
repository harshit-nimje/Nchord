package com.example.ui.screens

import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.example.data.model.CollectionPageState
import com.example.data.model.CollectionPageType
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import com.example.ui.components.NothingPlaylistMosaicCover
import com.example.ui.components.NothingSlowMarqueeText
import com.example.ui.components.NothingTrackRow
import com.example.ui.components.PlaylistEditorDialog

/**
 * Unified Nothing OS Detail Screen for User Playlists, Curated/Spotify/YTM Playlists, Albums, and Artists.
 */
@Composable
fun CollectionDetailScreen(
    page: CollectionPageState,
    currentTrackId: String?,
    isPlaying: Boolean,
    savedIds: Set<String>,
    downloadedTrackIds: Set<String> = emptySet(),
    downloadProgress: Map<String, Float> = emptyMap(),
    unplayableTrackIds: Set<String> = emptySet(),
    hideUnplayableSongs: Boolean = false,
    onBack: () -> Unit,
    onPlayTrack: (TrackItem, List<TrackItem>) -> Unit,
    onToggleSave: (TrackItem) -> Unit,
    onSwipeAddToQueue: (TrackItem) -> Unit,
    onLongClickTrack: (TrackItem, String?) -> Unit,
    onDownloadAll: (() -> Unit)? = null,
    onSaveCollectionToLibrary: (CollectionPageState) -> Unit,
    onOpenRelatedPlaylist: (SuggestedPlaylist) -> Unit,
    onOpenArtist: (String) -> Unit,
    onRenameUserPlaylist: (playlistId: String, name: String, desc: String) -> Unit,
    onDeleteUserPlaylist: (playlistId: String) -> Unit,
    onSavePlaylistOrder: (playlistId: String, trackIds: List<String>) -> Unit,
    onRemoveCollectionFromHome: ((CollectionPageState) -> Unit)? = null,
    onDeleteCollectionPermanently: ((CollectionPageState) -> Unit)? = null,
    modifier: Modifier = Modifier,
    likedTracks: List<TrackItem> = emptyList()
) {
    val isUserPlaylist = page.type == CollectionPageType.USER_PLAYLIST && page.userPlaylistId != null
    val isArtist = page.type == CollectionPageType.ARTIST
    val isManageablePlaylist = page.type == CollectionPageType.USER_PLAYLIST ||
        page.type == CollectionPageType.CURATED_PLAYLIST ||
        page.type == CollectionPageType.SPOTIFY_PLAYLIST ||
        page.type == CollectionPageType.YOUTUBE_PLAYLIST
    // Reordering works on a draft: Done saves it, Cancel or Back throws it away.
    var draft by remember(page.id) { mutableStateOf<List<TrackItem>?>(null) }
    val isReorderMode = draft != null
    val listState = rememberLazyListState()
    var draggingId by remember(page.id) { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    BackHandler { if (draft != null) draft = null else onBack() }

    fun moveInDraft(from: Int, to: Int) {
        val current = draft ?: return
        if (from !in current.indices || to !in current.indices) return
        draft = current.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun onDrag(dy: Float) {
        dragOffset += dy
        val rows = listState.layoutInfo.visibleItemsInfo
        val key = "reorder_$draggingId"
        val me = rows.firstOrNull { it.key == key } ?: return
        val centre = (me.offset + me.size / 2 + dragOffset).toInt()
        val target = rows.firstOrNull {
            it.key != key && (it.key as? String)?.startsWith("reorder_") == true &&
                centre in it.offset..(it.offset + it.size)
        } ?: return
        val tracks = draft ?: return
        // Keep the scroll position put when the first visible row is part of the swap.
        val first = listState.firstVisibleItemIndex
        if (me.index == first || target.index == first) {
            listState.requestScrollToItem(first, listState.firstVisibleItemScrollOffset)
        }
        moveInDraft(
            tracks.indexOfFirst { it.id == draggingId },
            tracks.indexOfFirst { "reorder_${it.id}" == target.key }
        )
        dragOffset += (me.offset - target.offset).toFloat()
    }

    // Scroll while a row is held against the top or bottom edge.
    LaunchedEffect(draggingId) {
        while (draggingId != null) {
            withFrameNanos { }
            val info = listState.layoutInfo
            val me = info.visibleItemsInfo.firstOrNull { it.key == "reorder_$draggingId" } ?: continue
            val top = me.offset + dragOffset
            val bottom = top + me.size
            val floor = info.viewportEndOffset - info.afterContentPadding
            val step = when {
                top < info.viewportStartOffset + me.size -> (top - info.viewportStartOffset - me.size) / 6f
                bottom > floor -> (bottom - floor) / 6f
                else -> 0f
            }
            if (step != 0f) {
                dragOffset += listState.scrollBy(step.coerceIn(-28f, 28f))
                onDrag(0f)
            }
        }
    }
    var showMetadataEditor by remember { mutableStateOf(false) }
    var showRemoveDeleteDialog by remember { mutableStateOf(false) }

    val displayedTracks = remember(
        page.tracks,
        unplayableTrackIds,
        downloadedTrackIds,
        hideUnplayableSongs,
        draft
    ) {
        draft ?: if (!hideUnplayableSongs) {
            page.tracks
        } else {
            page.tracks.filter { track ->
                (track.isPlayable && track.id !in unplayableTrackIds) ||
                    track.id in downloadedTrackIds
            }
        }
    }
    val playableTracks = remember(displayedTracks, unplayableTrackIds, downloadedTrackIds) {
        displayedTracks.filter { track ->
            (track.isPlayable && track.id !in unplayableTrackIds) ||
                track.id in downloadedTrackIds
        }
    }

    if (showMetadataEditor && isUserPlaylist) {
        val pid = page.userPlaylistId!!
        PlaylistEditorDialog(
            isEditMode = true,
            initialName = page.title,
            // The subtitle falls back to the song count, which isn't a description.
            initialDescription = page.subtitle.takeUnless { it == "${page.tracks.size} songs" }.orEmpty(),
            onDismiss = { showMetadataEditor = false },
            onConfirm = { newName, newDesc ->
                onRenameUserPlaylist(pid, newName, newDesc)
            },
            onDeletePlaylist = {
                onDeleteUserPlaylist(pid)
                onBack()
            }
        )
    }

    if (showRemoveDeleteDialog && isManageablePlaylist) {
        AlertDialog(
            onDismissRequest = { showRemoveDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = page.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Hide this playlist from your Home shelves or delete it completely from NChord.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onRemoveCollectionFromHome != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f))
                                .clickable {
                                    showRemoveDeleteDialog = false
                                    onRemoveCollectionFromHome(page)
                                    onBack()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("collection_action_remove_home")
                        ) {
                            Text(
                                text = "Remove from Home",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (onDeleteCollectionPermanently != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                .clickable {
                                    showRemoveDeleteDialog = false
                                    onDeleteCollectionPermanently(page)
                                    onBack()
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("collection_action_delete")
                        ) {
                            Text(
                                text = "Delete Playlist",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRemoveDeleteDialog = false }) {
                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("collection_detail_screen"),
        contentPadding = PaddingValues(bottom = 192.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(key = "collection_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("collection_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    if (isUserPlaylist) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(
                                        if (isReorderMode) {
                                            MaterialTheme.colorScheme.onBackground
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    )
                                    .clickable {
                                        val current = draft
                                        if (current == null) {
                                            draft = page.tracks
                                        } else {
                                            if (current.map { it.id } != page.tracks.map { it.id }) {
                                                onSavePlaylistOrder(page.userPlaylistId!!, current.map { it.id })
                                            }
                                            draggingId = null
                                            draft = null
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("toggle_playlist_reorder_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isReorderMode) Icons.Filled.Check else Icons.Filled.Edit,
                                        contentDescription = null,
                                        tint = if (isReorderMode) {
                                            MaterialTheme.colorScheme.background
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isReorderMode) "Done" else "Reorder",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (isReorderMode) {
                                            MaterialTheme.colorScheme.background
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        }
                                    )
                                }
                            }

                            if (isReorderMode) {
                                TextButton(
                                    onClick = {
                                        draggingId = null
                                        draft = null
                                    },
                                    modifier = Modifier.testTag("cancel_playlist_reorder_button")
                                ) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.onBackground)
                                }
                            } else Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .clickable { showMetadataEditor = true }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                    .testTag("edit_playlist_info_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Edit Info",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            if (onRemoveCollectionFromHome != null || onDeleteCollectionPermanently != null) {
                                IconButton(
                                    onClick = { showRemoveDeleteDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .testTag("collection_remove_or_delete_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Manage or delete playlist",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else if (!isArtist) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (page.tracks.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .clickable { onSaveCollectionToLibrary(page) }
                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                        .testTag("save_collection_to_library_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Save Playlist",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                            if (isManageablePlaylist &&
                                (onRemoveCollectionFromHome != null || onDeleteCollectionPermanently != null)
                            ) {
                                IconButton(
                                    onClick = { showRemoveDeleteDialog = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .testTag("collection_remove_or_delete_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove or delete playlist",
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isArtist) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(1.2.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (page.artworkUrl.isNotBlank()) {
                                AsyncImage(
                                    model = page.artworkUrl,
                                    contentDescription = page.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(42.dp)
                                )
                            }
                        }
                    } else {
                        NothingPlaylistMosaicCover(
                            artworkUrl = page.artworkUrl,
                            mosaicUrls = page.mosaicUrls,
                            sizeDp = 114.dp,
                            cornerRadiusDp = 22.dp
                        )
                    }

                    Spacer(modifier = Modifier.width(16.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = page.badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        NothingSlowMarqueeText(
                            text = page.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val clickableArtist = page.type == CollectionPageType.ALBUM &&
                            !page.artistNameForNav.isNullOrBlank()
                        Text(
                            text = page.subtitle.ifBlank { "${page.tracks.size} songs" },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (clickableArtist) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (clickableArtist) {
                                Modifier.clickable { onOpenArtist(page.artistNameForNav!!) }
                            } else {
                                Modifier
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            val queueSource = playableTracks.ifEmpty { displayedTracks }
                            if (queueSource.isNotEmpty()) {
                                onPlayTrack(queueSource.first(), queueSource)
                            }
                        },
                        enabled = displayedTracks.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.onBackground,
                            contentColor = MaterialTheme.colorScheme.background
                        ),
                        modifier = Modifier.testTag("collection_play_all_button")
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            val queueSource = playableTracks.ifEmpty { displayedTracks }
                            if (queueSource.isNotEmpty()) {
                                val shuffled = queueSource.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            }
                        },
                        enabled = displayedTracks.isNotEmpty(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("collection_shuffle_button")
                    ) {
                        Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle", style = MaterialTheme.typography.labelLarge)
                    }

                    if (onDownloadAll != null && displayedTracks.isNotEmpty()) {
                        val allDownloaded = displayedTracks.all { it.id in downloadedTrackIds }
                        val anyDownloading = displayedTracks.any { downloadProgress.containsKey(it.id) }
                        IconButton(
                            onClick = onDownloadAll,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(
                                    if (allDownloaded) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                )
                                .testTag("collection_download_all_button")
                        ) {
                            val ring = if (anyDownloading) {
                                displayedTracks.sumOf {
                                    (if (it.id in downloadedTrackIds) 1f else downloadProgress[it.id] ?: 0f).toDouble()
                                }.toFloat() / displayedTracks.size
                            } else null
                            com.example.ui.components.DownloadRing(ring, 32.dp) {
                                Icon(
                                    imageVector = if (allDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                    contentDescription = if (allDownloaded) "Downloaded in app" else "Download collection offline",
                                    tint = if (allDownloaded) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        if (isArtist) {
            val name = page.title.lowercase()
            val liked = likedTracks.filter { name in com.example.domain.artistNames(it.artist) }
            if (liked.isNotEmpty()) {
                item(key = "artist_liked_header") { ArtistHeader("Liked by you • ${liked.size}") }
                itemsIndexed(liked, key = { _, t -> "liked_${t.id}" }) { _, t ->
                    NothingTrackRow(
                        track = t,
                        isCurrentTrack = t.id == currentTrackId,
                        isPlaying = isPlaying && t.id == currentTrackId,
                        isSaved = true,
                        isDownloaded = t.id in downloadedTrackIds,
                        downloadProgress = downloadProgress[t.id],
                        onPlayClick = { onPlayTrack(t, liked) },
                        onToggleSave = { onToggleSave(t) },
                        onLongClick = { onLongClickTrack(t, null) },
                        onSwipeAddToQueue = { onSwipeAddToQueue(t) },
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
            if (page.tracks.isNotEmpty()) item(key = "artist_hits_header") { ArtistHeader("Greatest hits") }
        }

        if (page.isLoading && page.tracks.isEmpty()) {
            item(key = "collection_loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onBackground,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        } else if (displayedTracks.isEmpty()) {
            item(key = "collection_empty") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (page.tracks.isNotEmpty() && hideUnplayableSongs) {
                            "All songs in this crate are currently unavailable and hidden by your playback settings."
                        } else {
                            "No songs in this playlist yet. Long-press any song across Nchord to add it here."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            itemsIndexed(
                items = displayedTracks,
                key = { idx, track -> if (isReorderMode) "reorder_${track.id}" else "${page.id}_${idx}_${track.id}" },
                contentType = { _, _ -> if (isUserPlaylist && isReorderMode) "reorder_track_row" else "track_row" }
            ) { idx, track ->
                if (isUserPlaylist && isReorderMode) {
                    val dragged = draggingId == track.id
                    Row(
                        modifier = (if (dragged) {
                            Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset }
                        } else {
                            Modifier.animateItem()
                        })
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DragHandle,
                            contentDescription = "Drag to reorder",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("drag_handle_${track.id}")
                                .pointerInput(track.id) {
                                    detectDragGestures(
                                        onDragStart = {
                                            dragOffset = 0f
                                            draggingId = track.id
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            onDrag(amount.y)
                                        },
                                        onDragEnd = { draggingId = null },
                                        onDragCancel = { draggingId = null }
                                    )
                                }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { moveInDraft(idx, idx - 1) },
                            enabled = idx > 0
                        ) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(
                            onClick = { moveInDraft(idx, idx + 1) },
                            enabled = idx < displayedTracks.lastIndex
                        ) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(
                            onClick = { draft = draft?.filterNot { it.id == track.id } }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Remove song",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                } else {
                    val isDownloaded = track.id in downloadedTrackIds
                    val isUnplayable = (!track.isPlayable || track.id in unplayableTrackIds) && !isDownloaded
                    NothingTrackRow(
                        track = track,
                        isCurrentTrack = track.id == currentTrackId,
                        isPlaying = isPlaying && track.id == currentTrackId,
                        isSaved = track.id in savedIds,
                        isDownloaded = isDownloaded,
                        isUnplayable = isUnplayable,
                        downloadProgress = downloadProgress[track.id],
                        onPlayClick = { onPlayTrack(track, displayedTracks) },
                        onToggleSave = { onToggleSave(track) },
                        onLongClick = { onLongClickTrack(track, page.userPlaylistId) },
                        onSwipeAddToQueue = { onSwipeAddToQueue(track) },
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                }
            }
        }

        if (page.about.isNotBlank()) {
            item(key = "artist_about") {
                ArtistHeader("About")
                Text(
                    text = page.about,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(16.dp)
                )
            }
        }

        if (page.relatedPlaylists.isNotEmpty()) {
            item(key = "related_playlists_section") {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Artist Mixes & Playlists",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 22.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(page.relatedPlaylists, key = { it.id }) { rel ->
                        Column(
                            modifier = Modifier
                                .width(146.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .clickable { onOpenRelatedPlaylist(rel) }
                                .padding(bottom = 12.dp)
                        ) {
                            NothingPlaylistMosaicCover(
                                artworkUrl = rel.artworkUrl,
                                mosaicUrls = emptyList(),
                                sizeDp = 146.dp,
                                cornerRadiusDp = 18.dp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = rel.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                            Text(
                                text = rel.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp)
    )
}
