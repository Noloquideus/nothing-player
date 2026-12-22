package dev.noloquideus.nothingplayer.ui.theme

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.noloquideus.nothingplayer.settings.tr
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class StudioSection(val label: String) {
    PRESETS("Presets"), COLORS("Colors"), LAYOUT("Layout"), TITLES("Titles"), TILES("Tiles"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen() {
    val state = LocalDesignState.current
    val actions = LocalDesignActions.current
    val theme = state.active
    val latestTheme by rememberUpdatedState(theme)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var section by rememberSaveable { mutableStateOf(StudioSection.PRESETS) }
    var selectedTile by rememberSaveable { mutableStateOf(DesignTile.entries.first()) }
    var previewHeader by rememberSaveable { mutableStateOf(DesignHeader.LIBRARY) }
    var pending by remember { mutableStateOf<ThemePrompt?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    val apply: (DesignTheme) -> Unit = { actions.apply(it) }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val json = actions.exportTheme()
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray(Charsets.UTF_8)); true } == true
                    }.getOrDefault(false)
                }
                status = if (ok) "Theme exported" else "Could not export theme"
            }
        }
    }
    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val json = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readNBytes(65_537)
                        bytes.takeIf { it.size <= 65_536 }?.toString(Charsets.UTF_8)
                    }
                }.getOrNull()
            }
            status = if (json != null && actions.importTheme(json)) "Theme imported" else "Invalid or oversized theme file"
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(tr("Make it yours"), style = MaterialTheme.typography.titleLarge)
        Text(tr("Changes apply immediately. Save a preset to return to this design later."), color = theme.muted, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioSection.entries.forEach { tab ->
                FilterChip(section == tab, { section = tab }, label = { Text(tr(tab.label)) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accent, selectedLabelColor = theme.accentText))
            }
        }
        ThemePreview(theme, selectedTile.takeIf { section == StudioSection.TILES }, previewHeader.takeIf { section == StudioSection.TITLES })
        status?.let { Text(tr(it), style = MaterialTheme.typography.bodySmall) }
        when (section) {
            StudioSection.PRESETS -> {
                ThemeSection("Theme presets") {
                    Button(enabled = state.presets.count { !it.builtIn } < 50, onClick = { pending = ThemePrompt("Save current theme", "", true) { actions.save(it) } }, modifier = Modifier.fillMaxWidth()) { Text(tr("Save preset")) }
                    state.presets.forEach { preset ->
                        var menu by remember(preset.id) { mutableStateOf(false) }
                        val selected = state.selectedPresetId == preset.id
                        val shape = RoundedCornerShape(14.dp)
                        Row(Modifier.fillMaxWidth().clip(shape).background(if (selected) theme.accent.copy(alpha = .10f) else theme.surface)
                            .border(if (selected) 2.dp else 1.dp, if (selected) theme.accent else theme.border.copy(alpha = .45f), shape)
                            .selectable(selected, role = Role.RadioButton, onClick = { actions.select(preset.id) }).padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(12.dp))
                            Column(Modifier.weight(1f).padding(vertical = 12.dp)) {
                                Text(preset.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tr(if (preset.builtIn) "Built-in" else "Custom"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                listOf(preset.theme.background, preset.theme.surface, preset.theme.accent).forEach { color ->
                                    Box(Modifier.size(13.dp).clip(CircleShape).background(color).border(1.dp, theme.border, CircleShape))
                                }
                            }
                            if (!preset.builtIn) Box {
                                TextButton(onClick = { menu = true }) { Text("⋯", Modifier.semantics { contentDescription = "Preset actions" }) }
                                DropdownMenu(menu, { menu = false }) {
                                    DropdownMenuItem(text = { Text(tr("Rename")) }, onClick = { menu = false; pending = ThemePrompt("Rename preset", preset.name, true) { actions.rename(preset.id, it) } })
                                    DropdownMenuItem(text = { Text(tr("Overwrite with current theme")) }, onClick = { menu = false; pending = ThemePrompt("Overwrite preset?", preset.name, false) { actions.overwrite(preset.id) } })
                                    DropdownMenuItem(text = { Text(tr("Delete")) }, onClick = { menu = false; pending = ThemePrompt("Delete preset?", preset.name, false) { actions.delete(preset.id) } })
                                }
                            }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text(tr("Import JSON")) }
                        OutlinedButton(onClick = { exportFile.launch("nothing-player-theme.json") }) { Text(tr("Export JSON")) }
                        TextButton(onClick = { pending = ThemePrompt("Restore default theme?", "Saved presets will not be deleted.", false) { actions.reset() } }) { Text(tr("Reset theme")) }
                    }
                }
            }
            StudioSection.COLORS -> ThemeSection("Palette") {
                ThemeHex("Accent", theme.accentArgb) { apply(latestTheme.copy(accentArgb = it)) }
                ThemeHex("Background", theme.backgroundArgb) { apply(latestTheme.copy(backgroundArgb = it)) }
                ThemeHex("Surface", theme.surfaceArgb) { apply(latestTheme.copy(surfaceArgb = it)) }
                ThemeHex("Elevated", theme.elevatedArgb) { apply(latestTheme.copy(elevatedArgb = it)) }
                ThemeHex("Text", theme.textArgb) { apply(latestTheme.copy(textArgb = it)) }
                ThemeHex("Muted text", theme.mutedArgb) { apply(latestTheme.copy(mutedArgb = it)) }
                ThemeHex("Border", theme.borderArgb) { apply(latestTheme.copy(borderArgb = it)) }
            }
            StudioSection.LAYOUT -> ThemeSection("Layout & typography") {
                ThemeSlider("Tile radius", theme.tileRadius, 0f..48f, " dp") { apply(latestTheme.copy(tileRadius = it)) }
                ThemeSlider("Tile opacity", theme.tileAlpha, .15f..1f, percent = true) { apply(latestTheme.copy(tileAlpha = it)) }
                ThemeSlider("Dock radius", theme.dockRadius, 0f..48f, " dp") { apply(latestTheme.copy(dockRadius = it)) }
                ThemeSlider("Dock opacity", theme.dockAlpha, .15f..1f, percent = true) { apply(latestTheme.copy(dockAlpha = it)) }
                ThemeSlider("Spacing", theme.spacing, 4f..24f, " dp") { apply(latestTheme.copy(spacing = it)) }
                ThemeSlider("Tile padding", theme.tilePadding, 6f..24f, " dp") { apply(latestTheme.copy(tilePadding = it)) }
                Text(tr("Columns"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..3).forEach { n -> FilterChip(theme.columns == n, { apply(latestTheme.copy(columns = n)) }, label = { Text(n.toString()) }) }
                }
                ThemeSlider("Heading scale", theme.headingScale, .75f..1.5f, percent = true) { apply(latestTheme.copy(headingScale = it)) }
                ThemeSlider("Body scale", theme.bodyScale, .85f..1.3f, percent = true) { apply(latestTheme.copy(bodyScale = it)) }
                Text(tr("Heading font"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesignFont.entries.forEach { font ->
                        FilterChip(theme.headingFont == font, { apply(latestTheme.copy(headingFont = font)) }, label = { Text(tr(font.name.lowercase().replaceFirstChar { it.uppercase() })) })
                    }
                }
            }
            StudioSection.TITLES -> ThemeSection("Screen headings") {
                Text(tr("Choose a heading to preview the screen."), color = theme.muted, style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DesignHeader.entries.forEach { header ->
                        FilterChip(previewHeader == header, { previewHeader = header }, label = { Text(tr(header.title)) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = theme.accent, selectedLabelColor = theme.accentText))
                    }
                }
                DesignHeader.entries.forEach { header ->
                    ThemeName(header.title, theme.headerTitles[header].orEmpty()) { name ->
                        previewHeader = header
                        val current = latestTheme
                        apply(current.copy(headerTitles = if (name.isBlank()) current.headerTitles - header else current.headerTitles + (header to name)))
                    }
                }
            }
            StudioSection.TILES -> ThemeSection("Tile editor") {
                var open by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { open = true }) { Text("${selectedTile.group} · ${selectedTile.title} ▾") }
                    DropdownMenu(open, { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                        DesignTile.entries.forEach { tile ->
                            DropdownMenuItem(text = { Text("${tile.group} · ${tile.title}") }, onClick = { selectedTile = tile; open = false })
                        }
                    }
                }
                key(selectedTile) {
                    val tile = theme.tile(selectedTile)
                    fun change(update: (TileDesign) -> TileDesign) {
                        val current = latestTheme
                        apply(current.withTile(selectedTile, update(current.tile(selectedTile))))
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(tr(if (selectedTile.canHide) "Visible" else "Always visible (recovery)"), Modifier.weight(1f))
                        dev.noloquideus.nothingplayer.ui.motion.MotionSwitch(tile.visible, { visible -> change { it.copy(visible = visible) } }, enabled = selectedTile.canHide)
                    }
                    ThemeName(selectedTile.title, tile.title.orEmpty()) { name -> change { it.copy(title = name.ifBlank { null }) } }
                    ThemeHex("Tile surface", tile.surfaceArgb ?: theme.surfaceArgb, if (tile.surfaceArgb != null) ({ change { it.copy(surfaceArgb = null) } }) else null) { color -> change { it.copy(surfaceArgb = color) } }
                    ThemeHex("Tile accent", tile.accentArgb ?: theme.accentArgb, if (tile.accentArgb != null) ({ change { it.copy(accentArgb = null) } }) else null) { color -> change { it.copy(accentArgb = color) } }
                    ThemeSlider("Tile radius", tile.radius ?: theme.tileRadius, 0f..48f, " dp") { value -> change { it.copy(radius = value) } }
                    ThemeSlider("Tile opacity", tile.alpha ?: theme.tileAlpha, .15f..1f, percent = true) { value -> change { it.copy(alpha = value) } }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { apply(latestTheme.moveTile(selectedTile, -1)) }) { Text(tr("Move earlier")) }
                        OutlinedButton(onClick = { apply(latestTheme.moveTile(selectedTile, 1)) }) { Text(tr("Move later")) }
                        TextButton(onClick = { pending = ThemePrompt("Reset this tile?", selectedTile.title, false) { val current = latestTheme; apply(current.copy(tiles = current.tiles - selectedTile)) } }) { Text(tr("Reset tile")) }
                    }
                }
            }
        }
    }
    pending?.let { prompt ->
        var draft by remember(prompt) { mutableStateOf(prompt.value) }
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(tr(prompt.title)) },
            text = {
                if (prompt.editName) OutlinedTextField(draft, { draft = it.take(48) }, label = { Text(tr("Preset name")) }, singleLine = true)
                else Text(tr(prompt.value))
            },
            confirmButton = {
                TextButton(enabled = !prompt.editName || draft.isNotBlank(), onClick = { pending = null; prompt.commit(draft.trim()) }) {
                    Text(tr(if (prompt.editName) "Save" else "Confirm"))
                }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(tr("Cancel")) } },
        )
    }
}

