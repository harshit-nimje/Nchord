package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.AudioQualityTier
import com.example.data.model.GlyphSettings
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.NdotFontFamily

private val Signal = Color(0xFFD71921)
private const val LAST_STEP = 4
private val ARTISTS = listOf(
    "Arijit Singh", "A.R. Rahman", "Pritam", "Anuv Jain", "Prateek Kuhad", "Diljit Dosanjh",
    "AP Dhillon", "Seedhe Maut", "The Weeknd", "Taylor Swift", "Drake", "Kendrick Lamar",
    "Frank Ocean", "Arctic Monkeys", "Daft Punk", "Billie Eilish", "Coldplay", "Nujabes"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NothingOnboardingScreen(
    settings: GlyphSettings,
    onWifiQuality: (AudioQualityTier) -> Unit,
    onMobileQuality: (AudioQualityTier) -> Unit,
    onTheme: (Boolean) -> Unit,
    onFinishOnboarding: (List<String>) -> Unit,
    onConnectSpotify: (clientId: String, picks: List<String>) -> Unit = { _, _ -> }
) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable { mutableStateOf(ArrayList(settings.favoriteArtists)) }
    BackHandler(enabled = step > 0) { step-- }

    val context = LocalContext.current
    fun notificationsAllowed() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    var allowed by remember { mutableStateOf(notificationsAllowed()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(28.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(LAST_STEP + 1) {
                Box(
                    Modifier.size(8.dp).clip(CircleShape)
                        .background(if (it <= step) Signal else MaterialTheme.colorScheme.outline)
                )
            }
        }
        AnimatedContent(
            targetState = step,
            transitionSpec = { (fadeIn() + slideInHorizontally { it / 8 }) togetherWith fadeOut() },
            modifier = Modifier.weight(1f).fillMaxWidth(),
            label = "welcome"
        ) { page ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 40.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (page) {
                    0 -> {
                        Spacer(Modifier.height(80.dp))
                        Heading("hello.", "Welcome to Nchord. Your music, full length, no noise. Setup takes under a minute.")
                    }
                    1 -> {
                        Heading("who do you play?", "Pick a few. Your first Home screen starts from these. Skipping is fine.")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ARTISTS.forEach { name ->
                                Chip(name, name in picked) {
                                    picked = ArrayList(if (name in picked) picked - name else picked + name)
                                }
                            }
                        }
                    }
                    2 -> {
                        Heading("how should it sound?", "Higher quality uses more data. Change it any time in Settings.")
                        Label("ON WI-FI")
                        QualityChips(settings.audioQualityTier, onWifiQuality)
                        Label("ON MOBILE DATA")
                        QualityChips(settings.mobileAudioQualityTier, onMobileQuality)
                    }
                    3 -> {
                        Heading("light or dark?", "See it change as you tap.")
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Chip("Dark", settings.oledDarkMode) { onTheme(true) }
                            Chip("Light", !settings.oledDarkMode) { onTheme(false) }
                        }
                    }
                    else -> {
                        Heading("optional things.", "All of these can wait. Notifications put play, pause and skip on your lock screen.")
                        Chip(if (allowed) "Notifications on" else "Allow notifications", allowed) {
                            if (!allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        Label("YOUTUBE")
                        com.example.ui.components.GoogleAccountCard()
                        Label("SPOTIFY")
                        var spotifyId by rememberSaveable { mutableStateOf("") }
                        androidx.compose.material3.OutlinedTextField(
                            value = spotifyId, onValueChange = { spotifyId = it }, singleLine = true,
                            label = { Text("Spotify client ID") }, modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "Redirect URI for your Spotify app: nothingchord://callback",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Chip("Connect Spotify", false) { onConnectSpotify(spotifyId, picked) }
                            Chip("Sign up", false) {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://www.spotify.com/signup")
                                        )
                                    )
                                }
                            }
                        }
                        Label("SCROBBLING LIVES IN SETTINGS.")
                    }
                }
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onBackground)
                .clickable { if (step < LAST_STEP) step++ else onFinishOnboarding(picked) }
                .testTag("onboarding_next"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (step == 0) "BEGIN" else if (step == LAST_STEP) "START LISTENING" else "CONTINUE",
                fontFamily = MonoFontFamily,
                letterSpacing = 2.sp,
                color = MaterialTheme.colorScheme.background
            )
        }
    }
}

@Composable
private fun Heading(title: String, body: String) {
    Text(title, fontFamily = NdotFontFamily, fontSize = 44.sp, lineHeight = 48.sp, color = MaterialTheme.colorScheme.onBackground)
    Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun Label(text: String) {
    Text(text, fontFamily = MonoFontFamily, fontSize = 11.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onBackground
    Text(
        text,
        color = if (selected) MaterialTheme.colorScheme.background else ink,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) ink else Color.Transparent)
            .border(1.dp, ink.copy(alpha = 0.3f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QualityChips(selected: AudioQualityTier, onSelect: (AudioQualityTier) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AudioQualityTier.entries.forEach { tier ->
            Chip(tier.title, tier == selected) { onSelect(tier) }
        }
    }
}
