package com.example.domain

import com.example.data.model.RecentGridTile
import com.example.data.model.RecentTileKind
import com.example.data.model.SpotifyPlaylistSummary
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import com.example.data.model.UserPlaylist

internal data class HomeUiSlice(
    val firstMoodArtwork: String,
    val spotifyPlaylists: List<SpotifyPlaylistSummary>,
    val curatedPlaylists: List<SuggestedPlaylist>,
    val hiddenKeys: Set<String>
)

/** Pure and CPU-bound: call off the main thread. */
internal fun buildHomeTiles(
    recentCols: List<RecentGridTile>,
    saved: List<TrackItem>,
    downloaded: List<TrackItem>,
    userPls: List<UserPlaylist>,
    slice: HomeUiSlice
): List<RecentGridTile> {
    val tiles = ArrayList<RecentGridTile>(8)
    val seenIds = HashSet<String>()
    val seenTitles = HashSet<String>()
    val hidden = slice.hiddenKeys

    fun isHiddenTile(tile: RecentGridTile): Boolean {
        if (tile.id in hidden) return true
        if (tile.referenceId.isNotBlank() && tile.referenceId in hidden) return true
        return false
    }

    fun addUnique(tile: RecentGridTile) {
        if (!isHiddenTile(tile) && tiles.size < 8 && seenIds.add(tile.id) &&
            seenTitles.add(tile.title.trim().lowercase())
        ) {
            tiles.add(tile)
        }
    }

    // 1. Always surface Liked Songs & On Repeat or Offline Vault when populated, plus latest played playlists
    recentCols.forEach { addUnique(it) }

    addUnique(
        RecentGridTile(
            id = "smart_saved",
            title = "Liked Songs",
            subtitle = "${saved.size} saved",
            artworkUrl = saved.firstOrNull()?.artworkUrl.orEmpty(),
            mosaicUrls = saved.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4),
            kind = RecentTileKind.LIKED_SONGS
        )
    )

    addUnique(
        RecentGridTile(
            id = "smart_on_repeat",
            title = "On Repeat",
            subtitle = "Heavy rotation",
            artworkUrl = slice.firstMoodArtwork,
            kind = RecentTileKind.ON_REPEAT
        )
    )

    if (downloaded.isNotEmpty()) {
        addUnique(
            RecentGridTile(
                id = "smart_downloads",
                title = "Offline Vault",
                subtitle = "${downloaded.size} downloaded",
                artworkUrl = downloaded.firstOrNull()?.artworkUrl.orEmpty(),
                mosaicUrls = downloaded.mapNotNull { it.artworkUrl.takeIf(String::isNotBlank) }.distinct().take(4),
                kind = RecentTileKind.DOWNLOADS
            )
        )
    }

    userPls.take(4).forEach { pl ->
        addUnique(
            RecentGridTile(
                id = "upl_${pl.id}",
                title = pl.name,
                subtitle = "${pl.trackCount} tracks",
                artworkUrl = pl.coverArtworkUrl,
                mosaicUrls = pl.mosaicUrls,
                kind = RecentTileKind.USER_PLAYLIST,
                referenceId = pl.id,
                isPinned = pl.isPinned
            )
        )
    }

    slice.spotifyPlaylists.take(4).forEach { sp ->
        addUnique(
            RecentGridTile(
                id = "sp_${sp.id}",
                title = sp.name,
                subtitle = sp.ownerName,
                artworkUrl = sp.imageUrl.orEmpty(),
                kind = RecentTileKind.SPOTIFY_PLAYLIST,
                referenceId = sp.id
            )
        )
    }

    slice.curatedPlaylists.forEach { cur ->
        addUnique(
            RecentGridTile(
                id = "cur_${cur.id}",
                title = cur.title,
                subtitle = cur.badge,
                artworkUrl = cur.artworkUrl,
                kind = RecentTileKind.CURATED_PLAYLIST,
                referenceId = cur.id
            )
        )
    }

    // Ensure clean even count (4, 6, or 8 tiles for 2-column × 2–4 rows layout)
    val count = tiles.size
    return when {
        count >= 8 -> tiles.take(8)
        count >= 6 -> tiles.take(6)
        count >= 4 -> tiles.take(4)
        else -> tiles
    }
}
