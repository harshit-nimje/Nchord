package com.example.ui.screens

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.data.remote.PlaybackSources
import com.example.R
import com.example.data.model.AudioQualityTier
import com.example.data.model.DisplayRefreshPolicy
import com.example.data.model.GlyphSettings
import com.example.data.model.ScrobblerConfigAndState
import com.example.data.model.SpotifyPlaylistSummary
import com.example.data.remote.NetworkModule
import com.example.ui.NothingUiState
import com.example.ui.components.ImportPlaylistUrlDialog
import com.example.ui.components.LocalPeakDisplayRefreshHz

@Composable
@Suppress("UNUSED_PARAMETER")
fun SourcesAndGlyphScreen(
    uiState: NothingUiState,
    settings: GlyphSettings,
    scrobblerState: ScrobblerConfigAndState = ScrobblerConfigAndState(),
    totalScrobbles: Int,
    totalStreamedMs: Long,
    savedCount: Int,
    onSaveClientId: (String) -> Unit,
    onConnectSpotify: (String) -> Unit,
    onOpenSpotifyDashboard: () -> Unit,
    onSyncSpotify: () -> Unit,
    onDisconnectSpotify: () -> Unit,
    onConnectLastFm: (String, String) -> Unit = { _, _ -> },
    onConnectListenBrainz: (String, String) -> Unit = { _, _ -> },
    onSyncScrobblerNow: () -> Unit = {},
    onDisconnectScrobbler: () -> Unit = {},
    onOpenPlaylist: (SpotifyPlaylistSummary) -> Unit = {},
    onOpenArtist: (String) -> Unit,
    onRemoteAction: (String) -> Unit,
    onSelectAudioQuality: (AudioQualityTier) -> Unit,
    onOpenSystemEqualizer: () -> Unit,
    onImportPlaylistUrl: (String) -> Unit,
    onToggleYtmEngine: (Boolean) -> Unit,
    onUpdatePipedInstance: (String) -> Unit,
    onToggleOled: (Boolean) -> Unit,
    onToggleGlyphReactive: (Boolean) -> Unit,
    onToggleAutomix: (Boolean) -> Unit,
    onToggleHideUnplayable: (Boolean) -> Unit = {},
    onSelectDisplayRefreshPolicy: (DisplayRefreshPolicy) -> Unit = {},
    onSelectPlayerTheme: (com.example.data.model.PlayerThemeMode) -> Unit = {},
    onToggleKaraokeSing: (Boolean) -> Unit = {},
    onToggleEndlessFlow: (Boolean) -> Unit = {},
    onToggleSpatial: (Boolean) -> Unit = {},
    onToggleLoudness: (Boolean) -> Unit = {},
    onToggleSwipeRightAddsToLiked: (Boolean) -> Unit = {},
    onChangeAutomixCrossfade: (Int) -> Unit = {},
    onToggleHaptics: (Boolean) -> Unit,
    onReopenOnboarding: () -> Unit,
    updateStatus: String? = null,
    onCheckForUpdate: () -> Unit = {},
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    onPlaybackSourceChanged: (Boolean) -> Unit = {},
    onToggleDownloadLiked: (Boolean) -> Unit = {},
    onSelectDownloadQuality: (AudioQualityTier) -> Unit = {}
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var spotifyOnly by remember { mutableStateOf(PlaybackSources.spotifyOnly) }
    var showImportUrlDialog by remember { mutableStateOf(false) }
    var showScrobblerSheet by remember { mutableStateOf(false) }

    if (showImportUrlDialog) {
        ImportPlaylistUrlDialog(
            onDismiss = { showImportUrlDialog = false },
            onImportUrl = onImportPlaylistUrl
        )
    }

    if (showScrobblerSheet) {
        ScrobblerConnectionSheet(
            scrobblerState = scrobblerState,
            onDismiss = { showScrobblerSheet = false },
            onConnectLastFm = { user, pass ->
                onConnectLastFm(user, pass)
                showScrobblerSheet = false
            },
            onConnectListenBrainz = { user, token ->
                onConnectListenBrainz(user, token)
                showScrobblerSheet = false
            },
            onDisconnect = {
                onDisconnectScrobbler()
                showScrobblerSheet = false
            }
        )
    }

    // Swipe sideways to change page: the new one pushes in, the old one drifts back and fades.
    val swipeThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
    AnimatedContent(
        targetState = tab,
        transitionSpec = {
            val dir = if (targetState > initialState) 1 else -1
            val slide = tween<androidx.compose.ui.unit.IntOffset>(320, easing = com.example.ui.theme.SoftEase)
            (slideInHorizontally(slide) { dir * it } + fadeIn(tween(220))) togetherWith
                (slideOutHorizontally(slide) { -dir * it / 4 } + fadeOut(tween(220))) using
                SizeTransform(clip = false)
        },
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        total += amount
                    },
                    onDragEnd = {
                        if (total <= -swipeThreshold && tab < 2) tab++
                        else if (total >= swipeThreshold && tab > 0) tab--
                    }
                )
            },
        label = "settings_page"
    ) { page ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("sources_hub_list"),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 8.dp, bottom = 192.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                                .testTag("account_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item(key = "tabs") {
                SegmentedControl(
                    options = listOf("Playback", "Accounts", "App"),
                    selected = tab,
                    onSelect = { tab = it },
                    tag = { "settings_tab_$it" }
                )
            }

            when (page) {
                0 -> {
                    item(key = "source") {
                        SettingsSection("Play music from") {
                            PlaybackSourcePicker(
                                spotifyOnly = spotifyOnly,
                                spotifyConnected = uiState.spotifyProfile.isConnected,
                                onSelect = {
                                    spotifyOnly = it
                                    PlaybackSources.spotifyOnly = it
                                    onPlaybackSourceChanged(it)
                                },
                                onConnect = { tab = 1 }
                            )
                        }
                    }

                    // Quality and add-ons mean nothing while Spotify does the streaming.
                    if (!spotifyOnly) {
                        item(key = "quality") {
                            SettingsSection("Streaming quality") {
                                AudioQualityTier.entries.reversed().forEach { tier ->
                                    ChoiceRow(
                                        title = tier.title,
                                        subtitle = tier.bitrateSummary,
                                        selected = settings.audioQualityTier == tier,
                                        onClick = { onSelectAudioQuality(tier) },
                                        tag = "audio_tier_${tier.name}"
                                    )
                                }
                                val context = androidx.compose.ui.platform.LocalContext.current
                                val output = com.example.audio.OutputCapability.current(context)
                                if (settings.audioQualityTier == AudioQualityTier.LOSSLESS_LDAC) {
                                    val note = if (!output.lossless) {
                                        "${output.label} can't carry more than 320 kbps — lossless is skipped until the output changes"
                                    } else {
                                        com.example.data.remote.PlaybackSources.losslessStatus()
                                    }
                                    Text(
                                        text = note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (!spotifyOnly) {
                        item(key = "downloads") {
                            SettingsSection("Downloads") {
                                ToggleRow("Download if liked", "Liking a song also saves it for offline", settings.downloadLiked, onToggleDownloadLiked, "switch_download_liked")
                                Text(
                                    text = "Download quality",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AudioQualityTier.entries.reversed().forEach { tier ->
                                    ChoiceRow(
                                        title = tier.title,
                                        subtitle = tier.bitrateSummary,
                                        selected = settings.downloadQualityTier == tier,
                                        onClick = { onSelectDownloadQuality(tier) },
                                        tag = "download_tier_${tier.name}"
                                    )
                                }
                            }
                        }
                    }

                    item(key = "listening") {
                        SettingsSection("Listening") {
                            ToggleRow(
                                title = "Autoplay",
                                subtitle = "Keeps playing similar songs when the queue ends",
                                checked = settings.automixEnabled || settings.endlessFlowEnabled,
                                onCheckedChange = {
                                    onToggleAutomix(it)
                                    if (!it) onToggleEndlessFlow(false)
                                },
                                tag = "switch_automix"
                            )
                            if (settings.automixEnabled) {
                                val fades = listOf(0, 2, 4, 6, 8, 12)
                                Text(
                                    text = "Crossfade",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SegmentedControl(
                                    options = fades.map { if (it == 0) "Off" else "${it}s" },
                                    selected = fades.indexOf(settings.automixCrossfadeDurationSec),
                                    onSelect = { onChangeAutomixCrossfade(fades[it]) },
                                    tag = { "crossfade_${fades[it]}" }
                                )
                            }
                            ToggleRow("Loudness normalisation", "Evens out volume between songs", settings.loudnessEnabled, onToggleLoudness, "switch_loudness")
                            ToggleRow("Spatial audio", "Wider stage for headphones. Not Dolby Atmos, not on Spotify", settings.spatialEnabled, onToggleSpatial, "switch_spatial")
                            ToggleRow("Like on swipe right", "Also adds the song to Liked", settings.swipeRightAddsToLiked, onToggleSwipeRightAddsToLiked, "switch_swipe_right_liked")
                            ToggleRow("Hide unplayable songs", "Instead of dimming them", settings.hideUnplayableSongs, onToggleHideUnplayable, "switch_hide_unplayable")
                            NavRow(
                                title = "Equalizer",
                                subtitle = "Opens your phone's sound settings",
                                action = "Open",
                                onClick = onOpenSystemEqualizer,
                                tag = "open_system_equalizer_button"
                            )
                        }
                    }

                    if (!spotifyOnly) {
                        item(key = "advanced") {
                            AdvancedSources(
                                relay = settings.customPipedInstance,
                                onSaveRelay = onUpdatePipedInstance
                            )
                        }
                    }
                }

                1 -> {
                    item(key = "google") {
                        SettingsSection("YouTube & backup") {
                            androidx.compose.runtime.CompositionLocalProvider(
                                androidx.compose.material3.LocalContentColor provides androidx.compose.material3.MaterialTheme.colorScheme.onBackground
                            ) { com.example.ui.components.GoogleAccountCard() }
                        }
                    }
                    item(key = "spotify") {
                        SettingsSection("Spotify") {
                            uiState.spotifyStatusBanner?.takeIf { it.isNotBlank() }?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (uiState.spotifyProfile.isConnected) {
                                ConnectedSpotify(uiState, onSyncSpotify, onDisconnectSpotify)
                            } else {
                                SpotifySetup(
                                    savedClientId = settings.userSpotifyClientId,
                                    loading = uiState.isSpotifyLoading,
                                    onSaveClientId = onSaveClientId,
                                    onConnect = onConnectSpotify,
                                    onOpenDashboard = onOpenSpotifyDashboard
                                )
                            }
                        }
                    }

                    item(key = "gemini") {
                        SettingsSection("Smart search") { GeminiKeyCard() }
                    }

                    item(key = "scrobbling") {
                        SettingsSection("Scrobbling") {
                            val linked = scrobblerState.lastFmConnected || scrobblerState.listenBrainzConnected
                            NavRow(
                                title = when {
                                    scrobblerState.lastFmConnected -> "Last.fm · @${scrobblerState.lastFmUsername}"
                                    scrobblerState.listenBrainzConnected -> "ListenBrainz · @${scrobblerState.listenBrainzUsername}"
                                    else -> "Last.fm or ListenBrainz"
                                },
                                subtitle = if (linked) {
                                    "${scrobblerState.remotePlayCount} scrobbles · ${scrobblerState.pendingOfflineScrobbles} waiting to send"
                                } else {
                                    "Keep a record of what you play"
                                },
                                action = if (linked) "Manage" else "Connect",
                                onClick = { showScrobblerSheet = true },
                                tag = "studio_open_scrobbler_button"
                            )
                            if (linked) {
                                NavRow("Sync now", "Send anything still waiting", "Sync", onSyncScrobblerNow, "studio_scrobbler_sync_button")
                            }
                        }
                    }

                    item(key = "library") {
                        SettingsSection("Library") {
                            NavRow(
                                title = "Import a playlist",
                                subtitle = settings.ytmConnectedPlaylistUrl.ifBlank { "From a YouTube Music or Spotify link" },
                                action = "Import",
                                onClick = { showImportUrlDialog = true },
                                tag = "studio_sync_playlist_url_button"
                            )
                        }
                    }
                }

                else -> {
                    item(key = "appearance") {
                        SettingsSection("Appearance") {
                            SegmentedControl(
                                options = listOf("OLED Dark", "Paper Light"),
                                selected = if (settings.oledDarkMode) 0 else 1,
                                onSelect = { onToggleOled(it == 0) },
                                tag = { if (it == 0) "polarity_oled_button" else "polarity_light_button" }
                            )
                            Text(
                                text = "Player style",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            val themes = com.example.data.model.PlayerThemeMode.entries
                            SegmentedControl(
                                options = themes.map { it.title },
                                selected = themes.indexOf(settings.playerTheme),
                                onSelect = { onSelectPlayerTheme(themes[it]) },
                                tag = { "player_theme_${themes[it].id}" }
                            )
                            ToggleRow("Beat ripples", "Pulses on drum hits. Uses extra data", settings.glyphReactiveLeds, onToggleGlyphReactive, "switch_glyph_reactive")
                        }
                    }

                    item(key = "display") {
                        SettingsSection("Refresh rate") {
                            val peakHz = LocalPeakDisplayRefreshHz.current
                            val policies = DisplayRefreshPolicy.entries
                            SegmentedControl(
                                options = policies.map {
                                    if (it == DisplayRefreshPolicy.HIGH && peakHz >= 90) "High · ${peakHz}Hz" else it.label
                                },
                                selected = policies.indexOf(settings.displayRefreshPolicy),
                                onSelect = { onSelectDisplayRefreshPolicy(policies[it]) },
                                tag = { "refresh_policy_${policies[it].id}" },
                                modifier = Modifier.testTag("display_refresh_policy_group")
                            )
                            Text(
                                text = settings.displayRefreshPolicy.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("display_refresh_active_badge")
                            )
                        }
                    }

                    item(key = "general") {
                        SettingsSection("General") {
                            ToggleRow("Haptics", "Ticks on the scrubber, swipes and buttons", settings.tactileHaptics, onToggleHaptics, "switch_haptics")
                            NavRow("Updates", updateStatus ?: "Get the latest release from GitHub", "Check", onCheckForUpdate, "check_update_row")
                            NavRow("Setup guide", "Run through first-time setup again", "Open", onReopenOnboarding, "reopen_onboarding_button")
                        }
                    }
                }
            }

            item(key = "about_footer") {
                Text(
                    text = "Built with love for Nothing enthusiasts by Harshit Nimje",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .testTag("settings_about_footer")
                )
            }
        }
    }
}

/** A labelled group: hairline, small heading, rows. No boxes around boxes. */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f))
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
        content()
    }
}

/** The one segmented pill used everywhere on this page. */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    tag: (Int) -> String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val isSelected = index == selected
            val bg by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Transparent,
                animationSpec = tween(200, easing = com.example.ui.theme.SoftEase),
                label = "segment_bg"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable { onSelect(index) }
                    .testTag(tag(index)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RowText(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(end = 16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, tag: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.background,
                checkedTrackColor = MaterialTheme.colorScheme.onBackground
            ),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun ChoiceRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit, tag: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        Icon(
            imageVector = Icons.Filled.Check,
            contentDescription = if (selected) "Selected" else null,
            tint = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** The one button style used everywhere on this page. */
@Composable
internal fun SettingsButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 0.10f else 0.04f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = if (enabled) 1f else 0.4f)
        )
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, action: String, onClick: () -> Unit, tag: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowText(title, subtitle, Modifier.weight(1f))
        SettingsButton(action, onClick, Modifier.testTag(tag))
    }
}

@Composable
private fun ConnectedSpotify(uiState: NothingUiState, onSync: () -> Unit, onDisconnect: () -> Unit) {
    val profile = uiState.spotifyProfile
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (!profile.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = profile.avatarUrl,
                    contentDescription = "Spotify avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = profile.displayName.take(2).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        RowText(
            title = profile.displayName,
            // Spotify no longer tells personal apps the account tier, so it is shown only when sent.
            subtitle = listOf("Connected", profile.productTier).filter { it.isNotBlank() }.joinToString(" · "),
            modifier = Modifier.weight(1f)
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsButton("Sync now", onSync, Modifier.testTag("spotify_sync_button"))
        SettingsButton(stringResource(R.string.sp_disconnect), onDisconnect, Modifier.testTag("spotify_disconnect_button"))
    }
}

@Composable
private fun SpotifySetup(
    savedClientId: String,
    loading: Boolean,
    onSaveClientId: (String) -> Unit,
    onConnect: (String) -> Unit,
    onOpenDashboard: () -> Unit
) {
    var clientId by remember(savedClientId) { mutableStateOf(savedClientId) }
    var showSteps by remember { mutableStateOf(savedClientId.isBlank()) }
    var copied by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    NavRow(
        title = "Connect your account",
        subtitle = "Syncs likes and playlists with your own Client ID",
        action = if (showSteps) "Hide steps" else "Steps",
        onClick = { showSteps = !showSteps },
        tag = "toggle_spotify_steps_button"
    )
    AnimatedVisibility(visible = showSteps) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NavRow("1", stringResource(R.string.sp_step_1), "Open", onOpenDashboard, "spotify_open_dashboard")
            NavRow(
                title = "2",
                subtitle = "${stringResource(R.string.sp_step_2)} ${NetworkModule.SPOTIFY_REDIRECT_URI}",
                action = if (copied) "Copied" else "Copy",
                onClick = {
                    runCatching { clipboard.setText(AnnotatedString(NetworkModule.SPOTIFY_REDIRECT_URI)) }
                    copied = true
                },
                tag = "spotify_copy_redirect"
            )
            RowText("3", stringResource(R.string.sp_step_3))
        }
    }
    OutlinedTextField(
        value = clientId,
        onValueChange = {
            clientId = it
            onSaveClientId(it)
        },
        singleLine = true,
        placeholder = { Text(stringResource(R.string.sp_client_id_hint)) },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sources_spotify_client_id_input")
    )
    SettingsButton(
        label = if (loading) "Connecting…" else stringResource(R.string.sp_save_and_connect),
        onClick = { onConnect(clientId) },
        enabled = !loading && clientId.trim().length >= 10,
        modifier = Modifier.fillMaxWidth().testTag("spotify_connect_button")
    )
}
