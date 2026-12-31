package com.example.data.local

import android.content.Context
import com.example.domain.SwipeModel
import org.json.JSONArray
import org.json.JSONObject

object SwipeStore {
    fun attach(context: Context, m: SwipeModel = SwipeModel.shared) {
        val prefs = context.getSharedPreferences("swipe_model", Context.MODE_PRIVATE)
        runCatching {
            val o = JSONObject(prefs.getString("v1", null) ?: return@runCatching)
            listOf("long" to m.long, "phase" to m.phase).forEach { (name, map) ->
                val j = o.getJSONObject(name)
                j.keys().forEach { map[it] = j.getDouble(it).toFloat() }
            }
            val c = o.getJSONObject("count")
            c.keys().forEach { m.count[it] = c.getInt(it) }
            val s = o.getJSONArray("seen")
            repeat(s.length()) { m.seen.add(s.getString(it)) }
            m.updatedAt = o.getLong("at")
            m.confidence = o.optDouble("conf", 0.5).toFloat()
        }
        m.onChange = {
            val o = JSONObject().put("long", JSONObject(m.long as Map<*, *>))
                .put("phase", JSONObject(m.phase as Map<*, *>))
                .put("count", JSONObject(m.count as Map<*, *>))
                .put("seen", JSONArray(m.seen)).put("at", m.updatedAt).put("conf", m.confidence.toDouble())
            prefs.edit().putString("v1", o.toString()).apply()
        }
    }
}
