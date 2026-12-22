package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.noloquideus.nothingplayer.ui.motion.LocalMotionSettings
import dev.noloquideus.nothingplayer.ui.motion.MotionEffect
import dev.noloquideus.nothingplayer.ui.motion.motionPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.Text
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.noloquideus.nothingplayer.R
import dev.noloquideus.nothingplayer.settings.tr
import dev.noloquideus.nothingplayer.ui.theme.LocalDesignState
import dev.noloquideus.nothingplayer.ui.theme.NothingRed
import dev.noloquideus.nothingplayer.ui.theme.NothingSurface
import dev.noloquideus.nothingplayer.settings.trNow

private data class BottomNavItem(
    val route: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
    val description: String,
    val action: () -> Unit,
)

@Composable
fun NothingBottomNavigation(
    selected: String,
    onLibrary: () -> Unit,
    onHub: () -> Unit,
    onShazam: () -> Unit,
    onStudio: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = listOf(
        BottomNavItem("library", Icons.Default.MusicNote, tr("Library"), onLibrary),
        BottomNavItem("hub", Icons.Default.Explore, tr("Discover"), onHub),
        BottomNavItem("identify", null, tr("Recognize"), onShazam),
        BottomNavItem("studio", Icons.Default.Tune, tr("Studio"), onStudio),
        BottomNavItem("settings", Icons.Default.Settings, tr("Settings"), onSettings),
    )
    val motion = LocalMotionSettings.current
    val design = LocalDesignState.current.active
    val index = items.indexOfFirst { it.route == selected }.coerceAtLeast(0)
    val position by animateFloatAsState(index.toFloat(), motion.tween(MotionEffect.NAV_INDICATOR, 200), label = "nav-indicator")
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().height(86.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val cell = maxWidth / items.size
        Box(
            Modifier.width((cell - 4.dp).coerceAtLeast(32.dp)).height(64.dp).graphicsLayer {
                translationX = (cell.toPx() * (position + .5f) - size.width / 2f)
            }.background(NothingRed, RoundedCornerShape((design.dockRadius - 2f).coerceAtLeast(0f).dp)),
        )
        Row(Modifier.fillMaxWidth().fillMaxHeight(), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { item ->
                val isSelected = selected == item.route
                val source = remember { MutableInteractionSource() }
                val iconColor by animateColorAsState(
                    if (isSelected) (if (design.originalPalette) Color.Black else design.accentText) else MaterialTheme.colorScheme.onSurfaceVariant,
                    motion.tween(MotionEffect.NAV_ICON, 180), label = "nav-icon",
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().motionPress(source)
                        .semantics { this.selected = isSelected }
                        .clickable(interactionSource = source, indication = null, onClick = item.action),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        when (item.route) {
                            "identify" -> Icon(painterResource(R.drawable.ic_shazam_bars), null, tint = iconColor, modifier = Modifier.size(25.dp))
                            else -> Icon(item.icon!!, null, tint = iconColor, modifier = Modifier.size(25.dp))
                        }
                        Text(item.description, color = iconColor, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}
