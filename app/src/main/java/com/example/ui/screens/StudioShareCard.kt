package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.domain.StudioStats
import com.example.domain.spoken
import java.io.File

/** Draws the chosen range as a 1080x1920 story image and opens the share sheet. */
internal object StudioShareCard {
    fun share(context: Context, range: String, stats: StudioStats) {
        val bitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(0xFF000000.toInt())
        val dots = Paint().apply { color = 0x1FFFFFFF }
        for (x in 40..1040 step 40) for (y in 40..1880 step 40) canvas.drawCircle(x.toFloat(), y.toFloat(), 2f, dots)

        fun font(id: Int) = runCatching { ResourcesCompat.getFont(context, id) }.getOrNull() ?: Typeface.DEFAULT
        val display = font(R.font.nothing_font)
        val body = font(R.font.geist_regular)
        val bold = font(R.font.geist_semibold)
        fun text(value: String, x: Float, y: Float, size: Float, face: Typeface, colour: Int = -1) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face; color = colour }
            val fits = p.breakText(value, true, 1080f - x - 80f, null)
            canvas.drawText(if (fits < value.length) value.take(fits - 1) + "…" else value, x, y, p)
        }
        val red = 0xFFD71921.toInt()
        val grey = 0xFF9A9CA3.toInt()

        text("NCHORD", 80f, 150f, 52f, display, red)
        text(range, 80f, 220f, 38f, body, grey)
        text("${stats.ms / 60_000}", 80f, 470f, 220f, display)
        text("minutes of music", 80f, 545f, 44f, body, grey)

        val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 14f; strokeCap = Paint.Cap.ROUND }
        fun list(title: String, rows: List<com.example.domain.Ranked>, top: Float) {
            text(title, 80f, top, 46f, bold)
            val max = rows.maxOfOrNull { it.ms }?.coerceAtLeast(1) ?: 1
            rows.forEachIndexed { i, row ->
                val y = top + 85f + i * 96f
                text("${i + 1}", 80f, y, 40f, display, red)
                text(row.label, 150f, y, 40f, body)
                bar.color = 0xFF26282E.toInt()
                canvas.drawLine(150f, y + 28f, 1000f, y + 28f, bar)
                bar.color = if (i == 0) red else -1
                canvas.drawLine(150f, y + 28f, 150f + 850f * row.ms / max, y + 28f, bar)
            }
        }
        list("Top artists", stats.artists, 680f)
        list("Top songs", stats.tracks, 1260f)
        text("${stats.plays} plays · ${stats.artistCount} artists · ${spoken(stats.longestSittingMs)} longest sitting", 80f, 1850f, 34f, body, grey)

        val file = File(context.cacheDir, "share/nchord-studio.png").apply { parentFile?.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri("", uri)
        context.startActivity(Intent.createChooser(send, "Share your stats").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
}
