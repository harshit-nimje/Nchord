package com.example.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.example.data.model.AudioSourceType
import com.example.data.remote.ResolvedStreamResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Streamed audio is kept on disk as it plays. A song that reaches its end is recorded here and
 * replays with no network. Oldest audio is dropped past [MAX_BYTES].
 */
@UnstableApi
object PlayCache {
    private const val MAX_BYTES = 1L shl 30
    const val LABEL = "PLAY CACHE"

    private var cache: SimpleCache? = null

    @Synchronized
    private fun cache(context: Context): SimpleCache = cache ?: SimpleCache(
        File(context.noBackupFilesDir, "play_cache"),
        LeastRecentlyUsedCacheEvictor(MAX_BYTES),
        StandaloneDatabaseProvider(context.applicationContext)
    ).also { cache = it }

    /** Different files must never share bytes, so the key names the exact file, not just the song. */
    private fun key(trackId: String, url: String): String {
        val uri = Uri.parse(url)
        return "$trackId|${uri.path}|${uri.getQueryParameter("itag")}|${uri.getQueryParameter("clen")}"
    }

    fun factory(context: Context, upstream: DataSource.Factory, trackId: String, url: String): CacheDataSource.Factory {
        val key = key(trackId, url)
        return CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setCacheKeyFactory { key }
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun complete(context: Context, key: String): Boolean {
        val length = ContentMetadata.getContentLength(cache(context).getContentMetadata(key))
        return length > 0L && cache(context).isCached(key, 0L, length)
    }

    private fun index(context: Context) = context.getSharedPreferences("play_cache", Context.MODE_PRIVATE)

    /** Call when a stream played to its end. Fetches only what seeking or a stream swap skipped. */
    suspend fun remember(
        context: Context,
        trackId: String,
        stream: ResolvedStreamResult,
        url: String,
        upstream: DataSource.Factory
    ) = withContext(Dispatchers.IO) {
        runCatching {
            val key = key(trackId, url)
            if (!complete(context, key)) {
                val spec = DataSpec.Builder().setUri(url).setKey(key).build()
                CacheWriter(factory(context, upstream, trackId, url).createDataSource(), spec, null, null).cache()
            }
            if (complete(context, key)) {
                val entry = JSONObject()
                    .put("url", url).put("codec", stream.codecLabel).put("kbps", stream.bitrateKbps)
                    .put("ms", stream.durationMs).put("hz", stream.sampleRateHz).put("bits", stream.bitDepth)
                index(context).edit().putString(trackId, entry.toString()).apply()
            }
        }
        Unit
    }

    /** The stored stream for [trackId], only if every byte of it is still on disk. */
    suspend fun lookup(context: Context, trackId: String): ResolvedStreamResult? = withContext(Dispatchers.IO) {
        runCatching {
            val entry = JSONObject(index(context).getString(trackId, null) ?: return@runCatching null)
            val url = entry.getString("url")
            if (!complete(context, key(trackId, url))) {
                forget(context, trackId)
                null
            } else ResolvedStreamResult(
                url = url,
                durationMs = entry.getLong("ms"),
                codecLabel = entry.getString("codec"),
                containerLabel = LABEL,
                bitrateKbps = entry.getInt("kbps"),
                sampleRateHz = entry.getInt("hz"),
                bitDepth = entry.getInt("bits"),
                sourceType = AudioSourceType.OPEN_AAC
            )
        }.getOrNull()
    }

    fun forget(context: Context, trackId: String) {
        index(context).edit().remove(trackId).apply()
    }
}
