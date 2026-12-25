package com.example.domain

import com.example.data.local.ScrobbleEntity
import com.example.data.model.ArtistInsightStat
import com.example.data.model.AudioSourceType
import com.example.data.model.InsightsSnapshot
import com.example.data.model.ScrobblerConfigAndState
import com.example.data.model.TrackItem
import java.util.Calendar

internal data class InsightsUiSlice(
    val spotifyTopArtistNames: List<String>,
    val artworkTracks: List<TrackItem>,
    val fallbackTopTrack: TrackItem?
)

/** Pure and CPU-bound: call off the main thread. */
internal fun buildInsightsSnapshot(
    scrobbles: List<ScrobbleEntity>,
    downloads: List<TrackItem>,
    saved: List<TrackItem>,
    scrobbler: ScrobblerConfigAndState,
    slice: InsightsUiSlice
): InsightsSnapshot {
    val localPlays = scrobbles.size
    val totalPlays = maxOf(localPlays, scrobbler.remotePlayCount)
    val localMinutes = scrobbles.sumOf { it.durationMs.coerceAtLeast(60_000L) } / 60_000L
    val effectiveMinutes = if (scrobbler.remotePlayCount > localPlays) {
        localMinutes + ((scrobbler.remotePlayCount - localPlays) * 3L)
    } else {
        localMinutes
    }
    val offlinePlays = scrobbles.count { it.isOfflinePlay }

    // 24-hour listening matrix
    val hourCounts = IntArray(24)
    val dayKeys = HashSet<Int>()
    val cal = Calendar.getInstance()
    scrobbles.forEach { s ->
        cal.timeInMillis = s.playedAt
        val h = cal.get(Calendar.HOUR_OF_DAY).coerceIn(0, 23)
        hourCounts[h]++
        dayKeys.add(cal.get(Calendar.YEAR) * 400 + cal.get(Calendar.DAY_OF_YEAR))
    }
    val maxHourVal = (hourCounts.maxOrNull() ?: 1).coerceAtLeast(1)
    val peakHour = if (scrobbles.isNotEmpty()) {
        hourCounts.indices.maxByOrNull { hourCounts[it] } ?: 22
    } else 22
    val hourlyNormalized = hourCounts.map { cnt ->
        (cnt.toFloat() / maxHourVal.toFloat()).coerceIn(0f, 1f)
    }

    val archetype = when (peakHour) {
        in 0..4 -> "MIDNIGHT VINYLIST"
        in 5..10 -> "DAWN SELECTOR"
        in 11..16 -> "DAYLIGHT ARCHIVIST"
        in 17..20 -> "GOLDEN HOUR CRATE"
        else -> "NOCTURNAL ANALOG"
    }

    // Merge local artist plays + remote scrobbler top artists + Spotify top artists
    val artistArtworkMap = HashMap<String, String>()
    scrobbles.forEach { s ->
        val primary = s.artist.substringBefore(",").trim()
        if (primary.isNotBlank() && s.artworkUrl.isNotBlank() && !artistArtworkMap.containsKey(primary)) {
            artistArtworkMap[primary] = s.artworkUrl
        }
    }
    (slice.artworkTracks + downloads + saved).forEach { t ->
        val primary = t.artist.substringBefore(",").trim()
        if (primary.isNotBlank() && t.artworkUrl.isNotBlank() && !artistArtworkMap.containsKey(primary)) {
            artistArtworkMap[primary] = t.artworkUrl
        }
    }

    val artistPlayCounts = linkedMapOf<String, Int>()
    val artistDurationMs = HashMap<String, Long>()
    scrobbles.forEach { s ->
        val primary = s.artist.substringBefore(",").trim().ifBlank { "Artist" }
        artistPlayCounts[primary] = (artistPlayCounts[primary] ?: 0) + 1
        artistDurationMs[primary] = (artistDurationMs[primary] ?: 0L) + s.durationMs.coerceAtLeast(180_000L)
    }
    scrobbler.remoteTopArtists.forEach { (name, count) ->
        val clean = name.trim()
        if (clean.isNotBlank()) {
            artistPlayCounts[clean] = maxOf(artistPlayCounts[clean] ?: 0, count)
        }
    }
    if (artistPlayCounts.isEmpty()) {
        slice.spotifyTopArtistNames.forEachIndexed { idx, name ->
            artistPlayCounts[name] = (12 - idx * 2).coerceAtLeast(2)
        }
    }

    val topArtists = artistPlayCounts.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { (name, plays) ->
            val mins = ((artistDurationMs[name] ?: (plays * 205_000L)) / 60_000L).toInt().coerceAtLeast(plays * 3)
            ArtistInsightStat(
                name = name,
                playCount = plays,
                minutes = mins,
                artworkUrl = artistArtworkMap[name].orEmpty()
            )
        }

    val topTrackGroup = scrobbles.groupBy { it.trackId }.maxByOrNull { it.value.size }
    val topTrack = topTrackGroup?.value?.firstOrNull()?.let { s ->
        TrackItem(
            id = s.trackId,
            title = s.title,
            artist = s.artist,
            album = s.album,
            artworkUrl = s.artworkUrl,
            audioStreamUrl = s.audioStreamUrl,
            durationMs = s.durationMs,
            sourceType = runCatching { AudioSourceType.valueOf(s.sourceTypeName) }
                .getOrDefault(AudioSourceType.YTM_ADFREE)
        )
    } ?: slice.fallbackTopTrack

    val streakDays = dayKeys.size.coerceAtLeast(if (totalPlays > 0) 1 else 0)
    val nightPlays = (20..23).sumOf { hourCounts[it] } + (0..4).sumOf { hourCounts[it] }
    val nightSharePercent = if (localPlays > 0) {
        ((nightPlays.toFloat() / localPlays.toFloat()) * 100f).toInt().coerceIn(0, 100)
    } else {
        58
    }

    val durationPool = if (scrobbles.isNotEmpty()) {
        scrobbles.map { it.durationMs.coerceIn(60_000L, 900_000L) }
    } else {
        (saved + downloads + slice.artworkTracks).map { it.durationMs.coerceIn(90_000L, 900_000L) }
    }
    val avgTrackDurationSec = if (durationPool.isNotEmpty()) {
        ((durationPool.sum() / durationPool.size) / 1000L).toInt().coerceIn(90, 900)
    } else {
        214
    }

    val uniqueCount = artistPlayCounts.size
    val spinsPerArtist = if (uniqueCount > 0) {
        totalPlays.toFloat() / uniqueCount.toFloat()
    } else 1.4f
    val replayLoyaltyPercent = if (totalPlays > 0) {
        (((spinsPerArtist - 1f) / 4.2f) * 82f + 18f).toInt().coerceIn(14, 98)
    } else {
        42
    }
    val immersionScorePercent = (((avgTrackDurationSec - 130f) / 150f) * 78f + 20f)
        .toInt()
        .coerceIn(18, 97)
    val vaultAutonomyPercent = if (totalPlays > 0 || saved.isNotEmpty() || downloads.isNotEmpty()) {
        val offlineRatioBoost = if (totalPlays > 0) ((offlinePlays.toFloat() / totalPlays.toFloat()) * 48f).toInt() else 0
        (16 + saved.size * 3 + downloads.size * 8 + offlineRatioBoost).coerceIn(16, 98)
    } else {
        24
    }
    val activeHourSlots = hourCounts.count { it > 0 }
    val cadenceConsistencyPercent = if (totalPlays > 0) {
        (22 + streakDays * 14 + activeHourSlots * 4).coerceIn(24, 98)
    } else {
        36
    }

    return InsightsSnapshot(
        totalMinutes = effectiveMinutes,
        totalPlays = totalPlays,
        offlinePlays = offlinePlays,
        downloadedTracksCount = downloads.size,
        savedTracksCount = saved.size,
        uniqueArtistsCount = uniqueCount,
        streakDays = streakDays,
        peakHour = peakHour,
        collectorArchetype = archetype,
        hourlyMatrix = hourlyNormalized,
        hourlyPlayCounts = hourCounts.toList(),
        topArtists = topArtists,
        topTrack = topTrack,
        topTrackPlays = topTrackGroup?.value?.size ?: if (topTrack != null) 1 else 0,
        avgTrackDurationSec = avgTrackDurationSec,
        nightSharePercent = nightSharePercent,
        replayLoyaltyPercent = replayLoyaltyPercent,
        immersionScorePercent = immersionScorePercent,
        vaultAutonomyPercent = vaultAutonomyPercent,
        cadenceConsistencyPercent = cadenceConsistencyPercent
    )
}
