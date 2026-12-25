package com.example.domain

import java.text.Normalizer

private val latinAccents = Regex("[\\u0300-\\u036f]+")
private val nonWord = Regex("[^\\p{L}\\p{M}\\p{N}\\s]")

/** Lowercases and drops punctuation and Latin accents, keeping every script (Hindi, Japanese...). */
internal fun foldText(raw: String): String =
    Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        .replace(latinAccents, "")
        .replace(nonWord, " ")
