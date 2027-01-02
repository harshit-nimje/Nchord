package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import android.graphics.drawable.BitmapDrawable
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FavoriteBorder
import com.example.data.model.PlayerThemeMode
import kotlin.math.atan2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Precision
import com.example.R
import com.example.data.model.LyricLine
import com.example.data.model.LyricWord
import com.example.data.model.RepeatModeState
import com.example.data.model.TrackItem
import com.example.player.AudioEngineState
import com.example.ui.NothingUiState
import com.example.ui.components.FrostedGlassCapsule
import com.example.ui.components.GlyphVinylTurntable
import com.example.ui.components.LocalGlassBackdrop
import com.example.ui.components.LocalLowPowerAnimationMode
import com.example.ui.components.NdotCircularTimecode
import com.example.ui.components.NothingDotScrubber
import com.example.ui.components.NothingParticleMatrixBackdrop
import com.example.ui.components.NothingSlowMarqueeText
import com.example.ui.components.NothingTrackRow
import com.example.ui.components.formatTimeCode
import com.example.ui.components.recordGlassBackdrop
import com.example.ui.components.rememberGlassBackdropRig
import com.example.ui.theme.LyricsFontFamily
import com.example.ui.theme.MonoFontFamily
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pure-White Translucent Frosted Glass Mini-Player Pill with Active Swipe Continuity:
 * - Dragging horizontally slides the current song text in the drag direction while the incoming
 *   song text (`previousTrack` from left when swiping right, `nextTrack` from right when swiping left)
 *   glides continuously into the viewport.
 * - Crossing ~46% swipe threshold swaps the circular cover art to the incoming track with a tactile
 *   detent haptic and subtle spring pulse.
 */
