package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioQualityTier
import com.example.data.model.DisplayRefreshPolicy
import com.example.data.model.GlyphSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.nothingDataStore by preferencesDataStore(name = "nothing_chord_prefs")

class NothingPreferencesStore(private val context: Context) {

    private object Keys {
        val FAVORITE_ARTISTS = stringPreferencesKey("favorite_artists")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val YTM_ENGINE_ENABLED = booleanPreferencesKey("ytm_engine_enabled")
        val CUSTOM_PIPED_INSTANCE = stringPreferencesKey("custom_piped_instance")
        val USER_SPOTIFY_CLIENT_ID = stringPreferencesKey("user_spotify_client_id")
        val YTM_CONNECTED_PLAYLIST_URL = stringPreferencesKey("ytm_connected_playlist_url")

        val AUDIO_QUALITY_TIER = stringPreferencesKey("audio_quality_tier")
        val MOBILE_AUDIO_QUALITY_TIER = stringPreferencesKey("mobile_audio_quality_tier")
        val BIT_PERFECT_USB_DAC = booleanPreferencesKey("bit_perfect_usb_dac")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")

        val OLED_DARK_MODE = booleanPreferencesKey("oled_dark_mode")
        val GLYPH_REACTIVE = booleanPreferencesKey("glyph_reactive_leds")
        val AUTOMIX_ENABLED = booleanPreferencesKey("automix_enabled")
        val AUTOMIX_CROSSFADE_SEC = androidx.datastore.preferences.core.intPreferencesKey("automix_crossfade_sec")
        val TACTILE_HAPTICS = booleanPreferencesKey("tactile_haptics")
        val HIDE_UNPLAYABLE_SONGS = booleanPreferencesKey("hide_unplayable_songs")
        val DISPLAY_REFRESH_POLICY = stringPreferencesKey("display_refresh_policy")
        val PLAYER_THEME = stringPreferencesKey("player_theme_mode")
        val KARAOKE_SING_ENABLED = booleanPreferencesKey("karaoke_sing_enabled")
        val ENDLESS_FLOW_ENABLED = booleanPreferencesKey("endless_flow_enabled")
        val SPATIAL_ENABLED = booleanPreferencesKey("spatial_enabled")
        val LOUDNESS_ENABLED = booleanPreferencesKey("loudness_enabled")
        val SWIPE_RIGHT_ADDS_TO_LIKED = booleanPreferencesKey("swipe_right_adds_to_liked")
        val DOWNLOAD_LIKED = booleanPreferencesKey("download_liked")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality_tier")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_BANDS = stringPreferencesKey("eq_bands_csv")
        val UNPLAYABLE_TRACK_IDS = stringPreferencesKey("unplayable_track_ids_csv")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val FLOW_SHUFFLE = booleanPreferencesKey("flow_shuffle")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LIBRARY_ORDER = stringPreferencesKey("library_order")
        val LIBRARY_HIDDEN = stringPreferencesKey("library_hidden")
        val PLAYLIST_OVERRIDES = stringPreferencesKey("playlist_overrides_json")
        val SPOTIFY_LIKES_SYNCED = stringPreferencesKey("spotify_likes_synced")
        val HIDDEN_HOME_PLAYLIST_KEYS = stringPreferencesKey("hidden_home_playlist_keys_csv")

        val PKCE_VERIFIER = stringPreferencesKey("spotify_pkce_verifier")
        val PKCE_STATE = stringPreferencesKey("spotify_pkce_state")
        val SPOTIFY_ACCESS_TOKEN = stringPreferencesKey("spotify_access_token")
        val SPOTIFY_REFRESH_TOKEN = stringPreferencesKey("spotify_refresh_token")
        val SPOTIFY_EXPIRES_AT = longPreferencesKey("spotify_expires_at")

        val SCROBBLER_PROVIDER = stringPreferencesKey("scrobbler_provider")
        val LASTFM_USERNAME = stringPreferencesKey("lastfm_username")
        val LASTFM_SESSION_KEY = stringPreferencesKey("lastfm_session_key")
        val LISTENBRAINZ_USERNAME = stringPreferencesKey("listenbrainz_username")
        val LISTENBRAINZ_TOKEN = stringPreferencesKey("listenbrainz_token")
    }

    data class StoredScrobblerCreds(
        val provider: String = "LASTFM",
        val lastFmUsername: String = "",
        val lastFmSessionKey: String = "",
        val listenBrainzUsername: String = "",
        val listenBrainzToken: String = ""
    )

