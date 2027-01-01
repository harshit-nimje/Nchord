package com.example.domain

private val NOISE = Regex("""\s*[\(\[][^)\]]*\b(feat|ft|official|from|remaster(ed)?)\b[^)\]]*[\)\]]""", RegexOption.IGNORE_CASE)
private val JOIN = Regex("""[,&]|\s(feat|ft)\.?\s""", RegexOption.IGNORE_CASE)

fun artistNames(artist: String): List<String> = artist.split(JOIN).map { it.trim().lowercase() }

/** One key per song across sources. Remix/live stay distinct. */
fun songKey(title: String, artist: String): String =
    title.replace(NOISE, "").lowercase().filter { it.isLetterOrDigit() } + "|" +
        artistNames(artist).first().filter { it.isLetterOrDigit() }
