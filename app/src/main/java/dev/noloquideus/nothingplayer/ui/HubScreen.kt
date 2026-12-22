package dev.noloquideus.nothingplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clip
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.motionPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.ui.theme.DesignHeader
import dev.noloquideus.nothingplayer.ui.theme.DesignTile
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.ResolvedTile
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.settings.tr

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRemote: () -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenWrapped: () -> Unit,
    onOpenQueueBuilder: () -> Unit,
    onOpenDoctor: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenSmartSearch: () -> Unit,
    onOpenAcousticLab: () -> Unit,
) {
    val theme = LocalDesignState.current.active
    val columns = theme.columns.coerceAtLeast(1)
    LazyColumn(
        Modifier.fillMaxSize().background(theme.background).windowInsetsPadding(WindowInsets.safeDrawing),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 180.dp),
        verticalArrangement = Arrangement.spacedBy(theme.spacing.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Back"), tint = NothingRed) }
                Spacer(Modifier.weight(1f))
                Text(theme.headerTitle(DesignHeader.HUB, tr("HUB")), color = theme.text, style = MaterialTheme.typography.titleLarge)
            }
        }
        theme.orderedTiles(listOf(
            DesignTile.HUB_QUEUE, DesignTile.HUB_STATS, DesignTile.HUB_BACKUP,
            DesignTile.HUB_ONLINE, DesignTile.HUB_DOCTOR, DesignTile.HUB_SEARCH, DesignTile.HUB_ACOUSTIC,
        )).chunked(columns).forEach { row ->
            item(key = "hub-tiles:${row.joinToString(":") { it.name }}") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(theme.spacing.dp)) {
                    row.forEach { id ->
                        val (subtitle, icon, action) = when (id) {
                            DesignTile.HUB_QUEUE -> Triple(tr("Create and edit playback queues"), Icons.Default.QueueMusic, onOpenQueueBuilder)
                            DesignTile.HUB_STATS -> Triple(tr("History, sessions and tracks"), Icons.Default.GraphicEq, onOpenWrapped)
                            DesignTile.HUB_BACKUP -> Triple(tr("Protect the local library"), Icons.Default.Backup, onOpenBackup)
                            DesignTile.HUB_ONLINE -> Triple(tr("Online player & imported library"), Icons.Default.Language, onOpenRemote)
                            DesignTile.HUB_DOCTOR -> Triple(tr("Check library health"), Icons.Default.Build, onOpenDoctor)
                            DesignTile.HUB_SEARCH -> Triple(tr("Search the whole library"), Icons.Default.Search, onOpenSmartSearch)
                            DesignTile.HUB_ACOUSTIC -> Triple(tr("Device profiles and correction"), Icons.Default.Tune, onOpenAcousticLab)
                            else -> error("Not a Hub tile: $id")
                        }
                        HubTile(theme.resolveTile(id, tr(id.title)), subtitle, icon, Modifier.weight(1f), action)
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun HubTile(tile: ResolvedTile, subtitle: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    val theme = LocalDesignState.current.active
    val motion = LocalMotionSettings.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val surface by animateColorAsState(if (pressed && motion.enabled(MotionEffect.TILE_COLOR)) lerp(tile.surface, tile.accent, 0.10f) else tile.surface, motion.tween(MotionEffect.TILE_COLOR, 180), label = "tile-surface")
    val border by animateColorAsState(if (pressed && motion.enabled(MotionEffect.TILE_COLOR)) tile.accent.copy(alpha = .7f) else theme.border.copy(alpha = .38f), motion.tween(MotionEffect.TILE_COLOR, 180), label = "tile-border")
    val shape = RoundedCornerShape(tile.radius.dp)
    Column(
        modifier.then(if (theme.columns == 2) Modifier.aspectRatio(1f) else Modifier.height(126.dp)).alpha(tile.alpha).motionPress(source).clip(shape).background(surface).border(1.dp, border, shape)
            .clickable(interactionSource = source, indication = null, onClick = onClick).padding(tile.padding.dp),
        verticalArrangement = Arrangement.spacedBy(theme.spacing.dp),
    ) {
        Icon(icon, null, tint = tile.accent, modifier = Modifier.size(28.dp))
        Text(tile.title, color = theme.text, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(subtitle, color = theme.muted, fontSize = (11f * theme.bodyScale).sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}