    val scrobblerCredsFlow: Flow<StoredScrobblerCreds> = context.nothingDataStore.data.map { prefs ->
        StoredScrobblerCreds(
            provider = prefs[Keys.SCROBBLER_PROVIDER] ?: "LASTFM",
            lastFmUsername = prefs[Keys.LASTFM_USERNAME] ?: "",
            lastFmSessionKey = prefs[Keys.LASTFM_SESSION_KEY] ?: "",
            listenBrainzUsername = prefs[Keys.LISTENBRAINZ_USERNAME] ?: "",
            listenBrainzToken = prefs[Keys.LISTENBRAINZ_TOKEN] ?: ""
        )
    }

    val glyphSettingsFlow: Flow<GlyphSettings> = context.nothingDataStore.data.map { prefs ->
        GlyphSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            favoriteArtists = prefs[Keys.FAVORITE_ARTISTS].orEmpty().split("\n").filter { it.isNotBlank() },
            ytmEngineEnabled = prefs[Keys.YTM_ENGINE_ENABLED] ?: true,
            customPipedInstance = prefs[Keys.CUSTOM_PIPED_INSTANCE] ?: "https://pipedapi.kavin.rocks",
            userSpotifyClientId = prefs[Keys.USER_SPOTIFY_CLIENT_ID] ?: "",
            ytmConnectedPlaylistUrl = prefs[Keys.YTM_CONNECTED_PLAYLIST_URL] ?: "",
            audioQualityTier = AudioQualityTier.fromId(prefs[Keys.AUDIO_QUALITY_TIER]),
            mobileAudioQualityTier = AudioQualityTier.fromId(
                prefs[Keys.MOBILE_AUDIO_QUALITY_TIER] ?: AudioQualityTier.STUDIO_320.id
            ),
            bitPerfectUsbDac = prefs[Keys.BIT_PERFECT_USB_DAC] ?: true,
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            oledDarkMode = prefs[Keys.OLED_DARK_MODE] ?: true,
            glyphReactiveLeds = prefs[Keys.GLYPH_REACTIVE] ?: true,
            automixEnabled = prefs[Keys.AUTOMIX_ENABLED] ?: true,
            automixCrossfadeDurationSec = (prefs[Keys.AUTOMIX_CROSSFADE_SEC] ?: 4).coerceIn(0, 12),
            tactileHaptics = prefs[Keys.TACTILE_HAPTICS] ?: true,
            hideUnplayableSongs = prefs[Keys.HIDE_UNPLAYABLE_SONGS] ?: false,
            displayRefreshPolicy = DisplayRefreshPolicy.fromId(prefs[Keys.DISPLAY_REFRESH_POLICY]),
            playerTheme = com.example.data.model.PlayerThemeMode.fromId(prefs[Keys.PLAYER_THEME]),
            karaokeSingEnabled = prefs[Keys.KARAOKE_SING_ENABLED] ?: false,
            endlessFlowEnabled = prefs[Keys.ENDLESS_FLOW_ENABLED] ?: false,
            spatialEnabled = prefs[Keys.SPATIAL_ENABLED] ?: false,
            loudnessEnabled = prefs[Keys.LOUDNESS_ENABLED] ?: false,
            swipeRightAddsToLiked = prefs[Keys.SWIPE_RIGHT_ADDS_TO_LIKED] ?: true,
            downloadLiked = prefs[Keys.DOWNLOAD_LIKED] ?: false,
            // Until picked, downloads follow the Wi-Fi streaming choice, as they always did.
            downloadQualityTier = AudioQualityTier.fromId(
                prefs[Keys.DOWNLOAD_QUALITY] ?: prefs[Keys.AUDIO_QUALITY_TIER]
            ),
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            flowShuffle = prefs[Keys.FLOW_SHUFFLE] ?: false,
            repeatMode = runCatching {
                com.example.data.model.RepeatModeState.valueOf(prefs[Keys.REPEAT_MODE] ?: "OFF")
            }.getOrDefault(com.example.data.model.RepeatModeState.OFF)
        )
    }

    val eqEnabledFlow: Flow<Boolean> = context.nothingDataStore.data.map { prefs ->
        prefs[Keys.EQ_ENABLED] ?: false
    }

    /** Seven manual bands in dB; a missing or short row reads as flat. */
    val eqBandsFlow: Flow<List<Float>> = context.nothingDataStore.data.map { prefs ->
        val parts = prefs[Keys.EQ_BANDS].orEmpty().split(',').mapNotNull { it.trim().toFloatOrNull() }
        List(7) { parts.getOrElse(it) { 0f }.coerceIn(-12f, 12f) }
    }

    val unplayableTrackIdsFlow: Flow<Set<String>> = context.nothingDataStore.data.map { prefs ->
        val raw = prefs[Keys.UNPLAYABLE_TRACK_IDS].orEmpty()
        if (raw.isBlank()) {
            emptySet()
        } else {
            raw.split('|').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    val hiddenHomePlaylistKeysFlow: Flow<Set<String>> = context.nothingDataStore.data.map { prefs ->
        val raw = prefs[Keys.HIDDEN_HOME_PLAYLIST_KEYS].orEmpty()
        if (raw.isBlank()) {
            emptySet()
        } else {
            raw.split('|').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        }
    }

    val spotifyAccessTokenFlow: Flow<String?> = context.nothingDataStore.data.map { prefs ->
        prefs[Keys.SPOTIFY_ACCESS_TOKEN]
    }

    suspend fun setFavoriteArtists(artists: List<String>) {
        context.nothingDataStore.edit { it[Keys.FAVORITE_ARTISTS] = artists.joinToString("\n") }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.nothingDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setYtmEngineEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.YTM_ENGINE_ENABLED] = enabled }
    }

    suspend fun setCustomPipedInstance(url: String) {
        val clean = url.trim().trimEnd('/')
        if (clean.isNotEmpty()) {
            context.nothingDataStore.edit { it[Keys.CUSTOM_PIPED_INSTANCE] = clean }
        }
    }

    suspend fun setUserSpotifyClientId(clientId: String) {
        context.nothingDataStore.edit { it[Keys.USER_SPOTIFY_CLIENT_ID] = clientId.trim() }
    }

    suspend fun getUserSpotifyClientId(): String {
        return context.nothingDataStore.data.first()[Keys.USER_SPOTIFY_CLIENT_ID]?.trim().orEmpty()
    }

    suspend fun setYtmConnectedPlaylistUrl(url: String) {
        context.nothingDataStore.edit { it[Keys.YTM_CONNECTED_PLAYLIST_URL] = url.trim() }
    }

    suspend fun setAudioQualityTier(tier: AudioQualityTier) {
        context.nothingDataStore.edit { it[Keys.AUDIO_QUALITY_TIER] = tier.id }
    }

    suspend fun setMobileAudioQualityTier(tier: AudioQualityTier) {
        context.nothingDataStore.edit { it[Keys.MOBILE_AUDIO_QUALITY_TIER] = tier.id }
    }

    suspend fun setBitPerfectUsbDac(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.BIT_PERFECT_USB_DAC] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.nothingDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setOledDarkMode(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.OLED_DARK_MODE] = enabled }
    }

    suspend fun setGlyphReactive(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.GLYPH_REACTIVE] = enabled }
    }

    suspend fun setAutomixEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.AUTOMIX_ENABLED] = enabled }
    }

    suspend fun setAutomixCrossfadeDuration(sec: Int) {
        context.nothingDataStore.edit { it[Keys.AUTOMIX_CROSSFADE_SEC] = sec.coerceIn(0, 12) }
    }

    suspend fun setPlayerTheme(theme: com.example.data.model.PlayerThemeMode) {
        context.nothingDataStore.edit { it[Keys.PLAYER_THEME] = theme.id }
    }

    suspend fun setKaraokeSingEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.KARAOKE_SING_ENABLED] = enabled }
    }

    suspend fun setEndlessFlowEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.ENDLESS_FLOW_ENABLED] = enabled }
    }

    suspend fun setSpatialEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.SPATIAL_ENABLED] = enabled }
    }

    suspend fun setLoudnessEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.LOUDNESS_ENABLED] = enabled }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setFlowShuffle(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.FLOW_SHUFFLE] = enabled }
    }

    suspend fun setRepeatMode(mode: com.example.data.model.RepeatModeState) {
        context.nothingDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setSwipeRightAddsToLiked(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.SWIPE_RIGHT_ADDS_TO_LIKED] = enabled }
    }

    suspend fun setDownloadLiked(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.DOWNLOAD_LIKED] = enabled }
    }

    suspend fun setDownloadQualityTier(tier: AudioQualityTier) {
        context.nothingDataStore.edit { it[Keys.DOWNLOAD_QUALITY] = tier.id }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqBands(bandsDb: List<Float>) {
        context.nothingDataStore.edit {
            it[Keys.EQ_BANDS] = bandsDb.joinToString(",") { band -> band.coerceIn(-12f, 12f).toString() }
        }
    }

    suspend fun setTactileHaptics(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.TACTILE_HAPTICS] = enabled }
    }

    suspend fun setHideUnplayableSongs(enabled: Boolean) {
        context.nothingDataStore.edit { it[Keys.HIDE_UNPLAYABLE_SONGS] = enabled }
    }

    suspend fun setDisplayRefreshPolicy(policy: DisplayRefreshPolicy) {
        context.nothingDataStore.edit { it[Keys.DISPLAY_REFRESH_POLICY] = policy.id }
    }

    // NChord-only playlist arrangement: order, removals and renames. Never sent to Spotify.
    val libraryOrderFlow: Flow<List<String>> = context.nothingDataStore.data.map { prefs ->
        prefs[Keys.LIBRARY_ORDER].orEmpty().split('\n').filter { it.isNotBlank() }
    }

    val libraryHiddenFlow: Flow<Set<String>> = context.nothingDataStore.data.map { prefs ->
        prefs[Keys.LIBRARY_HIDDEN].orEmpty().split('\n').filter { it.isNotBlank() }.toSet()
    }

    val playlistOverridesFlow: Flow<Map<String, Pair<String, String>>> = context.nothingDataStore.data.map { prefs ->
        parseOverrides(prefs[Keys.PLAYLIST_OVERRIDES])
    }

    private fun parseOverrides(raw: String?): Map<String, Pair<String, String>> = runCatching {
        val json = org.json.JSONObject(raw ?: "{}")
        json.keys().asSequence().associateWith { key ->
            val entry = json.getJSONArray(key)
            entry.getString(0) to entry.getString(1)
        }
    }.getOrDefault(emptyMap())

    suspend fun setLibraryOrder(keys: List<String>) {
        context.nothingDataStore.edit { it[Keys.LIBRARY_ORDER] = keys.joinToString("\n") }
    }

    suspend fun setLibraryHidden(keys: Set<String>) {
        context.nothingDataStore.edit { it[Keys.LIBRARY_HIDDEN] = keys.joinToString("\n") }
    }

    suspend fun setPlaylistOverride(key: String, name: String, description: String) {
        context.nothingDataStore.edit { prefs ->
            val json = org.json.JSONObject(prefs[Keys.PLAYLIST_OVERRIDES] ?: "{}")
            json.put(key, org.json.JSONArray().put(name).put(description))
            prefs[Keys.PLAYLIST_OVERRIDES] = json.toString()
        }
    }

    /** What NChord and Spotify agreed was liked at the last sync, one "id<TAB>songKey" per line. */
    suspend fun syncedLikes(): List<com.example.domain.LikeRef> =
        context.nothingDataStore.data.first()[Keys.SPOTIFY_LIKES_SYNCED].orEmpty()
            .split('\n')
            .mapNotNull { line ->
                val (id, key) = line.split('\t', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
                com.example.domain.LikeRef(id, key)
            }

    suspend fun setSyncedLikes(likes: List<com.example.domain.LikeRef>) {
        context.nothingDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_LIKES_SYNCED] = likes.distinct().joinToString("\n") { "${it.spotifyId}\t${it.key}" }
        }
    }

    suspend fun clearAllUnplayable() {
        context.nothingDataStore.edit { it.remove(Keys.UNPLAYABLE_TRACK_IDS) }
    }

    suspend fun markTrackUnplayable(trackId: String) {
        val clean = trackId.trim()
        if (clean.isEmpty()) return
        context.nothingDataStore.edit { prefs ->
            val existing = prefs[Keys.UNPLAYABLE_TRACK_IDS]
                .orEmpty()
                .split('|')
                .filter { it.isNotBlank() && it != clean }
            val updated = (listOf(clean) + existing).take(300)
            prefs[Keys.UNPLAYABLE_TRACK_IDS] = updated.joinToString("|")
        }
    }

    suspend fun clearTrackUnplayable(trackId: String) {
        val clean = trackId.trim()
        if (clean.isEmpty()) return
        context.nothingDataStore.edit { prefs ->
            val current = prefs[Keys.UNPLAYABLE_TRACK_IDS].orEmpty()
            if (current.isBlank()) return@edit
            val filtered = current.split('|').filter { it.isNotBlank() && it != clean }
            prefs[Keys.UNPLAYABLE_TRACK_IDS] = filtered.joinToString("|")
        }
    }

    suspend fun hideHomePlaylistKeys(keys: Collection<String>) {
        val normalized = keys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        if (normalized.isEmpty()) return
        context.nothingDataStore.edit { prefs ->
            val existing = prefs[Keys.HIDDEN_HOME_PLAYLIST_KEYS]
                .orEmpty()
                .split('|')
                .map { it.trim() }
                .filter { it.isNotEmpty() && it !in normalized }
            val updated = (normalized + existing).take(400)
            prefs[Keys.HIDDEN_HOME_PLAYLIST_KEYS] = updated.joinToString("|")
        }
    }

    suspend fun clearHiddenHomePlaylistKeys() {
        context.nothingDataStore.edit { prefs ->
            prefs.remove(Keys.HIDDEN_HOME_PLAYLIST_KEYS)
        }
    }

    suspend fun savePkceHandshake(verifier: String, state: String) {
        context.nothingDataStore.edit { prefs ->
            prefs[Keys.PKCE_VERIFIER] = verifier
            prefs[Keys.PKCE_STATE] = state
        }
    }

    suspend fun consumePkceHandshake(): Pair<String?, String?> {
        var verifier: String? = null
        var state: String? = null
        context.nothingDataStore.edit { prefs ->
            verifier = prefs[Keys.PKCE_VERIFIER]
            state = prefs[Keys.PKCE_STATE]
            prefs.remove(Keys.PKCE_VERIFIER)
            prefs.remove(Keys.PKCE_STATE)
        }
        return verifier to state
    }

    suspend fun clearPkceHandshake() {
        context.nothingDataStore.edit { prefs ->
            prefs.remove(Keys.PKCE_VERIFIER)
            prefs.remove(Keys.PKCE_STATE)
        }
    }

    suspend fun saveSpotifyTokens(accessToken: String, refreshToken: String?, expiresInSec: Long) {
        val expiresAt = System.currentTimeMillis() + (expiresInSec * 1000L) - 60_000L
        context.nothingDataStore.edit { prefs ->
            prefs[Keys.SPOTIFY_ACCESS_TOKEN] = accessToken
            if (!refreshToken.isNullOrBlank()) {
                prefs[Keys.SPOTIFY_REFRESH_TOKEN] = refreshToken
            }
            prefs[Keys.SPOTIFY_EXPIRES_AT] = expiresAt
        }
    }

    suspend fun getSpotifyTokenTuple(): Triple<String?, String?, Long> {
        val prefs = context.nothingDataStore.data.first()
        return Triple(
            prefs[Keys.SPOTIFY_ACCESS_TOKEN],
            prefs[Keys.SPOTIFY_REFRESH_TOKEN],
            prefs[Keys.SPOTIFY_EXPIRES_AT] ?: 0L
        )
    }

    suspend fun clearSpotifySession() {
        context.nothingDataStore.edit { prefs ->
            // A different account must not inherit removals from this one.
            prefs.remove(Keys.SPOTIFY_LIKES_SYNCED)
            prefs.remove(Keys.SPOTIFY_ACCESS_TOKEN)
            prefs.remove(Keys.SPOTIFY_REFRESH_TOKEN)
            prefs.remove(Keys.SPOTIFY_EXPIRES_AT)
            prefs.remove(Keys.PKCE_VERIFIER)
            prefs.remove(Keys.PKCE_STATE)
        }
    }

    suspend fun saveLastFmCredentials(username: String, sessionKey: String) {
        context.nothingDataStore.edit { prefs ->
            prefs[Keys.SCROBBLER_PROVIDER] = "LASTFM"
            prefs[Keys.LASTFM_USERNAME] = username.trim()
            prefs[Keys.LASTFM_SESSION_KEY] = sessionKey.trim()
        }
    }

    suspend fun saveListenBrainzCredentials(username: String, token: String) {
        context.nothingDataStore.edit { prefs ->
            prefs[Keys.SCROBBLER_PROVIDER] = "LISTENBRAINZ"
            prefs[Keys.LISTENBRAINZ_USERNAME] = username.trim()
            prefs[Keys.LISTENBRAINZ_TOKEN] = token.trim()
        }
    }

    suspend fun getScrobblerCreds(): StoredScrobblerCreds {
        return scrobblerCredsFlow.first()
    }

    suspend fun clearScrobblerSession() {
        context.nothingDataStore.edit { prefs ->
            prefs.remove(Keys.LASTFM_USERNAME)
            prefs.remove(Keys.LASTFM_SESSION_KEY)
            prefs.remove(Keys.LISTENBRAINZ_USERNAME)
            prefs.remove(Keys.LISTENBRAINZ_TOKEN)
        }
    }
}
