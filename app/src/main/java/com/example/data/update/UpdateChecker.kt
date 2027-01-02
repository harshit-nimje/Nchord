package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.remote.NetworkModule
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

/** One GitHub release of NChord. */
data class UpdateInfo(
    val version: String,
    val notes: String,
    val apkUrl: String?,
    val pageUrl: String,
)

/**
 * Checks the NChord GitHub repo for a newer release, downloads its APK and hands it to
 * Android's package installer. Nothing installs silently: the system sheet always asks.
 */
object UpdateChecker {

    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/harshit-nimje/Nchord/releases/latest"

    /** The newest published release, or null when GitHub cannot be reached. */
    suspend fun latest(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url(LATEST_RELEASE_URL)
                .header("Accept", "application/vnd.github+json")
                .build()
            NetworkModule.okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val json = JSONObject(response.body?.string().orEmpty())
                val version = json.optString("tag_name").removePrefix("v").ifBlank { return@use null }
                var apkUrl: String? = null
                json.optJSONArray("assets")?.let { assets ->
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url")
                            break
                        }
                    }
                }
                UpdateInfo(
                    version = version,
                    notes = json.optString("body"),
                    apkUrl = apkUrl,
                    pageUrl = json.optString("html_url"),
                )
            }
        }.getOrNull()
    }

    /** True when [latest] is a newer version than [current] (3.0.10 beats 3.0.9). */
    fun isNewer(latest: String, current: String): Boolean {
        fun parts(v: String) = v.split('.', '-').mapNotNull { it.toIntOrNull() }
        val a = parts(latest)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** Downloads the release APK into the app cache; a finished file is reused. */
    suspend fun download(
        context: Context,
        info: UpdateInfo,
        onProgress: (done: Long, total: Long) -> Unit = { _, _ -> }
    ): File? = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: return@withContext null
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "nchord-${info.version}.apk")
            if (target.exists() && target.length() > 0L) return@runCatching target
            val part = File(dir, "${target.name}.part")
            NetworkModule.okHttpClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) error("HTTP ${response.code}")
                val body = response.body ?: error("Empty response")
                val total = body.contentLength() // -1 when the server doesn't say
                body.byteStream().use { input ->
                    part.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = 0L
                        var reported = 0L
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            output.write(buffer, 0, n)
                            done += n
                            // Every 256 KB is smooth enough without recomposing on each read.
                            if (done - reported >= 256 * 1024 || done == total) {
                                reported = done
                                onProgress(done, total)
                            }
                        }
                        check(total < 0 || done == total) { "Incomplete download" }
                    }
                }
            }
            check(part.renameTo(target)) { "Couldn't save the update" }
            target
        }.getOrNull()
    }

    /**
     * Opens Android's installer for [apk]. On Android 8+ the app also needs the
     * "install unknown apps" permission, so without it the user is sent to that screen.
     */
    fun install(context: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            runCatching {
                context.startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }
}
