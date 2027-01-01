package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

/**
 * The listening data that should follow an account to a new phone, as one JSON document.
 * Downloads are left out: their files live only on the phone that made them.
 */
object CloudBackup {
    private val TABLES = listOf(
        "saved_tracks", "scrobble_history", "user_playlists", "playlist_tracks",
        "pinned_library_items", "recent_collections"
    )

    fun export(context: Context): String {
        val db = NothingChordDatabase.getInstance(context).openHelper.readableDatabase
        val root = JSONObject()
        TABLES.forEach { table ->
            val rows = JSONArray()
            db.query("SELECT * FROM $table").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) {
                        when (c.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_NULL -> Unit
                            android.database.Cursor.FIELD_TYPE_INTEGER -> row.put(c.getColumnName(i), c.getLong(i))
                            android.database.Cursor.FIELD_TYPE_FLOAT -> row.put(c.getColumnName(i), c.getDouble(i))
                            android.database.Cursor.FIELD_TYPE_BLOB ->
                                row.put(c.getColumnName(i), Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP))
                            else -> row.put(c.getColumnName(i), c.getString(i))
                        }
                    }
                    rows.put(row)
                }
            }
            root.put(table, rows)
        }
        context.getSharedPreferences("swipe_model", Context.MODE_PRIVATE)
            .getString("v1", null)?.let { root.put("swipe", it) }
        return root.toString()
    }

    /** Adds what this phone is missing; nothing already here is overwritten. */
    fun merge(context: Context, json: String) {
        val root = JSONObject(json)
        val room = NothingChordDatabase.getInstance(context)
        room.runInTransaction {
            val db = room.openHelper.writableDatabase
            TABLES.forEach { table ->
                val rows = root.optJSONArray(table) ?: return@forEach
                for (r in 0 until rows.length()) {
                    val row = rows.getJSONObject(r)
                    if (table == "scrobble_history") {
                        // Row ids differ per phone, so a play is identified by song and time.
                        row.remove("scrobbleId")
                        val seen = db.query(
                            "SELECT 1 FROM scrobble_history WHERE trackId = ? AND playedAt = ?",
                            arrayOf<Any?>(row.optString("trackId"), row.optLong("playedAt"))
                        ).use { it.moveToFirst() }
                        if (seen) continue
                    }
                    val values = ContentValues()
                    row.keys().forEach { key ->
                        when (val v = row.get(key)) {
                            is Int -> values.put(key, v.toLong())
                            is Long -> values.put(key, v)
                            is Double -> values.put(key, v)
                            else -> values.put(key, v.toString())
                        }
                    }
                    db.insert(table, SQLiteDatabase.CONFLICT_IGNORE, values)
                }
            }
        }
        val swipe = context.getSharedPreferences("swipe_model", Context.MODE_PRIVATE)
        val saved = root.optString("swipe")
        if (saved.isNotBlank() && !swipe.contains("v1")) {
            swipe.edit().putString("v1", saved).commit()
            SwipeStore.attach(context)
        }
    }
}
