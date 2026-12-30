package com.example.data.local

import android.content.Context
import com.example.data.model.SuggestedPlaylist
import com.example.data.model.TrackItem
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.io.File

/** Last Home screen, shown instantly on the next launch while fresh data loads. */
@JsonClass(generateAdapter = true)
data class HomeSnapshot(
    val savedAt: Long,
    val mixes: List<SuggestedPlaylist>,
    val featured: List<TrackItem>,
    val mood: List<TrackItem>
)

class HomeCache(context: Context) {
    private val file = File(context.filesDir, "home_snapshot.json")
    private val adapter = Moshi.Builder().build().adapter(HomeSnapshot::class.java)

    fun read(): HomeSnapshot? = runCatching { adapter.fromJson(file.readText()) }.getOrNull()

    fun write(snapshot: HomeSnapshot) {
        runCatching {
            val temp = File(file.path + ".tmp")
            temp.writeText(adapter.toJson(snapshot))
            temp.renameTo(file)
        }
    }
}
