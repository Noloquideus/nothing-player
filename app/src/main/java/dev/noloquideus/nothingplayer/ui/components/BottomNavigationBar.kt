package dev.noloquideus.nothingplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Hub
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
        BottomNavItem("hub", Icons.Default.Hub, tr("Hub"), onHub),
        BottomNavItem("identify", null, "Shazam", onShazam),
        BottomNavItem("studio", Icons.Default.Tune, tr("Studio"), onStudio),
        BottomNavItem("settings", Icons.Default.Settings, tr("Settings"), onSettings),
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(86.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isSelected = selected == item.route
            val iconColor = if (isSelected) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(onClick = item.action),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .size(if (isSelected) 52.dp else 48.dp)
                        .background(if (isSelected) NothingRed else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    when (item.route) {
                        "identify" -> Icon(painterResource(R.drawable.ic_shazam_bars), dev.noloquideus.nothingplayer.settings.tr(item.description), tint = iconColor, modifier = Modifier.size(28.dp))
                        else -> Icon(item.icon!!, dev.noloquideus.nothingplayer.settings.tr(item.description), tint = iconColor, modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
    }
}
