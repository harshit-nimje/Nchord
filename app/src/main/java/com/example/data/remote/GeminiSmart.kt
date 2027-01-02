package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/** Bring-your-own-key Gemini. Models are discovered at runtime, so retired names don't break it. */
object GeminiSmart {
    private const val ROOT = "https://generativelanguage.googleapis.com/v1beta"
    private val http = OkHttpClient()

    fun prefs(c: Context) = c.getSharedPreferences("gemini", Context.MODE_PRIVATE)
    fun key(c: Context) = prefs(c).getString("key", "").orEmpty()

    private fun call(key: String, url: String, body: String? = null): Pair<Int, String> {
        val b = Request.Builder().url(url).header("x-goog-api-key", key)
        body?.let { b.post(it.toRequestBody("application/json".toMediaType())) }
        return http.newCall(b.build()).execute().use { it.code to it.body?.string().orEmpty() }
    }

    private var cached: Pair<String, List<String>>? = null

    private fun models(key: String): List<String> {
        cached?.let { if (it.first == key) return it.second }
        val (code, text) = call(key, "$ROOT/models?pageSize=200")
        check(code == 200) { if (code in listOf(400, 401, 403)) "Gemini rejected this key" else "Gemini error $code" }
        val a = JSONObject(text).getJSONArray("models")
        val skip = Regex("image|tts|audio|live|embed|robot|computer")
        return (0 until a.length()).map { a.getJSONObject(it) }
            .filter { it.optString("supportedGenerationMethods").contains("generateContent") }
            .map { it.getString("name") }
            .filter { "gemini" in it && "flash" in it && !skip.containsMatchIn(it) }
            // Lite has the most free quota; then stable before preview, newest first.
            .sortedWith(compareBy<String> { "lite" !in it }.thenBy { "preview" in it }.thenByDescending { it })
            .also { cached = key to it }
    }

    suspend fun ask(key: String, prompt: String): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("responseMimeType", "application/json"))
            .toString()
        var last = 0
        for (m in models(key).take(4)) {
            val (code, text) = call(key, "$ROOT/$m:generateContent", body)
            last = code
            if (code != 200) continue
            val out = JSONObject(text).getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            return@withContext JSONObject(out)
        }
        error(if (last == 429) "Free limit reached. Try again later." else "No Gemini model answered ($last)")
    }
}
