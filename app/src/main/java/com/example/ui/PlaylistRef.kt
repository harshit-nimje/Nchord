package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.data.model.RecentGridTile
import com.example.data.model.SuggestedPlaylist

/**
 * Any playlist, wherever it was long-pressed or swiped. [key] doubles as the pin, order and rename key:
 * `upl_` NChord, `sp_` Spotify, `cur_` curated, `smart_` Liked Songs / Downloads.
 */
@Immutable
data class PlaylistRef(
    val key: String,
    val title: String,
    val description: String = "",
    val curated: SuggestedPlaylist? = null,
    val tile: RecentGridTile? = null
)

enum class PlaylistPlay { NOW, SHUFFLE, NEXT, QUEUE }

/** [libraryKeys] is the section's order when opened from Library, empty when opened from Home. */
@Immutable
data class PlaylistMenu(val ref: PlaylistRef, val libraryKeys: List<String> = emptyList(), val fromLibrary: Boolean = false)

fun SuggestedPlaylist.toRef(): PlaylistRef = PlaylistRef(
    key = if (isSpotifyPlaylist && !externalPlaylistId.isNullOrBlank()) "sp_$externalPlaylistId" else "cur_$id",
    title = title,
    description = subtitle,
    curated = this
)

fun RecentGridTile.toRef(): PlaylistRef {
    val ref = referenceId.ifBlank { id }
    val key = when (kind) {
        com.example.data.model.RecentTileKind.USER_PLAYLIST -> "upl_$ref"
        com.example.data.model.RecentTileKind.SPOTIFY_PLAYLIST -> "sp_" + ref.removePrefix("sp_carousel_").removePrefix("sp_search_")
            .removePrefix("sp_pl_").removePrefix("sp_")
        com.example.data.model.RecentTileKind.LIKED_SONGS -> "smart_saved"
        com.example.data.model.RecentTileKind.DOWNLOADS -> "smart_downloads"
        else -> "cur_" + ref.removePrefix("cur_")
    }
    return PlaylistRef(key, title, subtitle, tile = this)
}