@Composable
@Suppress("UNUSED_PARAMETER")
fun NothingMiniPlayerPill(
    audioState: AudioEngineState,
    glyphReactive: Boolean,
    isSaved: Boolean = false,
    previousTrack: TrackItem? = null,
    nextTrack: TrackItem? = null,
    progressOverride: Float? = null,
    progressFlow: StateFlow<Float>? = null,
    onToggleSave: (() -> Unit)? = null,
    onExpand: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val track = audioState.currentTrack ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val latestSkipNext by rememberUpdatedState(onSkipNext)
    val latestSkipPrev by rememberUpdatedState(onSkipPrevious)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pillScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "mini_pill_scale"
    )

    val fallbackProgress = progressOverride ?: if (audioState.durationMs > 0L) {
        (audioState.currentPositionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var pillWidthPx by remember { mutableFloatStateOf(1f) }
    var textViewportWidthPx by remember { mutableFloatStateOf(1f) }
    var dragOffsetXPx by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var crossedMidDetent by remember { mutableStateOf(false) }

    LaunchedEffect(track.id) {
        crossedMidDetent = false
        settleJob?.cancel()
        dragOffsetXPx = 0f
    }

    val swipeFrac = (dragOffsetXPx / (pillWidthPx * 0.58f).coerceAtLeast(1f)).coerceIn(-1f, 1f)
    val absSwipe = abs(swipeFrac)

    // Cover art switches to incoming track past ~46% swipe progress
    val displayedArtTrack = when {
        swipeFrac >= 0.46f && previousTrack != null -> previousTrack
        swipeFrac <= -0.46f && nextTrack != null -> nextTrack
        else -> track
    }
    val coverPulseScale = 1f - (0.12f * (1f - (abs(absSwipe - 0.46f) / 0.22f).coerceIn(0f, 1f)) * if (absSwipe > 0.04f) 1f else 0f)

    val displayedArtReq = remember(displayedArtTrack.artworkUrl) {
        ImageRequest.Builder(context)
            .data(displayedArtTrack.artworkUrl)
            .size(144)
            .precision(Precision.INEXACT)
            .allowHardware(true)
            .build()
    }

    val incomingTrack = when {
        swipeFrac > 0.01f -> previousTrack ?: track
        swipeFrac < -0.01f -> nextTrack ?: track
        else -> null
    }
    val incomingSubtitle = when {
        swipeFrac > 0.01f && previousTrack == null -> "Restart Song"
        swipeFrac < -0.01f && nextTrack == null -> "Next in Automix"
        else -> incomingTrack?.artist.orEmpty()
    }

    FrostedGlassCapsule(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { sz ->
                if (sz.width > 0) pillWidthPx = sz.width.toFloat()
            }
            .graphicsLayer {
                scaleX = pillScale
                scaleY = pillScale
            }
            .pointerInput(track.id, previousTrack?.id, nextTrack?.id) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        settleJob?.cancel()
                        crossedMidDetent = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val maxDrag = pillWidthPx * 0.64f
                        val nextVal = (dragOffsetXPx + dragAmount).coerceIn(-maxDrag, maxDrag)
                        val nextFrac = abs(nextVal / (pillWidthPx * 0.58f).coerceAtLeast(1f))
                        if (!crossedMidDetent && nextFrac >= 0.46f) {
                            crossedMidDetent = true
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } else if (crossedMidDetent && nextFrac < 0.42f) {
                            crossedMidDetent = false
                        }
                        dragOffsetXPx = nextVal
                    },
                    onDragEnd = {
                        val finalFrac = (dragOffsetXPx / (pillWidthPx * 0.58f).coerceAtLeast(1f))
                        settleJob?.cancel()
                        settleJob = coroutineScope.launch {
                            when {
                                finalFrac <= -0.35f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    animate(
                                        initialValue = dragOffsetXPx,
                                        targetValue = -pillWidthPx * 0.58f,
                                        animationSpec = tween(durationMillis = 120)
                                    ) { value, _ -> dragOffsetXPx = value }
                                    latestSkipNext()
                                    dragOffsetXPx = 0f
                                }
                                finalFrac >= 0.35f -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    animate(
                                        initialValue = dragOffsetXPx,
                                        targetValue = pillWidthPx * 0.58f,
                                        animationSpec = tween(durationMillis = 120)
                                    ) { value, _ -> dragOffsetXPx = value }
                                    latestSkipPrev?.invoke()
                                    dragOffsetXPx = 0f
                                }
                                else -> {
                                    animate(
                                        initialValue = dragOffsetXPx,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    ) { value, _ -> dragOffsetXPx = value }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        crossedMidDetent = false
                        settleJob?.cancel()
                        settleJob = coroutineScope.launch {
                            animate(
                                initialValue = dragOffsetXPx,
                                targetValue = 0f,
                                animationSpec = spring(stiffness = Spring.StiffnessMedium)
                            ) { value, _ -> dragOffsetXPx = value }
                        }
                    }
                )
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onExpand
            )
            .testTag("mini_player_pill"),
        shape = CircleShape
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 7.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .graphicsLayer {
                            scaleX = coverPulseScale
                            scaleY = coverPulseScale
                            rotationZ = swipeFrac * 18f
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(
                            width = 0.85.dp,
                            color = if (absSwipe >= 0.46f) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                            } else {
                                Color.White.copy(alpha = 0.22f)
                            },
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (displayedArtTrack.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = displayedArtReq,
                            contentDescription = stringResource(R.string.cd_album_art),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                // Clipped continuous swipe text stage: outgoing text slides out as incoming text slides in
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clipToBounds()
                        .onSizeChanged { sz ->
                            if (sz.width > 0) textViewportWidthPx = sz.width.toFloat()
                        }
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val textSlidePx = swipeFrac * textViewportWidthPx
                    // Outgoing current track text
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                translationX = textSlidePx
                                alpha = (1f - absSwipe * 1.15f).coerceIn(0f, 1f)
                            }
                    ) {
                        NothingSlowMarqueeText(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        NothingSlowMarqueeText(
                            text = if (audioState.isBuffering) {
                                "Resolving ${audioState.streamTelemetry.tier.shortBadge}…"
                            } else {
                                track.artist
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Incoming previous (from left) or next (from right) song text
                    if (incomingTrack != null && absSwipe > 0.02f) {
                        val enterOffset = if (swipeFrac > 0f) {
                            textSlidePx - textViewportWidthPx
                        } else {
                            textSlidePx + textViewportWidthPx
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    translationX = enterOffset
                                    alpha = (absSwipe * 1.25f).coerceIn(0f, 1f)
                                }
                        ) {
                            Text(
                                text = incomingTrack.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = incomingSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (onToggleSave != null) {
                    IconButton(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("mini_player_like_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isSaved) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f)
                            }
                        )
                    }
                }

                IconButton(
                    onClick = onTogglePlay,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_play_pause")
                ) {
                    if (audioState.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onSurface,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
                    )
                }
            }

            MiniPlayerProgressLine(
                progressFlow = progressFlow,
                fallbackProgress = fallbackProgress,
                barColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun MiniPlayerProgressLine(
    progressFlow: StateFlow<Float>?,
    fallbackProgress: Float,
    barColor: Color
) {
    val progress = if (progressFlow != null) {
        val live by progressFlow.collectAsStateWithLifecycle()
        live
    } else {
        fallbackProgress
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 26.dp)
            .height(1.5.dp)
            .drawBehind {
                val clamped = progress.coerceIn(0f, 1f)
                if (clamped > 0f) {
                    drawRect(
                        color = barColor,
                        size = Size(width = size.width * clamped, height = size.height)
                    )
                }
            }
    )
}

/**
 * Full-Screen Nchord Player Deck:
 * - Interactive vertical pull-down / swipe-down gesture smoothly translates and dismisses the player
 * - HorizontalPager swipe navigation:
 *     * Swipe Left from Artwork -> Lyrics (page 2)
 *     * Swipe Right from Artwork -> Up Next (page 0)
 * - Stationary-Coordinate Dot-Matrix Backdrop:
 *     * Dots stay strictly in place and serenely modulate color & thickness above the song title
 *     * Dots at and below the song title remain strictly static ("stitched as is")
 * - Synced Lyrics Stage with live variable-weight word bolding + manual sync calibration (`-0.5s / +0.5s`)
 */
@Composable
fun FullScreenNothingPlayer(
    uiState: NothingUiState,
    audioState: AudioEngineState,
    liveAudioStateFlow: StateFlow<AudioEngineState>? = null,
    isSaved: Boolean,
    savedIds: Set<String>,
    downloadedTrackIds: Set<String> = emptySet(),
    downloadProgress: Map<String, Float> = emptyMap(),
    unplayableTrackIds: Set<String> = emptySet(),
    hideUnplayableSongs: Boolean = false,
    glyphReactive: Boolean,
    playerThemeMode: PlayerThemeMode = PlayerThemeMode.AURA_GLOW,
    karaokeSingEnabled: Boolean = false,
    endlessFlowEnabled: Boolean = false,
    onCollapse: () -> Unit,
    onSwipeDismiss: (() -> Unit)? = null,
    onTogglePlay: () -> Unit,
    onSkipPrev: () -> Unit,
    onSkipNext: () -> Unit,
    onSeekMs: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleSave: (TrackItem) -> Unit,
    onToggleDownloadTrack: ((TrackItem) -> Unit)? = null,
    onClearQueue: (() -> Unit)? = null,
    onPlayQueueItem: (TrackItem) -> Unit,
    onOpenTrackOptions: (TrackItem) -> Unit,
    onOpenArtist: (String) -> Unit,
    onChangePlaybackSpeed: (Float) -> Unit,
    onStartEndlessFlow: () -> Unit = {},
    onAdjustLyricsOffset: (Long) -> Unit = {},
    onResetLyricsOffset: () -> Unit = {},
    showAudioStatsHud: Boolean = false
) {
    BackHandler(onBack = onCollapse)

    val track = audioState.currentTrack ?: return
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val latestCollapse by rememberUpdatedState(onCollapse)
    val latestSwipeDismiss by rememberUpdatedState(onSwipeDismiss)

    val bgColor = MaterialTheme.colorScheme.background
    // Page 0 = Up Next (swipe right), Page 1 = Artwork (center default), Page 2 = Lyrics (swipe left)
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 3 })

    // Measure exact Y coordinate of the song title row so dots at/below it never animate
    var backdropRootY by remember { mutableFloatStateOf(0f) }
    var songTitleTopRelativeYPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
    var playerContainerHeightPx by remember { mutableFloatStateOf(2200f) }
    var isSwipeClosing by remember { mutableStateOf(false) }

    // Effortless, zero-recomposition pull-down / flick-down to collapse (read only in drawBehind & graphicsLayer!)
    var pullDownOffsetYPx by remember { mutableFloatStateOf(0f) }
    var pullSettleJob by remember { mutableStateOf<Job?>(null) }
    val collapseThresholdPx = with(density) { 44.dp.toPx() }
    val flingVelocityThresholdPx = with(density) { 430.dp.toPx() }
    val minFlingDistancePx = with(density) { 10.dp.toPx() }
    val pullSheetRoundedShape = remember { RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp) }

    // Extract vibrant album accent color off-main-thread for dot waves
    var extractedAccent by remember { mutableStateOf(Color(0xFFD71921)) }
    var extractedSecondary by remember { mutableStateOf(Color(0xFFF5F5F7)) }
    var artCenterRelativeYPx by remember { mutableFloatStateOf(Float.NaN) }
    var artHalfPx by remember { mutableFloatStateOf(0f) }
    val artPulse = remember { mutableFloatStateOf(0f) }
    // The ripples leave from the cover, so measure the cover itself.
    val artModifier = Modifier
        .onGloballyPositioned { coords ->
            artHalfPx = minOf(coords.size.width, coords.size.height) / 2f
            artCenterRelativeYPx = coords.positionInRoot().y - backdropRootY + coords.size.height / 2f
        }
        .graphicsLayer {
            val s = 1f + 0.015f * artPulse.floatValue
            scaleX = s
            scaleY = s
        }
    val artCornerPx = if (playerThemeMode == PlayerThemeMode.AURA_GLOW) {
        minOf(with(density) { 26.dp.toPx() }, artHalfPx)
    } else artHalfPx
    LaunchedEffect(track.artworkUrl) {
        if (track.artworkUrl.isBlank()) {
            extractedAccent = Color(0xFFD71921)
            extractedSecondary = Color(0xFFF5F5F7)
            return@LaunchedEffect
        }
        val color = withContext(Dispatchers.Default) {
            extractVibrantArtworkAccent(context, track.artworkUrl)
        }
        if (color != null) {
            extractedAccent = color.first
            extractedSecondary = color.second
        }
    }
    val smoothAccent by animateColorAsState(
        targetValue = extractedAccent,
        animationSpec = tween(durationMillis = 850),
        label = "player_ambient_accent"
    )

    val smoothSecondary by animateColorAsState(
        targetValue = extractedSecondary,
        animationSpec = tween(durationMillis = 850),
        label = "player_secondary_accent"
    )

    val playBtnInteraction = remember { MutableInteractionSource() }
    val playBtnPressed by playBtnInteraction.collectIsPressedAsState()
    val playBtnScale by animateFloatAsState(
        targetValue = if (playBtnPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "play_btn_scale"
    )

    val playerBackdropRig = rememberGlassBackdropRig(blurRadius = 46.dp)

    val onVerticalPullGesture: Modifier = Modifier.pointerInput(Unit) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = {
                pullSettleJob?.cancel()
                velocityTracker.resetTracking()
            },
            onVerticalDrag = { change, dragAmount ->
                if (isSwipeClosing) return@detectVerticalDragGestures
                velocityTracker.addPointerInputChange(change)
                if (dragAmount > 0f || pullDownOffsetYPx > 0f) {
                    change.consume()
                    val gain = if (dragAmount > 0f) 1.18f else 1.0f
                    pullDownOffsetYPx = (pullDownOffsetYPx + dragAmount * gain).coerceAtLeast(0f)
                }
            },
            onDragEnd = {
                if (isSwipeClosing) return@detectVerticalDragGestures
                val vy = velocityTracker.calculateVelocity().y
                val shouldCollapse = pullDownOffsetYPx >= collapseThresholdPx ||
                    (pullDownOffsetYPx >= minFlingDistancePx && vy >= flingVelocityThresholdPx)
                if (shouldCollapse) {
                    isSwipeClosing = true
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    pullSettleJob?.cancel()
                    pullSettleJob = coroutineScope.launch {
                        // Smoothly continue sliding down from exact finger position — zero snap-back jump!
                        animate(
                            initialValue = pullDownOffsetYPx,
                            targetValue = playerContainerHeightPx,
                            animationSpec = tween(
                                durationMillis = 165,
                                easing = FastOutLinearInEasing
                            )
                        ) { value, _ -> pullDownOffsetYPx = value }
                        val customDismiss = latestSwipeDismiss
                        if (customDismiss != null) {
                            customDismiss()
                        } else {
                            latestCollapse()
                        }
                    }
                } else {
                    pullSettleJob?.cancel()
                    pullSettleJob = coroutineScope.launch {
                        animate(
                            initialValue = pullDownOffsetYPx,
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMedium
                            )
                        ) { value, _ -> pullDownOffsetYPx = value }
                    }
                }
            },
            onDragCancel = {
                if (!isSwipeClosing) {
                    pullSettleJob?.cancel()
                    pullSettleJob = coroutineScope.launch {
                        animate(
                            initialValue = pullDownOffsetYPx,
                            targetValue = 0f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium)
                        ) { value, _ -> pullDownOffsetYPx = value }
                    }
                }
            }
        )
    }

    val isArtworkFocused = pagerState.currentPage == 1

    // Outer scrim + touch blocker: drawBehind reads pullDownOffsetYPx directly in Draw Phase (0 recompositions!)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sz ->
                if (sz.height > 0) playerContainerHeightPx = sz.height.toFloat()
            }
            .drawBehind {
                val fade = (pullDownOffsetYPx / size.height.coerceAtLeast(1f)).coerceIn(0f, 1f)
                drawRect(Color.Black.copy(alpha = (1f - fade * 0.92f).coerceIn(0f, 1f)))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .testTag("full_player_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val y = pullDownOffsetYPx
                    translationY = y
                    val pullProgress = (y / (collapseThresholdPx * 3.2f).coerceAtLeast(1f)).coerceIn(0f, 1f)
                    val s = 1f - (pullProgress * 0.035f)
                    scaleX = s
                    scaleY = s
                    if (y > 3f) {
                        clip = true
                        shape = pullSheetRoundedShape
                    }
                }
                .background(bgColor)
        ) {
            // Recorded backdrop layer: isolated leaf composable collects 22Hz FFT & position without recomposing player UI
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        backdropRootY = coords.positionInRoot().y
                    }
                    .recordGlassBackdrop(playerBackdropRig, bgColor)
            ) {
                LivePlayerBackdropStage(
                    fallbackAudioState = audioState,
                    liveAudioStateFlow = liveAudioStateFlow,
                    trackId = track.id,
                    trackTitleHint = "${track.title} ${track.album}",
                    isArtworkFocused = isArtworkFocused,
                    glyphReactive = glyphReactive,
                    accentColor = smoothAccent,
                    secondaryColor = smoothSecondary,
                    artCenterYPx = artCenterRelativeYPx,
                    artHalfPx = artHalfPx,
                    artCornerPx = artCornerPx,
                    artPulse = artPulse,
                    staticCutoffYPx = songTitleTopRelativeYPx,
                    onFrameRendered = playerBackdropRig::notifyBackdropMutated
                )
            }

            // Foreground UI with live quarter-res backdrop blur wired to frosted capsules
            CompositionLocalProvider(
                LocalGlassBackdrop provides playerBackdropRig.toState(extraTick = pagerState.currentPage)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Subtle top pull handle + Top Bar: Collapse + Mode Switcher (Up Next | Artwork | Lyrics) + Song Menu
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(onVerticalPullGesture),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 8.dp)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.22f))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Ordered left-to-right to match horizontal swipe: [Up Next (0), Artwork (1), Lyrics (2)]
                            val panes = listOf(
                                0 to stringResource(R.string.player_tab_queue),
                                1 to stringResource(R.string.player_tab_disc),
                                2 to stringResource(R.string.player_tab_lyrics)
                            )
                            FrostedGlassCapsule(shape = CircleShape) {
                                Row(modifier = Modifier.padding(4.dp)) {
                                    panes.forEach { (pageIdx, label) ->
                                        val selected = pagerState.currentPage == pageIdx
                                        val tabBg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.onBackground
                                            } else {
                                                Color.Transparent
                                            },
                                            animationSpec = tween(200, easing = com.example.ui.theme.SoftEase),
                                            label = "player_tab_bg_$pageIdx"
                                        )
                                        val tabFg by animateColorAsState(
                                            targetValue = if (selected) {
                                                MaterialTheme.colorScheme.background
                                            } else {
                                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.74f)
                                            },
                                            animationSpec = tween(200, easing = com.example.ui.theme.SoftEase),
                                            label = "player_tab_fg_$pageIdx"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(tabBg)
                                                .clickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = ripple(),
                                                    onClick = {
                                                        coroutineScope.launch {
                                                            pagerState.animateScrollToPage(pageIdx)
                                                        }
                                                    }
                                                )
                                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                                .testTag("player_pane_tab_$pageIdx"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tabFg
                                            )
                                        }
                                    }
                                }
                            }

                        }
                    }

                    // Center HorizontalPager Stage (zero BoxWithConstraints SubcomposeLayout overhead!)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 0,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("player_horizontal_pager")
                        ) { page ->
                            when (page) {
                                0 -> {
                                    // Up Next Stage (swiped right from Artwork)
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        if (uiState.queue.size > 1 && onClearQueue != null) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "QUEUE • ${uiState.queue.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))
                                                        .clickable(onClick = onClearQueue)
                                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                                        .testTag("player_clear_queue_button")
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Filled.ClearAll,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.onBackground,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = "Clear",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onBackground
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        val visibleQueue = remember(uiState.queue, unplayableTrackIds, downloadedTrackIds, hideUnplayableSongs) {
                                            if (!hideUnplayableSongs) uiState.queue
                                            else uiState.queue.filter { q ->
                                                (q.isPlayable && q.id !in unplayableTrackIds) || q.id in downloadedTrackIds
                                            }
                                        }
                                        val current = visibleQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                        val queueState = rememberLazyListState(initialFirstVisibleItemIndex = current)
                                        LaunchedEffect(track.id) { queueState.animateScrollToItem(current) }
                                        LazyColumn(
                                            state = queueState,
                                            modifier = Modifier.fillMaxSize(),
                                            // Room below so even the last song can reach the top.
                                            contentPadding = PaddingValues(top = 8.dp, bottom = 420.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            itemsIndexed(
                                                items = visibleQueue,
                                                key = { idx, item -> "${idx}_${item.id}" },
                                                contentType = { _, _ -> "queue_track_row" }
                                            ) { _, qTrack ->
                                                val isDl = qTrack.id in downloadedTrackIds
                                                val isUnplayable = (!qTrack.isPlayable || qTrack.id in unplayableTrackIds) && !isDl
                                                NothingTrackRow(
                                                    track = qTrack,
                                                    isCurrentTrack = qTrack.id == track.id,
                                                    isPlaying = audioState.isPlaying && qTrack.id == track.id,
                                                    isSaved = qTrack.id in savedIds,
                                                    isDownloaded = isDl,
                                                    downloadProgress = downloadProgress[qTrack.id],
                                                    isUnplayable = isUnplayable,
                                                    onPlayClick = { onPlayQueueItem(qTrack) },
                                                    onToggleSave = { onToggleSave(qTrack) },
                                                    onLongClick = { onOpenTrackOptions(qTrack) }
                                                )
                                            }
                                        }
                                    }
                                }

                                1 -> {
                                    when (playerThemeMode) {
                                        PlayerThemeMode.AURA_GLOW -> {
                                            AuraGlowArtworkStage(
                                                track = track,
                                                isPlaying = audioState.isPlaying,
                                                accentColor = smoothAccent,
                                                karaokeSingEnabled = karaokeSingEnabled,
                                                artModifier = artModifier,
                                                modifier = Modifier.then(onVerticalPullGesture)
                                            )
                                        }
                                        else -> {
                                            // Center Nothing Matrix Dot-Matrix Vinyl Turntable
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .then(onVerticalPullGesture),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                GlyphVinylTurntable(
                                                    artworkUrl = track.artworkUrl,
                                                    isPlaying = audioState.isPlaying,
                                                    glyphReactive = glyphReactive,
                                                    modifier = Modifier
                                                        .fillMaxSize(0.86f)
                                                        .sizeIn(maxWidth = 306.dp, maxHeight = 306.dp)
                                                        .aspectRatio(1f)
                                                        .then(artModifier)
                                                )
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    // Synced Lyrics Stage (swiped left from Artwork) — collects live clock strictly when page == 2
                                    LiveSyncedLyricsPane(
                                        fallbackAudioState = audioState,
                                        liveAudioStateFlow = liveAudioStateFlow,
                                        active = pagerState.currentPage == 2,
                                        lyrics = uiState.lyrics,
                                        isLoading = uiState.isLyricsLoading,
                                        lyricsOffsetMs = uiState.lyricsOffsetMs,
                                        accentColor = smoothAccent,
                                        onSeekLine = onSeekMs,
                                        onAdjustOffset = onAdjustLyricsOffset,
                                        onResetOffset = onResetLyricsOffset
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Metadata + Audio Quality Telemetry + Dramatic Thickening Scrubber + Transport
                    // Note: Do NOT attach onVerticalPullGesture to the outer Column wrapping the scrubber,
                    // otherwise fast horizontal scrubbing with slight diagonal thumb drift gets stolen!
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AnimatedVisibility(visible = showAudioStatsHud) {
                            FrostedGlassCapsule(
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp)
                                    .testTag("player_stats_for_nerds_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val tel = audioState.streamTelemetry
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${tel.codecLabel} • ${tel.bitDepth}-bit / ${tel.sampleRateHz / 1000.0}kHz",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = "${tel.bitrateKbps} kbps • ${tel.outputRoute}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Speed",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(end = 4.dp)
                                        )
                                        listOf(0.85f, 1.0f, 1.15f, 1.25f, 1.5f).forEach { spd ->
                                            val activeSpd = abs(audioState.playbackSpeed - spd) < 0.03f
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (activeSpd) {
                                                            MaterialTheme.colorScheme.onBackground
                                                        } else {
                                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                                                        }
                                                    )
                                                    .clickable { onChangePlaybackSpeed(spd) }
                                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                            ) {
                                                Text(
                                                    text = "${spd}x",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (activeSpd) {
                                                        MaterialTheme.colorScheme.background
                                                    } else {
                                                        MaterialTheme.colorScheme.onBackground
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Song Title Row — establishes staticCutoffYPx so dots at/below this line stay stitched as-is
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    songTitleTopRelativeYPx = (coords.positionInRoot().y - backdropRootY)
                                        .coerceAtLeast(0f)
                                }
                                .then(onVerticalPullGesture),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                NothingSlowMarqueeText(
                                    text = track.title,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.fillMaxWidth().pointerInput(track.id) {
                                        detectTapGestures(onLongPress = { onOpenTrackOptions(track) })
                                    }
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    NothingSlowMarqueeText(
                                        text = track.artist,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .weight(1f, fill = false)
                                            .clickable { onOpenArtist(track.artist) }
                                    )
                                    if (uiState.sleepTimerRemainingMinutes != null) {
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Filled.Bedtime,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = if (uiState.sleepTimerRemainingMinutes == -1) "EOT" else "${uiState.sleepTimerRemainingMinutes}m",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (onToggleDownloadTrack != null) {
                                val isTrackDownloaded = track.id in downloadedTrackIds
                                val isTrackDownloading = downloadProgress.containsKey(track.id)
                                IconButton(
                                    onClick = { onToggleDownloadTrack(track) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("full_player_download_button")
                                ) {
                                    com.example.ui.components.DownloadRing(downloadProgress[track.id], 32.dp) {
                                        Icon(
                                            imageVector = if (isTrackDownloaded) Icons.Filled.DownloadDone else Icons.Filled.Download,
                                            contentDescription = if (isTrackDownloaded) "Remove offline copy" else "Download song in app",
                                            tint = if (isTrackDownloaded || isTrackDownloading) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                            },
                                            modifier = Modifier.size(if (isTrackDownloading) 18.dp else 24.dp)
                                        )
                                    }
                                }
                            }

                            IconButton(
                                onClick = { onToggleSave(track) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("full_player_like_button")
                            ) {
                                Icon(
                                    imageVector = if (isSaved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = stringResource(R.string.cd_like_track),
                                    tint = if (isSaved) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onBackground
                                    }
                                )
                            }

                            IconButton(
                                onClick = { onOpenTrackOptions(track) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("full_player_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = "Song options",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }

                        if (!audioState.errorMessage.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = audioState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // The line being sung right now, in the gap above the progress bar.
                        Spacer(Modifier.height(16.dp))
                        ActiveLyricLine(
                            lyrics = uiState.lyrics,
                            offsetMs = uiState.lyricsOffsetMs,
                            fallbackAudioState = audioState,
                            liveAudioStateFlow = liveAudioStateFlow,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(2) } }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        PlayerScrubberAndTimecodeSection(
                            trackId = track.id,
                            fallbackAudioState = audioState,
                            liveAudioStateFlow = liveAudioStateFlow,
                            onSeekMs = onSeekMs
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleShuffle,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_shuffle_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.flowShuffle) Icons.Filled.AutoAwesome else Icons.Filled.Shuffle,
                                    contentDescription = stringResource(R.string.cd_shuffle),
                                    tint = if (uiState.shuffleEnabled || uiState.flowShuffle) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    }
                                )
                            }

                            FrostedGlassCapsule(
                                shape = CircleShape,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(),
                                            onClick = onSkipPrev
                                        )
                                        .testTag("player_prev_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipPrevious,
                                        contentDescription = stringResource(R.string.cd_prev_track),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .size(70.dp)
                                    .scale(playBtnScale)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = playBtnInteraction,
                                        indication = ripple(),
                                        onClick = onTogglePlay
                                    )
                                    .testTag("player_play_pause_button"),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 10.dp
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (audioState.isBuffering) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (audioState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                            contentDescription = stringResource(R.string.cd_play_pause),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                            }

                            FrostedGlassCapsule(
                                shape = CircleShape,
                                modifier = Modifier.size(54.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = ripple(),
                                            onClick = onSkipNext
                                        )
                                        .testTag("player_next_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SkipNext,
                                        contentDescription = stringResource(R.string.cd_next_track),
                                        tint = MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onCycleRepeat,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("player_repeat_button")
                            ) {
                                Icon(
                                    imageVector = if (uiState.repeatMode == RepeatModeState.ONE) {
                                        Icons.Filled.RepeatOne
                                    } else {
                                        Icons.Filled.Repeat
                                    },
                                    contentDescription = stringResource(R.string.cd_repeat),
                                    tint = if (uiState.repeatMode != RepeatModeState.OFF) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Isolated leaf 120Hz playback clock so only the scrubber/lyrics leaf composables recompose on frame ticks —
 * preventing full-screen player & glass backdrop re-recordings.
 */
@Composable
private fun rememberLivePlaybackPositionMs(
    audioState: AudioEngineState,
    active: Boolean = true
): Long {
    val trackId = audioState.currentTrack?.id ?: ""
    var livePositionMs by remember(trackId) { mutableLongStateOf(audioState.currentPositionMs) }
    val lowPowerMode = LocalLowPowerAnimationMode.current
    val latestLowPower by rememberUpdatedState(lowPowerMode)
    val latestAnchorPos by rememberUpdatedState(audioState.currentPositionMs)
    val latestDuration by rememberUpdatedState(audioState.durationMs)
    val latestSpeed by rememberUpdatedState(audioState.playbackSpeed)
    val latestIsBuffering by rememberUpdatedState(audioState.isBuffering)

    val pausedAt = if (audioState.isPlaying) 0L else audioState.currentPositionMs
    LaunchedEffect(audioState.isPlaying, trackId, active, pausedAt) {
        if (!active || !audioState.isPlaying) {
            livePositionMs = latestAnchorPos
            return@LaunchedEffect
        }
        var last = withFrameNanos { it }
        var exact = latestAnchorPos.toDouble()
        var seen = latestAnchorPos
        var pending = 0.0
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000.0).coerceIn(0.0, 100.0)
            last = now
            val anchor = latestAnchorPos
            val fresh = anchor != seen
            seen = anchor
            val playing = audioState.isPlaying && active && !latestIsBuffering
            val err = anchor - exact
            if (fresh) {
                if (kotlin.math.abs(err) > 600) { exact = anchor.toDouble(); pending = 0.0 }
                else pending = err
            }
            if (playing) {
                val step = pending * (dt / 300.0).coerceAtMost(1.0)
                val advance = (dt * latestSpeed + step).coerceAtLeast(0.0)
                pending -= advance - dt * latestSpeed
                exact += advance
            }
            if (latestDuration > 0) exact = exact.coerceAtMost(latestDuration.toDouble())
            livePositionMs = exact.toLong()
        }
    }

    return livePositionMs
}

@Composable
private fun LivePlayerBackdropStage(
    fallbackAudioState: AudioEngineState,
    liveAudioStateFlow: StateFlow<AudioEngineState>?,
    trackId: String,
    trackTitleHint: String,
    isArtworkFocused: Boolean,
    glyphReactive: Boolean,
    accentColor: Color,
    secondaryColor: Color,
    artCenterYPx: Float,
    artHalfPx: Float,
    artCornerPx: Float,
    artPulse: MutableFloatState,
    staticCutoffYPx: Float,
    onFrameRendered: () -> Unit
) {
    val activeAudio = if (liveAudioStateFlow != null) {
        val live by liveAudioStateFlow.collectAsStateWithLifecycle()
        live
    } else {
        fallbackAudioState
    }
    AmbientArtworkAura(
        isPlaying = activeAudio.isPlaying && !activeAudio.isBuffering,
        isLyricsOrQueue = !isArtworkFocused,
        spectrum = activeAudio.glyphSpectrum,
        accentColor = accentColor,
        modifier = Modifier.fillMaxSize()
    )
    NothingParticleMatrixBackdrop(
        // Ripples off still shows the dot matrix, silent, in the cover colour.
        isPlaying = glyphReactive && activeAudio.isPlaying && !activeAudio.isBuffering,
        visible = isArtworkFocused,
        beatMap = activeAudio.beatMap.takeIf { glyphReactive },
        positionMs = activeAudio.currentPositionMs,
        playbackSpeed = activeAudio.playbackSpeed,
        accentColor = accentColor,
        artCenterYPx = artCenterYPx,
        artHalfPx = artHalfPx,
        artCornerPx = artCornerPx,
        artPulse = artPulse,
        staticCutoffYPx = staticCutoffYPx,
        onFrameRendered = onFrameRendered,
        // Spotify mode keeps the gooey field only until our own analysis of the song arrives.
        gooey = glyphReactive && com.example.data.remote.PlaybackSources.spotifyOnly && activeAudio.beatMap == null,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun LiveSyncedLyricsPane(
    fallbackAudioState: AudioEngineState,
    liveAudioStateFlow: StateFlow<AudioEngineState>?,
    active: Boolean,
    lyrics: List<LyricLine>,
    isLoading: Boolean,
    lyricsOffsetMs: Long,
    accentColor: Color,
    onSeekLine: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit
) {
    val activeAudio = if (active && liveAudioStateFlow != null) {
        val live by liveAudioStateFlow.collectAsStateWithLifecycle()
        live
    } else {
        fallbackAudioState
    }
    val liveLyricsPosMs = rememberLivePlaybackPositionMs(
        audioState = activeAudio,
        active = active
    )
    SyncedLyricsStage(
        lyrics = lyrics,
        isLoading = isLoading,
        currentPosMs = liveLyricsPosMs,
        lyricsOffsetMs = lyricsOffsetMs,
        accentColor = accentColor,
        onSeekLine = onSeekLine,
        onAdjustOffset = onAdjustOffset,
        onResetOffset = onResetOffset
    )
}

/** 21sp resting / 27sp active. */
private const val LYRIC_REST_SCALE = 21f / 27f

/**
 * One line: whatever the synced lyrics say is being sung at this moment. Nothing when the
 * lyrics are unsynced, missing, or the track has none.
 */
@Composable
private fun ActiveLyricLine(
    lyrics: List<LyricLine>,
    offsetMs: Long,
    fallbackAudioState: AudioEngineState,
    liveAudioStateFlow: StateFlow<AudioEngineState>?,
    onClick: () -> Unit
) {
    if (lyrics.isEmpty() || !lyrics.first().isSynced) return
    val audio = if (liveAudioStateFlow != null) {
        val live by liveAudioStateFlow.collectAsStateWithLifecycle()
        live
    } else {
        fallbackAudioState
    }
    val positionMs = rememberLivePlaybackPositionMs(audioState = audio, active = true)
    val effective = (positionMs + offsetMs + 150L).coerceAtLeast(0L)
    val index = lyrics.indexOfLast { it.timestampMs <= effective }
    val line = lyrics.getOrNull(index)
    val ink = MaterialTheme.colorScheme.onBackground
    // Old line lifts away, the new one surfaces word by word.
    AnimatedContent(
        targetState = index to (line?.text?.takeIf { it.isNotBlank() } ?: "♪"),
        transitionSpec = {
            fadeIn(tween(1)) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(220)) { -it / 2 })
        },
        label = "lyric",
        modifier = Modifier.fillMaxWidth().clickable(onClickLabel = "Open lyrics", onClick = onClick)
    ) { (_, text) ->
        val words = remember(text) { text.split(" ") }
        val reveal = remember { Animatable(0f) }
        LaunchedEffect(Unit) {
            reveal.animateTo(1f, tween((words.size * 90).coerceIn(250, 700), easing = LinearEasing))
        }
        Text(
            text = buildAnnotatedString {
                words.forEachIndexed { i, word ->
                    val alpha = ((reveal.value * (words.size + 1) - i) / 2f).coerceIn(0f, 1f)
                    withStyle(SpanStyle(color = ink.copy(alpha = alpha))) { append(word) }
                    if (i < words.lastIndex) append(" ")
                }
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = LyricsFontFamily,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("active_lyric_line")
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PlayerScrubberAndTimecodeSection(
    trackId: String,
    fallbackAudioState: AudioEngineState,
    liveAudioStateFlow: StateFlow<AudioEngineState>?,
    onSeekMs: (Long) -> Unit
) {
    val activeAudio = if (liveAudioStateFlow != null) {
        val live by liveAudioStateFlow.collectAsStateWithLifecycle()
        live
    } else {
        fallbackAudioState
    }
    var scrubPreviewFraction by remember(trackId) { mutableStateOf<Float?>(null) }
    val livePositionMs = rememberLivePlaybackPositionMs(
        audioState = activeAudio,
        active = scrubPreviewFraction == null
    )

    val durationMs = activeAudio.durationMs
    val fraction = if (durationMs > 0L) {
        (livePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    NothingDotScrubber(
        progressFraction = fraction,
        trackSeed = trackId.hashCode(),
        onScrubPreviewFraction = { preview ->
            scrubPreviewFraction = preview
        },
        onSeekFraction = { frac ->
            val targetMs = (frac * durationMs).toLong()
            onSeekMs(targetMs)
        }
    )

    Spacer(modifier = Modifier.height(4.dp))

    val displayedPositionMs = scrubPreviewFraction?.let {
        (it * durationMs).toLong()
    } ?: livePositionMs

    // Quantize elapsed & duration to whole seconds so NdotCircularTimecode only recomposes 1x/sec instead of 144x/sec!
    val elapsedWholeSec = (displayedPositionMs.coerceAtLeast(0L)) / 1000L
    val durationWholeSec = (durationMs.coerceAtLeast(0L)) / 1000L
    val elapsedLabel = remember(elapsedWholeSec) { formatTimeCode(elapsedWholeSec * 1000L) }
    val durationLabel = remember(durationWholeSec) { formatTimeCode(durationWholeSec * 1000L) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NdotCircularTimecode(
            text = elapsedLabel,
            dotColor = MaterialTheme.colorScheme.onBackground,
            dotSizeDp = 2.4.dp
        )
        NdotCircularTimecode(
            text = durationLabel,
            dotColor = MaterialTheme.colorScheme.onSurfaceVariant,
            dotSizeDp = 2.4.dp
        )
    }
}

/**
 * Subtle radial artwork atmosphere behind the particle lattice.
 * Caches its radial shader in [drawWithCache] (0 per-frame Brush/List allocations) and modulates
 * bass pulse & stage opacity purely in GPU [graphicsLayer].
 */
@Composable
private fun AmbientArtworkAura(
    isPlaying: Boolean,
    isLyricsOrQueue: Boolean,
    spectrum: List<Float>,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val rawBass = if (isPlaying && spectrum.isNotEmpty()) {
        val count = min(3, spectrum.size)
        var sum = 0f
        for (i in 0 until count) sum += spectrum[i]
        sum / count.toFloat()
    } else 0f
    val bassGlow by animateFloatAsState(
        targetValue = rawBass.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "aura_bass_glow"
    )
    val auraAlpha by animateFloatAsState(
        targetValue = when {
            isLyricsOrQueue -> 0.06f
            isPlaying -> 0.16f + bassGlow * 0.11f
            else -> 0.03f
        },
        animationSpec = tween(durationMillis = 480),
        label = "aura_stage_alpha"
    )

    if (auraAlpha <= 0.005f) return

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = auraAlpha.coerceIn(0f, 1f)
                val pulseScale = 1f + (bassGlow * 0.16f)
                scaleX = pulseScale
                scaleY = pulseScale
                transformOrigin = TransformOrigin(0.5f, 0.36f)
            }
            .drawWithCache {
                val focalCenter = Offset(size.width * 0.5f, size.height * 0.36f)
                val baseRadius = (minOf(size.width, size.height) * 0.64f).coerceAtLeast(1f)
                val cachedBrush = Brush.radialGradient(
                    colors = listOf(
                        accentColor,
                        accentColor.copy(alpha = 0.30f),
                        Color.Transparent
                    ),
                    center = focalCenter,
                    radius = baseRadius
                )
                onDrawBehind {
                    drawCircle(
                        brush = cachedBrush,
                        radius = baseRadius,
                        center = focalCenter
                    )
                }
            }
    )
}

/**
 * Dramatic Live On-The-Spot Variable-Weight Synced Lyrics Stage:
 * - Driven at 120Hz by `livePositionMs` + `lyricsOffsetMs`
 * - Includes compact Nothing OS `-0.5s / +0.5s` sync calibration pill bar
 * - Renders plain unsynced lyrics cleanly without fake drifting karaoke word-bolding
 */
@Composable
private fun SyncedLyricsStage(
    lyrics: List<LyricLine>,
    isLoading: Boolean,
    currentPosMs: Long,
    lyricsOffsetMs: Long,
    accentColor: Color,
    onSeekLine: (Long) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit
) {
    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onBackground,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.player_lyrics_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    if (lyrics.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = stringResource(R.string.player_lyrics_empty),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(28.dp)
            )
        }
        return
    }

    val isTimeSynced = remember(lyrics) { lyrics.first().isSynced }
    // Lead by 150ms so the line is already lit when the voice starts.
    val effectivePosMs = (currentPosMs + lyricsOffsetMs + 150L).coerceAtLeast(0L)

    val listState = rememberLazyListState()
    // Keyed on the lyrics, not on the position: re-creating the derived state every tick
    // made the active line flip between old and new values while it was being lit.
    val positionNow by rememberUpdatedState(effectivePosMs)
    val activeIdxState = remember(lyrics, isTimeSynced) {
        derivedStateOf {
            if (!isTimeSynced) -1
            else lyrics.indexOfLast { it.timestampMs <= positionNow }.coerceAtLeast(0)
        }
    }
    val activeIdx by activeIdxState

    LaunchedEffect(activeIdx, isTimeSynced) {
        if (!isTimeSynced || activeIdx !in lyrics.indices) return@LaunchedEffect
        val viewportHeight = listState.layoutInfo.viewportSize.height
        if (viewportHeight <= 0) return@LaunchedEffect
        // Rest the active line a third of the way down the stage.
        val restingTop = viewportHeight / 3
        // A far jump (a seek) snaps the line into view first; a normal advance never needs it.
        if (listState.layoutInfo.visibleItemsInfo.none { it.index == activeIdx }) {
            listState.scrollToItem(activeIdx)
        }
        val item = snapshotFlow { listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIdx } }
            .filterNotNull()
            .first()
        val delta = (item.offset - restingTop).toFloat()
        if (abs(delta) < 1f) return@LaunchedEffect
        // One continuous glide: animateScrollToItem snaps the far part of the distance and
        // overshoots the offset, which read as a jerk as the line settled.
        listState.animateScrollBy(
            value = delta,
            animationSpec = tween(
                durationMillis = (420 + abs(delta) / 6).toInt().coerceIn(420, 900),
                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            )
        )
    }

    val baseOnBg = MaterialTheme.colorScheme.onBackground
    val glowColor = remember(accentColor, baseOnBg) {
        lerp(baseOnBg, accentColor, 0.32f)
    }
    // Dark text means a light page, where a strong accent halo smears the words.
    val lightPage = baseOnBg.red < 0.5f

    Column(modifier = Modifier.fillMaxSize()) {
        // Sync Calibration & Mode Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isTimeSynced) "TIME-SYNCED LRC" else "UNSYNCED LYRICS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isTimeSynced) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(baseOnBg.copy(alpha = 0.08f))
                            .clickable { onAdjustOffset(-500L) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("lyrics_offset_minus")
                    ) {
                        Text(
                            text = "-0.5s",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = baseOnBg
                        )
                    }

                    val offsetSec = lyricsOffsetMs / 1000.0
                    val offsetLabel = if (lyricsOffsetMs == 0L) {
                        "SYNC 0.0s"
                    } else {
                        val sign = if (offsetSec > 0) "+" else ""
                        "${sign}${"%.1f".format(offsetSec)}s"
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (lyricsOffsetMs != 0L) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                } else {
                                    baseOnBg.copy(alpha = 0.05f)
                                }
                            )
                            .clickable { onResetOffset() }
                            .padding(horizontal = 9.dp, vertical = 5.dp)
                            .testTag("lyrics_offset_reset")
                    ) {
                        Text(
                            text = offsetLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = if (lyricsOffsetMs != 0L) MaterialTheme.colorScheme.primary else baseOnBg.copy(alpha = 0.72f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(baseOnBg.copy(alpha = 0.08f))
                            .clickable { onAdjustOffset(500L) }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("lyrics_offset_plus")
                    ) {
                        Text(
                            text = "+0.5s",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = baseOnBg
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = 36.dp, bottom = 92.dp, start = 8.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .fillMaxSize()
                .testTag("synced_lyrics_list")
        ) {
            itemsIndexed(
                items = lyrics,
                key = { idx, line -> "${idx}_${line.timestampMs}" },
                contentType = { _, _ -> if (isTimeSynced) "synced_lyric_line" else "plain_lyric_line" }
            ) { idx, line ->
                if (!isTimeSynced) {
                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = LyricsFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 22.sp,
                            lineHeight = 32.sp
                        ),
                        color = baseOnBg.copy(alpha = 0.86f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp, horizontal = 8.dp)
                    )
                } else {
                    val distance = abs(idx - activeIdx)
                    val isCurrent = distance == 0
                    val isPast = idx < activeIdx

                    val targetAlpha = when {
                        isCurrent -> 1f
                        distance == 1 -> if (isPast) 0.28f else 0.44f
                        distance == 2 -> 0.20f
                        else -> 0.11f
                    }
                    val lineAlpha by animateFloatAsState(
                        targetValue = targetAlpha,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "lyric_depth_alpha"
                    )
                    // One 0..1 value drives size and colour. Text is always laid out at active size and
                    // weight, then scaled down, so line breaks never change.
                    val activation by animateFloatAsState(
                        targetValue = if (isCurrent) 1f else 0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        label = "lyric_activation"
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .layout { measurable, constraints ->
                                val placeable = measurable.measure(constraints)
                                val scale = LYRIC_REST_SCALE + (1f - LYRIC_REST_SCALE) * activation
                                // Height follows the visual size so resting lines leave no gaps.
                                layout(placeable.width, (placeable.height * scale).roundToInt()) {
                                    placeable.placeWithLayer(0, 0) {
                                        scaleX = scale
                                        scaleY = scale
                                        alpha = lineAlpha
                                        transformOrigin = TransformOrigin(0f, 0f)
                                    }
                                }
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(),
                                onClick = {
                                    val seekTarget = (line.timestampMs - lyricsOffsetMs).coerceAtLeast(0L)
                                    onSeekLine(seekTarget)
                                }
                            )
                            .padding(vertical = 6.dp, horizontal = 8.dp)
                    ) {
                        val words = remember(line) {
                            line.words.ifEmpty { listOf(LyricWord(line.text, line.timestampMs)) }
                        }
                        val restAlpha = if (isPast) 0.42f else 0.38f
                        val styled = buildAnnotatedString {
                            words.forEachIndexed { wIdx, word ->
                                // effectivePosMs already runs 150 ms ahead; fade in over 100 ms.
                                val lit = if (line.words.isEmpty()) 1f else
                                    ((effectivePosMs - word.startMs) / 100f).coerceIn(0f, 1f)
                                val litNow = lit * activation
                                withStyle(
                                    SpanStyle(
                                        fontFamily = LyricsFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = lerp(baseOnBg.copy(alpha = restAlpha), baseOnBg, litNow),
                                        shadow = if (litNow > 0f) Shadow(
                                            color = glowColor.copy(alpha = (if (lightPage) 0.16f else 0.5f) * litNow),
                                            offset = Offset.Zero,
                                            blurRadius = if (lightPage) 10f else 22f
                                        ) else null
                                    )
                                ) {
                                    append(word.text)
                                }
                                if (wIdx < words.lastIndex) append(" ")
                            }
                        }
                        Text(
                            text = styled,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = LyricsFontFamily,
                                fontSize = 27.sp,
                                lineHeight = 36.sp,
                                letterSpacing = (-0.3).sp
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Samples a downscaled 40x40 software bitmap to find the richest vibrant hue from the album cover.
 */
/** Two vivid artwork colours: hue histogram weighted by saturation, so skin and paper don't win. */
internal suspend fun extractVibrantArtworkAccent(
    context: android.content.Context,
    artworkUrl: String
): Pair<Color, Color>? {
    return runCatching {
        val request = ImageRequest.Builder(context)
            .data(artworkUrl)
            .size(64)
            .allowHardware(false)
            .build()
        val bitmap = (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
            ?: return null

        val weight = FloatArray(24)
        val hueSum = FloatArray(24)
        val satSum = FloatArray(24)
        val hsv = FloatArray(3)
        for (y in 0 until bitmap.height) {
            for (x in 0 until bitmap.width) {
                android.graphics.Color.colorToHSV(bitmap.getPixel(x, y), hsv)
                if (hsv[1] < 0.25f || hsv[2] < 0.2f) continue
                val bin = (hsv[0] / 15f).toInt().coerceIn(0, 23)
                val w = hsv[1] * hsv[1] * hsv[2]
                weight[bin] += w
                hueSum[bin] += hsv[0] * w
                satSum[bin] += hsv[1] * w
            }
        }
        fun vivid(bin: Int) = Color(
            android.graphics.Color.HSVToColor(
                floatArrayOf(hueSum[bin] / weight[bin], (satSum[bin] / weight[bin]).coerceAtLeast(0.7f), 1f)
            )
        )
        val first = weight.indices.maxByOrNull { weight[it] } ?: return null
        // Black-and-white art: stay monochrome.
        if (weight[first] < 2f) return Color(0xFFF5F5F7) to Color(0xFFD71921)
        val second = weight.indices
            .filter { val d = abs(it - first); minOf(d, 24 - d) >= 4 && weight[it] > weight[first] * 0.08f }
            .maxByOrNull { weight[it] }
        vivid(first) to (second?.let { vivid(it) } ?: Color(0xFFF5F5F7))
    }.getOrNull()
}

@Composable
private fun AuraGlowArtworkStage(
    track: TrackItem,
    isPlaying: Boolean,
    accentColor: Color,
    karaokeSingEnabled: Boolean,
    modifier: Modifier = Modifier,
    artModifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val glowScale by animateFloatAsState(
            targetValue = if (isPlaying) 1.05f else 0.98f,
            animationSpec = spring(stiffness = Spring.StiffnessLow),
            label = "aura_glow_scale"
        )
        Box(
            modifier = Modifier
                .fillMaxSize(0.88f)
                .scale(glowScale)
                .drawWithCache {
                    val brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.45f),
                            accentColor.copy(alpha = 0.15f),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.width * 0.55f
                    )
                    onDrawBehind {
                        drawRect(brush)
                    }
                }
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (karaokeSingEnabled) {
                FrostedGlassCapsule(
                    shape = CircleShape,
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "SING MODE • VOCAL ATTENUATED",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                tonalElevation = 8.dp,
                shadowElevation = 18.dp,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxSize(0.84f)
                    .sizeIn(maxWidth = 310.dp, maxHeight = 310.dp)
                    .aspectRatio(1f)
                    .then(artModifier)
                    .clip(RoundedCornerShape(26.dp))
                    .testTag("aura_glow_artwork_card")
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(track.artworkUrl.ifBlank { R.drawable.ic_vinyl_icon_src })
                        .crossfade(true)
                        .build(),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
