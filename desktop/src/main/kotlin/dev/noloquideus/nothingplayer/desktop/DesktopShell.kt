package dev.noloquideus.nothingplayer.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun DesktopSidebar(page: String, library: DesktopLibrary, compact: Boolean, busy: Boolean, navigate: (String) -> Unit) {
    val design = LocalDesign.current
    val accent = LocalAccent.current
    val muted = Color(design.muted)
    val motion = LocalMotionSettings.current
    var expanded by remember { mutableStateOf(setOf("Listen", "Discover", sectionFor(page)?.title.orEmpty())) }
    LaunchedEffect(page) { sectionFor(page)?.let { expanded = expanded + it.title } }
    Column(Modifier.width(if (compact) 184.dp else 228.dp).fillMaxHeight().background(Color(design.navColor)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(24.dp)) {
                    val dot = size.minDimension / 9f
                    for (i in 0..4) {
                        drawCircle(readable(accent), dot / 2, androidx.compose.ui.geometry.Offset(dot * (1.5f + i * 1.4f), dot * (4.5f + if (i % 2 == 0) -1.3f else 1.3f)))
                    }
                }
            }
            Column {
                Text("NOTHING", fontFamily = FontFamily.Monospace, fontSize = 17.sp, fontWeight = FontWeight.Black, letterSpacing = 1.1.sp)
                Text("PLAYER / WIN", color = muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        }
        Spacer(Modifier.height(18.dp))
        // The advanced tools are grouped, so the primary playback views no longer
        // disappear beneath a flat two-dozen-item navigation list.
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            desktopSections.forEach { section ->
                val visible = section.visiblePages(design, page)
                if (visible.isNotEmpty()) {
                    val open = section.title in expanded
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) {
                        expanded = if (open) expanded - section.title else expanded + section.title
                    }.padding(horizontal = 8.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(t(section.title).uppercase(), Modifier.weight(1f), fontFamily = FontFamily.Monospace,
                            color = if (page in section.pages) accent else muted, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = .8.sp)
                        Text(if (open) "−" else "+", color = muted, fontSize = 13.sp)
                    }
                    AnimatedVisibility(open,
                        enter = expandVertically(motion.tween(MotionEffect.ARTIST_ENTER)) + fadeIn(motion.tween(MotionEffect.LIST_INSERT)),
                        exit = shrinkVertically(motion.tween(MotionEffect.ARTIST_ENTER)) + fadeOut(motion.tween(MotionEffect.LIST_REMOVE))) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            visible.forEach { item -> key(item) { DesktopNavRow(item, page == item, design.tiles[item], navigate) } }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = Color(design.border))
        Spacer(Modifier.height(9.dp))
        Action("ADD MUSIC", enabled = !busy, filled = true) { navigate("Add music") }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${library.tracks.size} ${t("tracks")}", color = muted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Text("LOCAL", color = accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
    }
}

@Composable
private fun DesktopNavRow(item: String, selected: Boolean, custom: DesktopTileDesign?, navigate: (String) -> Unit) {
    val design = LocalDesign.current
    val tile = custom ?: DesktopTileDesign()
    val motion = LocalMotionSettings.current
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val accent = if (tile.accent == null) LocalAccent.current else Color(tile.accent)
    val selectedColor = Color(tile.color ?: design.dockColor)
    val background by animateColorAsState(when {
        selected -> selectedColor.copy(alpha = tile.alpha.coerceIn(.15f, 1f))
        hovered -> selectedColor.copy(alpha = .7f * tile.alpha.coerceIn(.15f, 1f))
        tile.color != null -> Color(tile.color).copy(alpha = tile.alpha.coerceIn(.15f, 1f))
        else -> Color.Transparent
    }, motion.tween(MotionEffect.TILE_COLOR), label = "nav hover")
    val indicator by animateDpAsState(if (selected) 22.dp else 8.dp, motion.tween(MotionEffect.NAV_INDICATOR), label = "nav selection")
    val tint by animateColorAsState(if (selected) Color(design.text) else Color(design.muted), motion.tween(MotionEffect.NAV_ICON), label = "nav label")
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(tile.radius.coerceIn(0f, 48f).dp)).background(background)
        .hoverable(interactions).clickable(interactionSource = interactions, indication = LocalIndication.current, role = Role.Button) { navigate(item) }
        .padding(horizontal = 9.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(indicator).background(if (selected) accent else Color(design.border), RoundedCornerShape(2.dp)))
        Spacer(Modifier.width(9.dp))
        Text(t(tile.title.ifBlank { item }), style = MaterialTheme.typography.bodyMedium, color = tint,
            fontSize = (13 * design.bodyScale).sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun DesktopPageTrail(history: DesktopNavigationHistory, busy: Boolean, notice: String, back: () -> Unit, forward: () -> Unit) {
    val design = LocalDesign.current
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Surface(onClick = back, enabled = history.back.isNotEmpty(), shape = RoundedCornerShape(8.dp), color = LocalPanel.current) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Text("‹", fontSize = 21.sp, color = if (history.back.isEmpty()) Color(design.muted) else Color(design.text)) }
        }
        Surface(onClick = forward, enabled = history.forward.isNotEmpty(), shape = RoundedCornerShape(8.dp), color = LocalPanel.current) {
            Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) { Text("›", fontSize = 21.sp, color = if (history.forward.isEmpty()) Color(design.muted) else Color(design.text)) }
        }
        Text(t(sectionFor(history.page)?.title.orEmpty()) + " / " + t(history.page), fontFamily = FontFamily.Monospace,
            color = Color(design.muted), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (busy) {
            CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp, color = LocalAccent.current)
            Text(notice, color = Color(design.text), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 230.dp))
        }
    }
}
