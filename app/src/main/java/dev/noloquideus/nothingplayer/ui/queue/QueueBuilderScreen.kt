package dev.noloquideus.nothingplayer.ui.queue

import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.ui.theme.NothingGray
import dev.noloquideus.nothingplayer.ui.theme.NothingWhite
import dev.noloquideus.nothingplayer.ui.theme.NothingBlack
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.noloquideus.nothingplayer.model.Track
import dev.noloquideus.nothingplayer.playback.PlaybackConnection
import dev.noloquideus.nothingplayer.ui.player.PlayerViewModel
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.components.ArtworkImage
import dev.noloquideus.nothingplayer.settings.tr

private val SurfaceBlack get() = NothingBlack
private val TileSurface get() = NothingSurface
private val Muted get() = NothingGray

@Composable
fun QueueBuilderScreen(
    playback: PlaybackConnection,
    playerViewModel: PlayerViewModel,
    onBack: () -> Unit,
    onOpenCustomDna: () -> Unit,
) {
    val queue by playback.queueTracks.collectAsStateWithLifecycle()
    val state by playback.state.collectAsStateWithLifecycle()
    var visibleQueueCount by remember(queue.size) { mutableIntStateOf(QUEUE_PAGE_SIZE) }

    val motion = LocalMotionSettings.current
    LazyColumn(
        Modifier.fillMaxSize().background(SurfaceBlack).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(contentType = "header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(tr("Queue builder"), color = NothingWhite, style = MaterialTheme.typography.titleLarge)
            }
        }
        item(contentType = "section") { Text(tr("CREATE QUEUE"), color = NothingRed, fontSize = 11.sp, letterSpacing = 1.5.sp) }
        item(contentType = "modes") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QueueModeTile(tr("Original"), tr("Library order"), Icons.Default.Reorder, Modifier.weight(1f)) { playerViewModel.startOriginalQueue() }
                    QueueModeTile(tr("Random"), tr("Shuffle library"), Icons.Default.Shuffle, Modifier.weight(1f)) { playerViewModel.startRandomQueue() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QueueModeTile(tr("Discovery"), tr("Least played first"), Icons.Default.Explore, Modifier.weight(1f)) { playerViewModel.startDiscoveryQueue() }
                    QueueModeTile(tr("DNA queue"), tr("Acoustic similarity"), Icons.Default.GraphicEq, Modifier.weight(1f)) { playerViewModel.startDnaQueue() }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QueueModeTile(tr("Harmony"), tr("Compatible keys"), Icons.Default.MusicNote, Modifier.weight(1f)) { playerViewModel.startHarmonyQueue() }
                    QueueModeTile(tr("Custom DNA"), tr("Tune all parameters"), Icons.Default.GraphicEq, Modifier.weight(1f), onOpenCustomDna)
                }
            }
        }
        item(contentType = "queue_header") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("CURRENT QUEUE"), color = NothingWhite, fontSize = 13.sp, letterSpacing = 1.sp)
                    Text(if (queue.isEmpty()) tr("No queue selected") else "${queue.size} tracks · edit order below", color = Muted, fontSize = 10.sp)
                }
                if (state.currentIndex >= 0 && queue.isNotEmpty()) Text("${state.currentIndex + 1} / ${queue.size}", color = NothingRed, fontSize = 11.sp)
            }
        }
        if (queue.isEmpty()) {
            item(contentType = "empty") {
                Surface(color = TileSurface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Choose a queue style above. Starting a track from Library also creates a queue in library-addition order."), color = Muted, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            itemsIndexed(queue.take(visibleQueueCount), key = { _, track -> track.uri }, contentType = { _, _ -> "queue_track" }) { index, track ->
                QueueTrackRow(
                    index = index,
                    modifier = Modifier.animateItem(
                        fadeInSpec = if (motion.enabled(MotionEffect.LIST_INSERT)) motion.tween(MotionEffect.LIST_INSERT, 160) else null,
                        placementSpec = if (motion.enabled(MotionEffect.LIST_MOVE)) motion.tween(MotionEffect.LIST_MOVE, 220) else null,
                        fadeOutSpec = if (motion.enabled(MotionEffect.LIST_REMOVE)) motion.tween(MotionEffect.LIST_REMOVE, 140) else null,
                    ),
                    track = track,
                    lastVisibleIndex = minOf(queue.size, visibleQueueCount) - 1,
                    onMoveTo = { target -> playback.moveQueueItem(index, target) },
                    current = state.currentMediaId == track.uri,
                    onMoveUp = { playback.moveQueueItem(index, index - 1) },
                    onMoveDown = { playback.moveQueueItem(index, index + 1) },
                    onRemove = { playback.removeMediaItem(track.uri) },
                )
            }
            if (visibleQueueCount < queue.size) {
                item(contentType = "queue_page") {
                    Button(
                        onClick = { visibleQueueCount = (visibleQueueCount + QUEUE_PAGE_SIZE).coerceAtMost(queue.size) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = TileSurface),
                    ) { Text("LOAD MORE · ${queue.size - visibleQueueCount} LEFT", color = NothingWhite, fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun QueueModeTile(title: String, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.height(104.dp),
        onClick = onClick,
        color = TileSurface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, title, tint = NothingRed, modifier = Modifier.size(24.dp))
            Column {
                Text(title, color = NothingWhite, fontSize = 12.sp)
                Text(subtitle, color = Muted, fontSize = 9.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun QueueTrackRow(
    index: Int,
    modifier: Modifier,
    track: Track,
    lastVisibleIndex: Int,
    onMoveTo: (Int) -> Unit,
    current: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val motion = LocalMotionSettings.current
    val currentMove by rememberUpdatedState(onMoveTo)
    val currentIndex by rememberUpdatedState(index)
    val maxIndex by rememberUpdatedState(lastVisibleIndex)
    val haptic = LocalHapticFeedback.current
    val spacingPx = with(LocalDensity.current) { 12.dp.toPx() }
    var rowHeight by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableStateOf(0f) }
    val restingOffset by animateFloatAsState(
        dragOffset,
        if (dragging) snap() else motion.tween(MotionEffect.QUEUE_DRAG),
        label = "queue-drag-offset",
    )
    Surface(
        color = if (current) androidx.compose.ui.graphics.lerp(NothingSurface, NothingRed, .12f) else TileSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.fillMaxWidth().onSizeChanged { rowHeight = it.height }
            .zIndex(if (dragging) 2f else 0f)
            .graphicsLayer { translationY = if (dragging) dragOffset else restingOffset },
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${index + 1}", color = if (current) NothingRed else Muted, fontSize = 10.sp, modifier = Modifier.width(22.dp))
            ArtworkImage(track.artwork, track.title, Modifier.size(40.dp), 40.dp)
            Column(Modifier.weight(1f).padding(start = 9.dp)) {
                Text(track.title, color = NothingWhite, fontSize = 11.sp, maxLines = 1)
                Text(track.artist, color = Muted, fontSize = 9.sp, maxLines = 1)
            }
            Box(
                Modifier.size(36.dp).pointerInput(track.uri, motion.hapticFeedback, spacingPx) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            dragging = true
                            dragOffset = 0f
                            if (motion.hapticFeedback) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragCancel = { dragging = false; dragOffset = 0f },
                        onDragEnd = {
                            val from = currentIndex
                            val step = (rowHeight + spacingPx).coerceAtLeast(1f)
                            val target = (from + (dragOffset / step).roundToInt()).coerceIn(0, maxIndex.coerceAtLeast(0))
                            dragging = false
                            dragOffset = 0f
                            if (target != from) currentMove(target)
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            val step = rowHeight + spacingPx
                            dragOffset = (dragOffset + amount.y).coerceIn(
                                -currentIndex * step,
                                (maxIndex - currentIndex).coerceAtLeast(0) * step,
                            )
                        },
                    )
                },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Default.Reorder, tr("Hold to reorder"), tint = Muted, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = onMoveUp, enabled = index > 0, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.KeyboardArrowUp, tr("Move up"), tint = NothingWhite) }
            IconButton(onClick = onMoveDown, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.KeyboardArrowDown, tr("Move down"), tint = NothingWhite) }
            IconButton(onClick = onRemove, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.Delete, tr("Remove from queue"), tint = NothingRed) }
        }
    }
}

private const val QUEUE_PAGE_SIZE = 50
