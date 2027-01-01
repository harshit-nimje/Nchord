package com.example.domain

/** Why /v1/me failed, in words the listener can act on. Spotify sends JSON or plain text. */
fun spotifyProfileError(code: Int, body: String): String {
    val said = (Regex(""""message"\s*:\s*"([^"]*)"""").find(body)?.groupValues?.get(1) ?: body).trim().take(160)
    return when {
        code == 0 -> "Could not reach Spotify. Check your connection and try again."
        code == 403 && said.contains("premium", true) ->
            "Spotify requires the owner of your developer app to have Premium."
        code == 403 ->
            "Spotify blocked this account. In developer.spotify.com/dashboard open your app, " +
                "add this account's email under User Management, then connect again."
        code == 401 -> "Spotify rejected the sign-in. Connect again."
        code == 429 -> "Spotify is rate limiting. Wait a minute and try again."
        else -> "Spotify error $code" + if (said.isEmpty()) "" else ": $said"
    }
}
