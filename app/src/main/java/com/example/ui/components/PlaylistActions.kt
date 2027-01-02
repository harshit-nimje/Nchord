package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.PlaylistPlay
import com.example.ui.PlaylistRef
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

/** What a screen can do with a playlist, so screens don't need one callback per action. */
@Immutable
data class PlaylistActions(
    val play: (PlaylistRef, PlaylistPlay) -> Unit = { _, _ -> },
    val download: (PlaylistRef) -> Unit = {},
    val edit: (PlaylistRef, String, String) -> Unit = { _, _, _ -> }
)

/** Swipe right to add to queue, matching the gesture on song rows. */
@Composable
fun SwipeToQueue(
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val latestQueue by rememberUpdatedState(onQueue)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    val threshold = with(LocalDensity.current) { 72.dp.toPx() }
    val revealed by remember { derivedStateOf { offset.value > 4f } }

    Box(
        modifier = modifier.pointerInput(Unit) {
            var drag = 0f
            var armed = false
            fun settle() {
                scope.launch { offset.animateTo(0f, spring()) }
            }
            detectHorizontalDragGestures(
                onDragStart = {
                    drag = offset.value
                    armed = false
                },
                onHorizontalDrag = { change, amount ->
                    val next = (drag + amount * 0.85f).coerceIn(0f, threshold * 1.4f)
                    if (next > 2f || drag > 0f) {
                        change.consume()
                        drag = next
                        scope.launch { offset.snapTo(next) }
                        if (!armed && next >= threshold) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        armed = next >= threshold
                    }
                },
                onDragEnd = {
                    if (armed) latestQueue()
                    armed = false
                    settle()
                },
                onDragCancel = {
                    armed = false
                    settle()
                }
            )
        },
        contentAlignment = Alignment.CenterStart
    ) {
        if (revealed) {
            Text(
                text = "+ QUEUE",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                color = Color(0xFFD71921),
                modifier = Modifier
                    .padding(start = 10.dp)
                    .graphicsLayer { alpha = (offset.value / threshold).coerceIn(0f, 1f) }
            )
        }
        Box(modifier = Modifier.graphicsLayer { translationX = offset.value }, propagateMinConstraints = true) {
            content()
        }
    }
}

/** The long-press menu for a playlist. A null action hides its row. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistMenuSheet(
    title: String,
    subtitle: String,
    badge: String,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onShufflePlay: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onRemoveFromHome: (() -> Unit)? = null,
    onRemoveFromLibrary: (() -> Unit)? = null,
    onDeletePlaylist: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    @Composable
    fun Item(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, sublabel: String, tag: String, action: () -> Unit, tint: Color = Color.White) {
        PlaylistSheetActionRow(icon, label, sublabel, tint, tag) {
            onDismiss()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF111216),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        modifier = Modifier.testTag("home_playlist_manage_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 22.dp, end = 22.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = badge.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = MonoFontFamily,
                    letterSpacing = 1.2.sp
                ),
                color = Color(0xFFD71921)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Item(Icons.Filled.PlayArrow, "Play Now", "Start from the first track", "home_playlist_action_play", onPlayNow)
            Item(Icons.AutoMirrored.Filled.PlaylistPlay, "Play Next", "Right after the current song", "home_playlist_action_play_next", onPlayNext)
            Item(Icons.AutoMirrored.Filled.QueueMusic, "Add to Queue", "After everything already queued", "home_playlist_action_queue", onAddToQueue)
            onShufflePlay?.let { Item(Icons.Filled.Shuffle, "Shuffle", "Random order", "home_playlist_action_shuffle", it) }
            onDownload?.let { Item(Icons.Filled.Download, "Download", "Save every song for offline", "home_playlist_action_download", it) }
            onRename?.let { Item(Icons.Filled.Edit, "Edit name and details", "Rename this playlist", "home_playlist_action_rename", it) }
            onTogglePin?.let {
                Item(Icons.Filled.PushPin, if (isPinned) "Unpin" else "Pin", "Keep at the top of Library", "home_playlist_action_pin", it)
            }
            onMoveUp?.let { Item(Icons.Filled.KeyboardArrowUp, "Move Up", "In your Library", "home_playlist_action_move_up", it) }
            onMoveDown?.let { Item(Icons.Filled.KeyboardArrowDown, "Move Down", "In your Library", "home_playlist_action_move_down", it) }
            onRemoveFromHome?.let {
                Item(Icons.Filled.RemoveCircleOutline, "Remove from Home", "Hide it from your Home shelves", "home_playlist_action_remove_home", it)
            }
            onRemoveFromLibrary?.let {
                Item(Icons.Filled.RemoveCircleOutline, "Remove from Library", "Hidden in NChord only", "home_playlist_action_remove_library", it)
            }
            onDeletePlaylist?.let {
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Item(Icons.Filled.DeleteOutline, "Delete Playlist", "Permanently remove it from NChord", "home_playlist_action_delete", it, Color(0xFFD71921))
            }
        }
    }
}

@Composable
private fun PlaylistSheetActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    sublabel: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
            Text(
                text = sublabel,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.56f)
            )
        }
    }
}