private data class ThemePrompt(val title: String, val value: String, val editName: Boolean, val commit: (String) -> Unit)

@Composable
private fun ThemeSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(tr(title), style = MaterialTheme.typography.titleMedium)
        content()
    }
}

@Composable
private fun ThemeSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, suffix: String = "",
    percent: Boolean = false, apply: (Float) -> Unit,
) {
    var draft by remember(value) { mutableFloatStateOf(value.coerceIn(range)) }
    val display = if (percent) "${(draft * 100).roundToInt()}%" else "${draft.roundToInt()}$suffix"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(tr(label), style = MaterialTheme.typography.bodyMedium)
        Text(display, style = MaterialTheme.typography.labelLarge)
    }
    Slider(draft, { draft = it }, valueRange = range, onValueChangeFinished = { apply(draft) }, modifier = Modifier.semantics { contentDescription = label })
}

@Composable
private fun ThemeName(label: String, value: String, apply: (String) -> Unit) {
    var draft by remember(value) { mutableStateOf(value) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            draft, { draft = it.take(48) }, label = { Text(tr(label)) }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        )
        TextButton(onClick = { apply(draft.trim()) }, enabled = draft != value) { Text(tr("Apply")) }
    }
}

private val paletteSwatches = listOf(0xFFFF3347L, 0xFFE6A756L, 0xFF9FC7BBL, 0xFF89A9FFL, 0xFFBA9CF1L, 0xFFF4F3EFL, 0xFF44484FL, 0xFF15161AL)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeHex(label: String, color: Long, reset: (() -> Unit)? = null, apply: (Long) -> Unit) {
    val hex = String.format(Locale.ROOT, "#%08X", color and 0xFFFFFFFFL)
    var draft by remember(color) { mutableStateOf(hex) }
    val value = draft.removePrefix("#").let { digits ->
        when (digits.length) {
            6 -> digits.toLongOrNull(16)?.or(0xFF000000L)
            8 -> digits.toLongOrNull(16)
            else -> null
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                draft, { draft = it.take(9) }, label = { Text(tr(label)) }, singleLine = true,
                isError = value == null, modifier = Modifier.weight(1f),
            )
            TextButton(onClick = { value?.let(apply) }, enabled = value != null && value != color) { Text(tr("Apply")) }
            if (reset != null) TextButton(onClick = reset) { Text(tr("Inherit")) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(color) + paletteSwatches).distinct().forEach { argb ->
                val swatch = String.format(Locale.ROOT, "#%08X", argb and 0xFFFFFFFFL)
                Box(
                    Modifier.size(36.dp).semantics { contentDescription = swatch }.clip(CircleShape)
                        .background(Color(argb.toInt())).border(if (argb == color) 2.dp else 1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable { draft = swatch; apply(argb) },
                )
            }
        }
    }
}

