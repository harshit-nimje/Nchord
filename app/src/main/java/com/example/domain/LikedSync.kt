package com.example.domain

/** One liked song on either side. [key] is [songKey]; [spotifyId] may be unknown for local songs. */
data class LikeRef(val spotifyId: String?, val key: String)

data class LikedSyncPlan(
    /** Indices into `remote` to add locally. */
    val addLocal: List<Int>,
    /** Indices into `local` that were un-liked on Spotify. */
    val removeLocal: List<Int>,
    /** Indices into `local` to like on Spotify. */
    val addRemote: List<Int>,
    /** Indices into `remote` that were un-liked here. */
    val removeRemote: List<Int>
)

/**
 * Three-way merge. [synced] is what both sides agreed on last time, so a song missing from one side
 * can be told apart from a song newly added to the other. [complete] is false when Spotify's list
 * was only partly read; nothing local is removed then.
 */
fun planLikedSync(local: List<LikeRef>, remote: List<LikeRef>, synced: List<LikeRef>, complete: Boolean = true): LikedSyncPlan {
    val keyById = synced.filter { it.spotifyId != null }.associate { it.spotifyId!! to it.key }
    // A Spotify title can differ from the local one; the last sync remembers which pair they were.
    val theirs = remote.map { r -> setOfNotNull(r.key, keyById[r.spotifyId]) to r.spotifyId }
    val localKeys = local.mapTo(HashSet()) { it.key }
    val localIds = local.mapNotNullTo(HashSet()) { it.spotifyId }
    val remoteKeys = theirs.flatMapTo(HashSet()) { it.first }
    val remoteIds = remote.mapNotNullTo(HashSet()) { it.spotifyId }
    val syncedKeys = synced.mapTo(HashSet()) { it.key }
    val syncedIds = synced.mapNotNullTo(HashSet()) { it.spotifyId }
    // An empty answer after a non-empty sync is more likely a fault than a cleared library.
    val trustRemovals = complete && (remote.isNotEmpty() || synced.isEmpty())

    val addLocal = mutableListOf<Int>()
    val removeRemote = mutableListOf<Int>()
    theirs.forEachIndexed { i, (keys, id) ->
        if (keys.any { it in localKeys } || (id != null && id in localIds)) return@forEachIndexed
        if ((id != null && id in syncedIds) || keys.any { it in syncedKeys }) removeRemote += i else addLocal += i
    }
    val removeLocal = mutableListOf<Int>()
    val addRemote = mutableListOf<Int>()
    local.forEachIndexed { i, l ->
        if (l.key in remoteKeys || (l.spotifyId != null && l.spotifyId in remoteIds)) return@forEachIndexed
        val wasSynced = l.key in syncedKeys || (l.spotifyId != null && l.spotifyId in syncedIds)
        if (!wasSynced) addRemote += i else if (trustRemovals) removeLocal += i
    }
    return LikedSyncPlan(addLocal, removeLocal, addRemote, removeRemote)
}