@Composable
private fun ThemePreview(theme: DesignTheme, focusedTile: DesignTile?, focusedHeader: DesignHeader?) {
    val family = when (theme.headingFont) {
        DesignFont.NOTHING -> MaterialTheme.typography.titleLarge.fontFamily
        DesignFont.MONO -> FontFamily.Monospace
        DesignFont.SANS -> FontFamily.SansSerif
        DesignFont.SERIF -> FontFamily.Serif
    }
    val heading = MaterialTheme.typography.titleLarge.copy(fontFamily = family, fontSize = (21f * theme.headingScale).sp)
    val body = MaterialTheme.typography.bodyMedium.copy(fontSize = (12f * theme.bodyScale).sp)
    val columns = theme.columns.coerceIn(1, 3)
    val groupName = focusedTile?.group ?: focusedHeader?.title ?: "Library"
    val header = focusedHeader ?: DesignHeader.entries.firstOrNull { it.title == groupName } ?: DesignHeader.SETTINGS
    val group = DesignTile.entries.filter { it.group == groupName }
    val wholeTileAlpha = groupName == "Hub" || groupName == "Library"
    val ordered = theme.orderedTiles(group)
    val focusedIndex = focusedTile?.let(ordered::indexOf) ?: -1
    val preview = ordered.drop(if (focusedIndex < 0) 0 else focusedIndex / columns * columns).take(columns)
    val tileSpace = theme.spacing.dp
    val outerShape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(outerShape).background(theme.background).border(1.dp, theme.border, outerShape).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(tr("LIVE PREVIEW"), color = theme.accent, style = MaterialTheme.typography.labelSmall)
        Text(theme.headerTitle(header, tr(if (focusedHeader == null && focusedTile != null && groupName != header.title) groupName else header.title)), color = theme.text, style = heading, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (focusedTile != null && focusedTile !in ordered) Text(tr("This tile is hidden"), color = theme.muted, style = MaterialTheme.typography.bodySmall)
        if (preview.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(tileSpace)) {
            preview.forEach { id ->
                val tile = theme.tile(id)
                val shape = RoundedCornerShape((tile.radius ?: theme.tileRadius).coerceIn(0f, 48f).dp)
                val surface = tile.surfaceArgb?.let { Color(it.toInt()) } ?: theme.surface
                val accent = tile.accentArgb?.let { Color(it.toInt()) } ?: theme.accent
                val opacity = (tile.alpha ?: theme.tileAlpha).coerceIn(0f, 1f)
                Column(
                    Modifier.weight(1f).heightIn(min = 60.dp).then(if (wholeTileAlpha) Modifier.alpha(opacity) else Modifier)
                        .clip(shape).background(surface.copy(alpha = if (wholeTileAlpha) 1f else opacity))
                        .border(1.dp, theme.border, shape).padding(theme.tilePadding.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
                    Text(tile.title ?: id.title, color = theme.text, style = body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (focusedTile == null && (focusedHeader == null || focusedHeader == DesignHeader.PLAYER)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(theme.elevated).padding(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Box(Modifier.size(30.dp).clip(RoundedCornerShape(8.dp)).background(theme.accent), contentAlignment = Alignment.Center) {
                    Text("♫", color = theme.accentText)
                }
                Column(Modifier.weight(1f)) {
                    Text(tr("Now playing"), color = theme.text, style = body)
                    Text(tr("Preview track"), color = theme.muted, style = body)
                }
                Text("▶", color = theme.accent)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(2.dp).background(theme.border)) {
                Box(Modifier.fillMaxWidth(.42f).fillMaxHeight().background(theme.accent))
            }
        }
        val dockShape = RoundedCornerShape(theme.dockRadius.coerceIn(0f, 48f).dp)
        Row(
            Modifier.fillMaxWidth().clip(dockShape).background(theme.elevated.copy(alpha = theme.dockAlpha.coerceIn(0f, 1f)))
                .border(1.dp, theme.border, dockShape).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            listOf("▦", "◈", "◉", "♫", "⚙").forEachIndexed { index, icon ->
                Text(icon, color = if (index == 0) theme.accent else theme.muted, style = body)
            }
        }
        }
    }
}
